package com.airtribe.meditrack.test;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.constants.AppConfig;
import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.interfaces.AppointmentObserver;
import com.airtribe.meditrack.interfaces.Payable;
import com.airtribe.meditrack.service.Clinic;
import com.airtribe.meditrack.service.ClinicFile;
import com.airtribe.meditrack.service.ConsoleNotifier;
import com.airtribe.meditrack.service.ReminderTask;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.IdGenerator.Type;
import com.airtribe.meditrack.util.Validator;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/** Self-contained, deterministic tests. No assertion flags or JUnit dependency needed. */
public final class TestRunner {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-06-01T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime SLOT = LocalDateTime.now(CLOCK).plusMinutes(30);
    private static int passed;

    private TestRunner() { }

    private interface Check {
        void run();
    }

    private static final class Fixture {
        private final Clinic clinic = new Clinic(CLOCK);
        private final Patient patient = clinic.patients().create(
                "Mira Sen", 29, "2025550101", "mira@example.com");
        private final Doctor doctor = clinic.doctors().create("Dr Rao", 41, Specialization.CARDIOLOGY,
                new BigDecimal("800.00"), "2025550102", "rao@example.com");

        Appointment book() {
            return clinic.appointments().create(patient.getId(), doctor.getId(), SLOT);
        }

        Appointment confirmed() {
            long id = book().getId();
            clinic.appointments().confirm(id);
            return clinic.appointments().get(id);
        }
    }

    /** Run both suites by default, the original checks with --core or chosen case IDs by name. */
    public static void main(String[] args) throws Exception {
        boolean coreOnly = args.length == 1 && "--core".equals(args[0]);
        if (args.length > 0 && !coreOnly) {
            AcceptanceTests.main(args);
            return;
        }
        passed = 0;
        validation();
        pass("Name, age, fee and date validation");
        independentIds();
        pass("Independent patient, doctor and appointment sequences");
        duplicateContacts();
        pass("Unique normalized contacts across both directories");
        contactEdits();
        pass("Atomic contact edits and reuse after deletion");
        counterPersistence();
        pass("Per-type counters and contacts survive a restart");
        legacyRecords();
        pass("Legacy CSV migration preserves existing links");
        concurrentContacts();
        pass("Concurrent contact registration has one winner");
        patients();
        pass("Patient CRUD, ordering, notes and search overloads");
        doctors();
        pass("Doctor CRUD and case-insensitive name search");
        identity();
        pass("Equality, hashing and detached service results");
        copies();
        pass("Shallow and deep copies of nested objects");
        lifecycle();
        pass("Booking lifecycle and protected references");
        conflicts();
        pass("Overlapping patient and doctor schedules");
        singletons();
        pass("Lazy and eager singleton identity");
        reminders();
        pass("Observer events and one-time reminder");
        billing();
        pass("Bill factory, dispatch, discounts and frozen fees");
        rounding();
        pass("Rounding and ineligible bills");
        serialization();
        pass("Receipt serialization round trip");
        csv();
        pass("CSV commas, quotes and empty fields");
        persistence();
        pass("Save, reload, restore links and advance IDs");
        replaceSnapshot();
        pass("Empty snapshot and replacing an existing file");
        badFiles();
        pass("Reject invalid and incomplete snapshots");
        concurrentIds();
        pass("Thread-safe identifiers");
        concurrentBooking();
        pass("One winner for a contested appointment");
        System.out.println("Core checks: " + passed + " passed, 0 failed");
        if (!coreOnly) {
            AcceptanceTests.main(args);
        }
    }

    private static void pass(String name) {
        passed++;
        System.out.println("PASS  " + name);
    }

    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static <T extends Throwable> T expect(Class<T> type, Check check) {
        try {
            check.run();
        } catch (Exception e) {
            if (type.isInstance(e)) {
                return type.cast(e);
            }
            throw new AssertionError("Unexpected exception", e);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static void validation() {
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { new Patient(1, "  ", 20, Contact.MISSING); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { new Patient(2, "A", -1, Contact.MISSING); }
        });
        equal(new BigDecimal("1000.00"), Validator.money(new BigDecimal("1000").stripTrailingZeros()));
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { Validator.fee("-10"); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { Validator.fee("1.255"); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { DateUtil.parse("2030-06-01 10:15"); }
        });
        InvalidDataException invalid = expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { DateUtil.parse("2030-02-29 10:00"); }
        });
        equal(true, invalid.getCause() != null);
        equal(SLOT, DateUtil.parse("2030-06-01 10:30"));
    }

    private static void independentIds() {
        Fixture f = new Fixture();
        equal(1L, f.patient.getId());
        equal(1L, f.doctor.getId());
        equal(false, f.patient.equals(f.doctor));
        equal(2L, f.clinic.patients().create("Leo", 30, "2025550103", "leo@example.com").getId());
        equal(3L, f.clinic.patients().create("Pat", 32, "2025550104", "pat@example.com").getId());
        equal(1L, f.book().getId());
        equal(2L, f.clinic.doctors().create("Dr Kim", 45, Specialization.PEDIATRICS,
                BigDecimal.TEN, "2025550105", "kim@example.com").getId());
        equal(2L, f.clinic.appointments().create(3, 2, SLOT).getId());
        equal(1L, new Fixture().book().getId());
    }

    private static void duplicateContacts() {
        Fixture f = new Fixture();
        String[][] rejected = {
            {"(202) 555-0101", "other@example.com"},
            {"2025550199", " Mira@Example.COM "},
            {"+202-555-0102", "other@example.com"},
            {"2025550199", "RAO@example.com"},
            {"invalid", "other@example.com"},
            {"2025550199", "bad@@example.com"},
            {"", "other@example.com"},
            {"2025550199", ""}
        };
        for (String[] input : rejected) {
            expect(InvalidDataException.class, new Check() {
                @Override
                public void run() { f.clinic.patients().create("Other", 31, input[0], input[1]); }
            });
            expect(InvalidDataException.class, new Check() {
                @Override
                public void run() {
                    f.clinic.doctors().create("Doctor", 40, Specialization.CARDIOLOGY,
                            BigDecimal.ONE, input[0], input[1]);
                }
            });
        }
        Patient patient = f.clinic.patients().create("Mira Sen", 29, "020 2555 0103", "Test@Example.COM");
        equal(2L, patient.getId());
        equal("02025550103", patient.getPhoneNumber());
        equal("test@example.com", patient.getEmail());
        equal(2L, f.clinic.doctors().create("Second", 40, Specialization.NEUROLOGY,
                BigDecimal.ONE, "2025550104", "next@example.com").getId());
    }

    private static void contactEdits() {
        Fixture f = new Fixture();
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() {
                f.clinic.patients().update(1, "Changed", 45, "202-555-0102", "new@example.com");
            }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() {
                f.clinic.doctors().update(1, "Changed", 38, Specialization.NEUROLOGY,
                        BigDecimal.ONE, "2025550104", "MIRA@example.com");
            }
        });
        equal("Mira Sen", f.clinic.patients().get(1).getName());
        equal("Dr Rao", f.clinic.doctors().get(1).getName());
        equal(new BigDecimal("800.00"), f.clinic.doctors().get(1).getFee());
        f.clinic.patients().update(1, "Mira", 30, "2025550101", "New@example.com");
        equal("new@example.com", f.clinic.patients().get(1).getEmail());
        f.clinic.doctors().delete(1);
        equal(2L, f.clinic.patients().create("Alex", 28, "2025550102", "rao@example.com").getId());
    }

    private static void counterPersistence() throws Exception {
        Path path = Files.createTempFile("clinic-counters-", ".csv");
        try {
            Fixture f = new Fixture();
            f.book();
            f.clinic.patients().create("Lee", 40, "2025550103", "lee@example.com");
            f.clinic.patients().delete(2);
            ClinicFile.save(f.clinic, path);
            Clinic restored = ClinicFile.load(path);
            Appointment visit = restored.appointments().get(1);
            equal("mira@example.com", visit.getPatient().getEmail());
            equal("2025550102", visit.getDoctor().getPhoneNumber());
            expect(InvalidDataException.class, new Check() {
                @Override
                public void run() { restored.patients().create("Other", 34, "2025550102", "p@example.com"); }
            });
            equal(3L, restored.patients().create("Lee", 40, "2025550103", "lee@example.com").getId());
            equal(2L, restored.doctors().create("Dr Z", 44, Specialization.PEDIATRICS,
                    BigDecimal.ONE, "2025550105", "z@example.com").getId());
            equal(2L, restored.appointments().create(3, 2, LocalDateTime.now().plusDays(1)
                    .withHour(10).withMinute(0).withSecond(0).withNano(0)).getId());
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void legacyRecords() throws Exception {
        Path path = Files.createTempFile("clinic-legacy-", ".csv");
        try {
            Files.write(path, Arrays.asList("MEDITRACK,1", "PATIENT,7,Sam,32", "NOTE,7,Follow up",
                    "DOCTOR,2,Dr Roy,40,CARDIOLOGY,500.00",
                    "APPOINTMENT,12,7,2,2025-07-06 10:30,CONFIRMED,500.00", "END,4"), StandardCharsets.UTF_8);
            Clinic clinic = ClinicFile.load(path);
            equal(Contact.MISSING, clinic.patients().get(7).getContact());
            clinic.patients().update(7, "Sam", 32, "2025550103", "sam@example.com");
            ClinicFile.save(clinic, path);
            Clinic restored = ClinicFile.load(path);
            Appointment old = restored.appointments().get(12);
            equal("sam@example.com", old.getPatient().getEmail());
            equal("Follow up", old.getPatient().getHistory().get(0));
            equal(Contact.MISSING, old.getDoctor().getContact());
            equal(8L, restored.patients().create("Next", 22, "2025550104", "next@example.com").getId());
            equal(3L, restored.doctors().create("Dr B", 40, Specialization.CARDIOLOGY,
                    BigDecimal.ONE, "2025550102", "b@example.com").getId());
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void concurrentContacts() throws InterruptedException {
        Clinic clinic = new Clinic(CLOCK);
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger attempts = new AtomicInteger();
        race(new Runnable() {
            @Override
            public void run() {
                try {
                    if (attempts.incrementAndGet() % 2 == 0) {
                        clinic.patients().create("Pat", 30, "2025550101", "p@example.com");
                    } else {
                        clinic.doctors().create("Dr Kim", 35, Specialization.NEUROLOGY,
                                BigDecimal.ONE, "202-555-0101", "kim@example.com");
                    }
                } catch (InvalidDataException e) {
                    equal("Phone number already registered.", e.getMessage());
                    rejected.incrementAndGet();
                }
            }
        });
        equal(7, rejected.get());
        equal(1, clinic.patients().list().size() + clinic.doctors().list().size());
    }

    private static void patients() {
        Fixture f = new Fixture();
        long id = f.patient.getId();
        Patient second = f.clinic.patients().create("Asha", 29, "2025550103", "asha@example.com");
        equal(second, f.clinic.patients().list().get(0));
        equal(f.patient, f.clinic.patients().searchPatient(id));
        equal(2, f.clinic.patients().searchPatient(29).size());
        equal(f.patient, f.clinic.patients().searchPatient("IRA").get(0));
        f.clinic.patients().addNote(id, "First visit");
        f.clinic.patients().update(id, "Mira", 30, "2025550101", "mira@example.com");
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.patients().update(id, "Other", 200, "2025550101", "mira@example.com"); }
        });
        equal("Mira", f.clinic.patients().get(id).getName());
        equal("First visit", f.clinic.patients().get(id).getHistory().get(0));
        f.clinic.patients().delete(id);
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.patients().get(id); }
        });
    }

    private static void doctors() {
        Fixture f = new Fixture();
        Doctor extra = f.clinic.doctors().create("Dr Roy", 42, Specialization.PEDIATRICS,
                BigDecimal.TEN, "2025550104", "roy@example.com");
        equal(Specialization.PEDIATRICS, f.clinic.doctors().get(extra.getId()).getSpecialization());
        equal(2, f.clinic.doctors().search("dr r").size());
        f.clinic.doctors().update(extra.getId(), "Dr Ray", 43, Specialization.CARDIOLOGY,
                BigDecimal.ONE, "2025550104", "ray@example.com");
        Doctor updated = f.clinic.doctors().get(extra.getId());
        equal(Specialization.CARDIOLOGY, updated.getSpecialization());
        equal(new BigDecimal("1.00"), updated.getFee());
        equal(0, f.clinic.doctors().search("Roy").size());
        equal(extra, f.clinic.doctors().search("RaY").get(0));
        f.clinic.doctors().delete(extra.getId());
        f.clinic.doctors().delete(f.doctor.getId());
        equal(true, f.clinic.doctors().list().isEmpty());
    }

    private static void identity() {
        Fixture f = new Fixture();
        Set<Patient> set = new HashSet<>();
        set.add(f.patient);
        f.patient.setName("Locally renamed");
        equal(true, set.contains(f.clinic.patients().get(f.patient.getId())));
        Appointment detached = f.book();
        detached.getDoctor().setFee(BigDecimal.ZERO);
        detached.getPatient().addNote("Local change");
        detached.cancel();
        Appointment stored = f.clinic.appointments().get(detached.getId());
        equal("Mira Sen", stored.getPatient().getName());
        equal(0, stored.getPatient().getHistory().size());
        equal(new BigDecimal("800.00"), stored.getDoctor().getFee());
        equal(AppointmentStatus.PENDING, stored.getStatus());
    }

    private static void copies() {
        Fixture f = new Fixture();
        f.patient.shallowCopy().addNote("Shared");
        Patient deep = f.patient.clone();
        deep.addNote("Private");
        equal(Arrays.asList("Shared"), f.patient.getHistory());
        expect(UnsupportedOperationException.class, new Check() {
            @Override
            public void run() { deep.getHistory().clear(); }
        });
        Appointment a = f.book();
        a.shallowCopy().getDoctor().setName("Shared doctor");
        Appointment clone = a.clone();
        clone.getDoctor().setName("Other doctor");
        clone.getPatient().addNote("Separate");
        equal("Shared doctor", a.getDoctor().getName());
        equal(0, a.getPatient().getHistory().size());
    }

    private static void lifecycle() {
        Fixture f = new Fixture();
        long id = f.confirmed().getId();
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().confirm(id); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.patients().delete(f.patient.getId()); }
        });
        f.clinic.appointments().cancel(id);
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.doctors().delete(f.doctor.getId()); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().confirm(id); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().cancel(id); }
        });
        expect(AppointmentNotFoundException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().get(-1); }
        });
        equal(AppointmentStatus.PENDING, f.book().getStatus());
        equal(AppointmentStatus.CANCELLED, f.clinic.appointments().get(id).getStatus());
        equal(id, f.clinic.appointments().list().get(0).getId());
    }

    private static void conflicts() {
        Fixture f = new Fixture();
        f.book();
        long other = f.clinic.patients().create("Ben", 32, "2025550105", "ben@example.com").getId();
        long doctor = f.clinic.doctors().create("Dr Ray", 33, Specialization.CARDIOLOGY,
                BigDecimal.ONE, "2025550104", "ray@example.com").getId();
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().create(other, f.doctor.getId(), SLOT); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().create(f.patient.getId(), doctor, SLOT); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { f.clinic.appointments().create(other, doctor, SLOT.minusDays(1)); }
        });
        equal(2L, f.clinic.appointments().create(other, doctor, SLOT).getId());
        equal(2, f.clinic.appointments().list().size());
    }

    private static void singletons() {
        equal(true, AppConfig.getInstance() == AppConfig.getInstance());
        AppointmentObserver observer = ConsoleNotifier.INSTANCE;
        equal(true, observer == ConsoleNotifier.INSTANCE);
    }

    private static void reminders() {
        Fixture f = new Fixture();
        List<String> events = new ArrayList<>();
        f.clinic.appointments().subscribe(new AppointmentObserver() {
            @Override
            public void onNotification(String message) {
                events.add(message);
            }
        });
        long id = f.confirmed().getId();
        ReminderTask task = new ReminderTask(f.clinic.appointments());
        task.run();
        task.run();
        equal(3, events.size());
        equal(true, events.get(2).startsWith("Reminder #"));
        f.clinic.appointments().cancel(id);
        new ReminderTask(f.clinic.appointments()).run();
        equal(4, events.size());
    }

    private static void billing() {
        Fixture f = new Fixture();
        long id = f.confirmed().getId();
        f.clinic.doctors().update(f.doctor.getId(), "Dr Rao", 42, Specialization.NEUROLOGY,
                BigDecimal.TEN, "2025550102", "rao@example.com");
        Appointment appointment = f.clinic.appointments().get(id);
        Payable ordinary = BillFactory.create(appointment, BillFactory.Visit.CONSULTATION, BillingStrategy.STANDARD);
        Payable extended = BillFactory.create(appointment, BillFactory.Visit.EXTENDED, BillingStrategy.MEMBER);
        equal(new BigDecimal("840.00"), ordinary.generateBill().getTotal());
        BillSummary result = extended.generateBill();
        equal(new BigDecimal("1000.00"), result.getSubtotal());
        equal(new BigDecimal("100.00"), result.getDiscount());
        equal(new BigDecimal("45.00"), result.getTax());
        equal(new BigDecimal("945.00"), result.getTotal());
    }

    private static void rounding() {
        Fixture f = new Fixture();
        f.clinic.doctors().update(f.doctor.getId(), "Dr Rao", 41, Specialization.CARDIOLOGY,
                new BigDecimal("0.10"), "2025550102", "rao@example.com");
        Appointment a = f.book();
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { BillFactory.create(a, BillFactory.Visit.CONSULTATION, BillingStrategy.STANDARD); }
        });
        a.confirm();
        equal(new BigDecimal("0.11"), BillFactory.create(a, BillFactory.Visit.CONSULTATION,
                BillingStrategy.STANDARD).generateBill().getTotal());
        a.cancel();
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { BillFactory.create(a, BillFactory.Visit.EXTENDED, BillingStrategy.MEMBER); }
        });
    }

    private static void serialization() throws Exception {
        BillSummary bill = BillFactory.create(new Fixture().confirmed(),
                BillFactory.Visit.CONSULTATION, BillingStrategy.MEMBER).generateBill();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(bill);
        }
        // Only deserialize bytes produced by this test. User files use validated CSV.
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            BillSummary copy = (BillSummary) input.readObject();
            equal(false, bill == copy);
            equal(bill.toString(), copy.toString());
            equal(new BigDecimal("756.00"), copy.getTotal());
        }
    }

    private static void csv() {
        equal(Arrays.asList("a", "b", ""), CSVUtil.parse("a,b,"));
        List<String> values = Arrays.asList("Lee, Ada", "say \"Hello\"", "Zoë", "");
        equal(values, CSVUtil.parse(CSVUtil.row(values.toArray())));
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { CSVUtil.parse("x,\"bad"); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { CSVUtil.parse("\"a\"b"); }
        });
        expect(InvalidDataException.class, new Check() {
            @Override
            public void run() { CSVUtil.row("two\nlines"); }
        });
    }

    private static void persistence() throws Exception {
        Path file = Files.createTempFile("meditrack-test-", ".csv");
        try {
            Fixture f = new Fixture();
            f.clinic.patients().addNote(f.patient.getId(), "Zoë, \"return\"");
            long id = f.confirmed().getId();
            f.clinic.doctors().update(f.doctor.getId(), "Dr Rao", 42, Specialization.NEUROLOGY,
                    BigDecimal.ONE, "2025550102", "rao@example.com");
            ClinicFile.save(f.clinic, file);
            Clinic restored = ClinicFile.load(file);
            restored.patients().update(f.patient.getId(), "Updated", 30, "2025550101", "mira@example.com");
            Appointment visit = restored.appointments().get(id);
            equal("Updated", visit.getPatient().getName());
            equal("Zoë, \"return\"", visit.getPatient().getHistory().get(0));
            equal(new BigDecimal("800.00"), visit.getBookedFee());
            equal(new BigDecimal("1.00"), visit.getDoctor().getFee());
            equal(AppointmentStatus.CONFIRMED, visit.getStatus());
            Files.write(file, Arrays.asList("MEDITRACK,1", "PATIENT,90000,Rin,25", "END,1"),
                    StandardCharsets.UTF_8);
            equal(true, ClinicFile.load(file).patients().create("Next", 22, "2025550103", "next@example.com").getId() > 90000);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void replaceSnapshot() throws Exception {
        Path directory = Files.createTempDirectory("meditrack-snapshot-");
        Path file = directory.resolve("clinic.csv");
        try {
            Fixture f = new Fixture();
            long id = f.confirmed().getId();
            ClinicFile.save(f.clinic, file);
            f.clinic.appointments().cancel(id);
            ClinicFile.save(f.clinic, file);
            Clinic restored = ClinicFile.load(file);
            equal(1, restored.appointments().list().size());
            equal(AppointmentStatus.CANCELLED, restored.appointments().get(id).getStatus());
            ClinicFile.save(new Clinic(CLOCK), file);
            equal(Arrays.asList("MEDITRACK,2", "COUNTERS,0,0,0", "END,1"), Files.readAllLines(file, StandardCharsets.UTF_8));
            equal(true, ClinicFile.load(file).patients().list().isEmpty());
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
    }

    private static void badFiles() throws Exception {
        Path file = Files.createTempFile("meditrack-corrupt-", ".csv");
        try {
            String[] broken = {
                "MEDITRACK,1\nPATIENT,1,A,20\nPATIENT,1,B,30\nEND,2",
                "MEDITRACK,2\nCOUNTERS,1,1,0\nPATIENT,1,A,20,2025550101,a@example.com\n"
                        + "DOCTOR,1,B,30,CARDIOLOGY,8,202-555-0101,b@example.com\nEND,3",
                "MEDITRACK,2\nCOUNTERS,1,1,0\nPATIENT,1,A,20,2025550101,a@example.com\n"
                        + "DOCTOR,1,B,30,CARDIOLOGY,8,2025550102,A@example.com\nEND,3",
                "MEDITRACK,2\nCOUNTERS,1,0,0\nPATIENT,2,A,20,2025550101,a@example.com\nEND,2",
                "MEDITRACK,2\nCOUNTERS,1,0,0\nPATIENT,1,A,20,,a@example.com\nEND,2",
                "MEDITRACK,1\nAPPOINTMENT,2,6,7,2030-06-01 10:30,PENDING,500.00\nEND,1",
                "MEDITRACK,1\nNOTE,3,Missing patient\nEND,1",
                "MEDITRACK,1\nPATIENT,1,Incomplete",
                "MEDITRACK,1\nPATIENT,1,A,20\nEND,2",
                "MEDITRACK,1\nPATIENT,1,A,20\n",
                "MEDITRACK,2\nEND,0",
                "MEDITRACK,1\nDOCTOR,1,A,34,UNKNOWN,99\nEND,1"
            };
            for (String bad : broken) {
                Files.write(file, bad.getBytes(StandardCharsets.UTF_8));
                try {
                    ClinicFile.load(file);
                    throw new AssertionError("Malformed snapshot accepted");
                } catch (InvalidDataException e) {
                    equal(true, e.getMessage().contains("line "));
                    equal(true, e.getCause() != null);
                }
                equal(bad, new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void race(Runnable action) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> workers = new ArrayList<>();
        List<Throwable> failures = new java.util.concurrent.CopyOnWriteArrayList<>();
        for (int i = 0; i < 8; i++) {
            Thread thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        start.await();
                        action.run();
                    } catch (Throwable failure) {
                        failures.add(failure);
                    }
                }
            });
            workers.add(thread);
            thread.start();
        }
        start.countDown();
        for (Thread worker : workers) {
            worker.join();
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("Worker failed", failures.get(0));
        }
    }

    static void concurrentIds() throws InterruptedException {
        IdGenerator generator = new IdGenerator();
        Set<Long> ids = ConcurrentHashMap.newKeySet();
        race(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 250; i++) {
                    ids.add(generator.next(Type.PATIENT));
                }
            }
        });
        equal(2000, ids.size());
        equal(1L, generator.next(Type.DOCTOR));
        equal(1L, generator.next(Type.APPOINTMENT));
    }

    private static void concurrentBooking() throws InterruptedException {
        Fixture f = new Fixture();
        AtomicInteger rejected = new AtomicInteger();
        race(new Runnable() {
            @Override
            public void run() {
                try {
                    f.book();
                } catch (InvalidDataException e) {
                    equal(true, e.getMessage().contains("already booked"));
                    rejected.incrementAndGet();
                }
            }
        });
        equal(7, rejected.get());
        equal(1, f.clinic.appointments().list().size());
    }
}

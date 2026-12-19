package com.airtribe.meditrack.test;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Bill;
import com.airtribe.meditrack.entity.BillSummary;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.service.Clinic;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.IdGenerator.Type;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import static com.airtribe.meditrack.test.ConsoleSession.lastAction;
import static com.airtribe.meditrack.test.ConsoleSession.occurrences;

/**
 * Numbered requirements from the supplied test plan. Each case has isolated data.
 * Pass IDs such as TC_22 and TC_74 to run just those cases.
 */
public final class AcceptanceTests {
    private static final String PATIENT = "1\nMira Sen\n29\n2025550101\nmira@example.com";
    private static final String OTHER = "1\nLeo Roy\n35\n2025550103\nleo@example.com";
    private static final String DOCTOR = "7\nDr Rao\n41\n2\n800.00\n2025550102\nrao@example.com";
    private static final String SECOND = "7\nDr Roy\n42\n2\n900.00\n2025550104\nroy@example.com";
    private static final String THIRD = "7\nDr Kim\n36\n3\n700.00\n2025550105\nkim@example.com";
    private static final String EDIT_PATIENT = "3\n1\nMira Ray\n30\n2025550111\nray@example.com";
    private static final String EDIT_DOCTOR = "9\n1\nDr Ali\n44\n3\n950.50\n2025550112\nali@example.com";
    private static final String SLOT = LocalDate.now().plusDays(3) + " 10:30";
    private static final String BOOK = "12\n1\n1\n" + SLOT;
    private static final String VISIT = PATIENT + "\n" + DOCTOR + "\n" + BOOK;
    private static final String CONFIRMED = VISIT + "\n14\n1";
    private static final String BILL = "16\n1\n1\n1";
    private static final String STANDARD = "Appointment #1 | Subtotal 800.00 | Discount 0.00 | Tax 40.00 | Total INR 840.00";

    private AcceptanceTests() { }

    public static void main(String[] args) throws Exception {
        Set<Integer> selected = new LinkedHashSet<>();
        if (args.length == 0) {
            for (int id = 1; id <= 63; id++) {
                selected.add(id);
            }
            for (int id = 74; id <= 80; id++) {
                selected.add(id);
            }
        } else {
            for (String arg : args) {
                if (!arg.matches("TC_(0[1-9]|[1-5][0-9]|6[0-3]|7[4-9]|80)")) {
                    throw new IllegalArgumentException("Unknown test ID " + arg + ". Use TC_01..TC_63 or TC_74..TC_80.");
                }
                selected.add(Integer.parseInt(arg.substring(3)));
            }
        }
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        for (int id : selected) {
            String label = String.format(Locale.ROOT, "TC_%02d", id);
            if (id == 80) {
                System.out.println("N/A   TC_80  Optional AI workflow outside the selected bonuses A and B");
                skipped++;
                continue;
            }
            try (ConsoleSession console = new ConsoleSession()) {
                execute(id, console);
            } catch (AssertionError | Exception failure) {
                failed++;
                System.err.println("FAIL  " + label);
                failure.printStackTrace(System.err);
                continue;
            }
            passed++;
            System.out.println("PASS  " + label);
        }
        System.out.println("Test plan: " + passed + " passed, " + failed + " failed, " + skipped + " not applicable");
        if (failed > 0) {
            throw new AssertionError("One or more numbered tests failed.");
        }
    }

    private static void execute(int id, ConsoleSession console) throws Exception {
        if (id <= 12) {
            patients(id, console);
        } else if (id <= 22) {
            doctors(id, console);
        } else if (id <= 37) {
            appointments(id, console);
        } else if (id <= 45) {
            billing(id, console);
        } else if (id <= 53) {
            menu(id, console);
        } else if (id <= 59) {
            persistence(id, console);
        } else if (id <= 63) {
            patterns(id, console);
        } else {
            workflows(id, console);
        }
    }

    private static void contains(String text, String... expected) {
        for (String part : expected) {
            if (!text.contains(part)) {
                throw new AssertionError("Missing [" + part + "] in\n" + text);
            }
        }
    }

    private static void excludes(String text, String part) {
        if (text.contains(part)) {
            throw new AssertionError("Unexpected [" + part + "] in\n" + text);
        }
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }

    private static void patients(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 1:
                contains(c.run(PATIENT, OTHER), "Patient #1 Mira Sen", "Patient #2 Leo Roy");
                break;
            case 2:
                out = c.reject(3, 1, "", 28, "2025550188", "a@example.com",
                        1, "Pat", 28, "", "a@example.com", 1, "Pat", 28, "2025550188", "", 2);
                contains(out, "Name must", "Phone number must", "Email must", "No patients registered.");
                break;
            case 3:
                out = c.reject(3, 1, "Pat", -1, "2025550188", "a@example.com",
                        1, "Pat", 131, "2025550188", "a@example.com", 1, "Pat", "age", 2);
                contains(out, "Age must be between", "Enter a whole number.", "No patients registered.");
                break;
            case 4:
                out = lastAction(c.run(PATIENT, OTHER.replace("Leo Roy", "Mira Sen"), 2));
                contains(out, "Patient #1 Mira Sen", "Patient #2 Mira Sen", "leo@example.com");
                break;
            case 5:
                out = lastAction(c.run(PATIENT, OTHER, 2));
                contains(out, "Patient #1 Mira Sen (age 29)", "Patient #2 Leo Roy (age 35)");
                equal(2, occurrences(out, "Patient #"));
                break;
            case 6:
                contains(c.run(2), "No patients registered.");
                break;
            case 7:
                out = lastAction(c.run(PATIENT, EDIT_PATIENT, 2));
                contains(out, "Patient #1 Mira Ray (age 30) | 2025550111 | ray@example.com");
                excludes(out, "Mira Sen");
                break;
            case 8:
                contains(c.reject(1, 3, 99), "No matching patient with ID 99.");
                break;
            case 9:
                contains(c.run(PATIENT, 4, 1, 2), "Patient deleted.", "No patients registered.");
                break;
            case 10:
                out = c.reject(1, VISIT, 4, 1, 19, 1);
                contains(out, "Cannot delete a person referenced by appointment history.");
                contains(lastAction(out), "Appointment #1", "Mira Sen with Dr Rao", "PENDING");
                break;
            case 11:
                for (String query : Arrays.asList("1\n1", "2\niRa", "3\n29")) {
                    out = lastAction(c.run(PATIENT, OTHER, 5, query));
                    contains(out, "Patient #1 Mira Sen");
                    excludes(out, "Leo Roy");
                }
                break;
            case 12:
                out = c.reject(1, PATIENT, 5, 1, 42, 5, 2, "Nobody", 5, 3, 80);
                contains(out, "No matching patient with ID 42.");
                equal(2, occurrences(out, "No matching records."));
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void doctors(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 13:
                contains(c.run(DOCTOR, SECOND), "Doctor #1 Dr Rao", "Doctor #2 Dr Roy");
                break;
            case 14:
                out = c.reject(3, 7, "", 41, 2, 800, "2025550102", "a@example.com",
                        7, "Dr R", 41, 2, 800, "", "a@example.com", 7, "Dr R", 41, 2, 800, "2025550102", "", 8);
                contains(out, "Name must", "Phone number must", "Email must", "No doctors registered.");
                break;
            case 15:
                contains(c.reject(1, 7, "Dr A", 42, 100, 8), "Select one of the listed numbers.", "No doctors registered.");
                break;
            case 16:
                out = c.reject(2, 7, "Dr A", 42, 1, "-1", 7, "Dr A", 42, 1, "abc", 8);
                equal(2, occurrences(out, "Enter a non-negative fee"));
                contains(out, "No doctors registered.");
                break;
            case 17:
                out = lastAction(c.run(DOCTOR, THIRD, 8));
                contains(out, "Doctor #1 Dr Rao (age 41) | 2025550102 | rao@example.com | CARDIOLOGY | INR 800.00",
                        "Doctor #2 Dr Kim (age 36) | 2025550105 | kim@example.com | DERMATOLOGY | INR 700.00");
                break;
            case 18:
                out = lastAction(c.run(DOCTOR, EDIT_DOCTOR, 8));
                contains(out, "Doctor #1 Dr Ali (age 44) | 2025550112 | ali@example.com | DERMATOLOGY | INR 950.50");
                excludes(out, "Dr Rao");
                break;
            case 19:
                contains(c.run(DOCTOR, 10, 1, 8), "Doctor deleted.", "No doctors registered.");
                break;
            case 20:
                out = c.reject(1, CONFIRMED, 10, 1, 19, 1);
                contains(out, "Cannot delete a person referenced by appointment history.");
                contains(lastAction(out), "Mira Sen with Dr Rao", "CONFIRMED");
                break;
            case 21:
                equal(2, occurrences(c.reject(2, 9, 77, 10, 77), "No matching doctor with ID 77."));
                break;
            case 22:
                for (String query : Arrays.asList("2\ndr r", "3\n2")) {
                    out = lastAction(c.run(DOCTOR, SECOND, THIRD, 11, query));
                    contains(out, "Doctor #1 Dr Rao", "Doctor #2 Dr Roy");
                    excludes(out, "Dr Kim");
                }
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void appointments(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 23:
                out = c.run(VISIT, 12, 1, 1, SLOT.replace("10:30", "11:00"));
                contains(out, "Booked Appointment #1 " + SLOT, "Booked Appointment #2", "PENDING");
                break;
            case 24:
                contains(c.reject(1, PATIENT, DOCTOR, 12, 9, 1, SLOT, 13),
                        "No matching patient with ID 9.", "No appointments booked.");
                break;
            case 25:
                contains(c.reject(1, PATIENT, DOCTOR, 12, 1, 9, SLOT, 13),
                        "No matching doctor with ID 9.", "No appointments booked.");
                break;
            case 26:
                contains(c.reject(1, 12, 13), "Register a patient and a doctor before booking.", "No appointments booked.");
                break;
            case 27:
                contains(c.reject(1, PATIENT, DOCTOR, 12, 1, 1, "2000-01-01 10:30", 13),
                        "Select a future time.", "No appointments booked.");
                break;
            case 28:
                out = c.reject(3, PATIENT, DOCTOR, 12, 1, 1, "2031-02-29 12:00",
                        12, 1, 1, "2030-01-01 25:00", 12, 1, 1, "2030-01-01 11:25", 13);
                equal(2, occurrences(out, "Use a valid date and time"));
                contains(out, "Choose a slot on the hour or half hour.", "No appointments booked.");
                break;
            case 29:
                out = c.reject(1, CONFIRMED, OTHER, 12, 2, 1, SLOT, 13);
                contains(out, "already booked at that time");
                equal(1, occurrences(lastAction(out), "Appointment #"));
                break;
            case 30:
                out = c.reject(1, VISIT, SECOND, 12, 1, 2, SLOT, 13);
                contains(out, "already booked at that time");
                equal(1, occurrences(lastAction(out), "Appointment #"));
                break;
            case 31:
                out = lastAction(c.run(VISIT, OTHER, SECOND, 12, 2, 2, SLOT, 13));
                contains(out, "Appointment #1 " + SLOT + " | Mira Sen with Dr Rao",
                        "Appointment #2 " + SLOT + " | Leo Roy with Dr Roy");
                break;
            case 32:
                out = lastAction(c.run(CONFIRMED, 19, 1));
                contains(out, "Appointment #1 " + SLOT + " | Mira Sen with Dr Rao | CONFIRMED | INR 800.00");
                break;
            case 33:
                contains(c.reject(1, 19, 55), "No appointment with ID 55");
                break;
            case 34:
                out = c.run(CONFIRMED, 15, 1, 19, 1);
                contains(lastAction(out), "Appointment #1", "CANCELLED");
                break;
            case 35:
                out = c.reject(1, VISIT, 15, 1, 15, 1, 13);
                contains(out, "Appointment already cancelled.");
                equal(1, occurrences(out, "[Clinic] Cancelled appointment #1"));
                equal(1, occurrences(lastAction(out), "CANCELLED"));
                break;
            case 36:
                out = c.reject(1, 15, 55);
                contains(out, "No appointment with ID 55");
                excludes(out, "[Clinic] Cancelled");
                break;
            case 37:
                out = lastAction(c.run(VISIT, 15, 1, BOOK, 13));
                contains(out, "Appointment #1 " + SLOT + " | Mira Sen with Dr Rao | CANCELLED",
                        "Appointment #2 " + SLOT + " | Mira Sen with Dr Rao | PENDING");
                break;
            default: throw new AssertionError(id);
        }
    }

    /** Build a valid, confirmed booking for checks that need a Java object or a runtime class. */
    private static Appointment confirmedVisit(Clinic clinic) {
        long patient = clinic.patients().create("Mira Sen", 29, "2025550101", "mira@example.com").getId();
        long doctor = clinic.doctors().create("Dr Rao", 41, Specialization.CARDIOLOGY,
                new BigDecimal("800.00"), "2025550102", "rao@example.com").getId();
        long id = clinic.appointments().create(patient, doctor, DateUtil.parse(SLOT)).getId();
        clinic.appointments().confirm(id);
        return clinic.appointments().get(id);
    }

    private static void billing(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 38:
                contains(lastAction(c.run(CONFIRMED, BILL)), STANDARD);
                out = c.run(VISIT, 16, 1, "n", 19, 1);
                contains(out, "Appointment remains pending. No bill generated.");
                contains(lastAction(out), "PENDING");
                excludes(out, "Total INR");
                break;
            case 39:
                BillSummary summary = BillFactory.create(confirmedVisit(new Clinic()), BillFactory.Visit.CONSULTATION,
                        BillingStrategy.STANDARD).generateBill();
                equal(new BigDecimal("800.00"), summary.getSubtotal());
                equal(new BigDecimal("0.00"), summary.getDiscount());
                equal(new BigDecimal("40.00"), summary.getTax());
                equal(new BigDecimal("840.00"), summary.getTotal());
                break;
            case 40:
                // Tax of 6.175 on 123.50 rounds up to 6.18.
                out = lastAction(c.run(CONFIRMED.replace("800.00", "123.50"), BILL));
                contains(out, "Subtotal 123.50 | Discount 0.00 | Tax 6.18 | Total INR 129.68");
                break;
            case 41:
                out = c.reject(1, 16, 42);
                contains(out, "No appointment with ID 42");
                excludes(out, "Total INR");
                break;
            case 42:
                out = c.reject(1, CONFIRMED, 15, 1, 16, 1);
                contains(out, "Cannot bill a cancelled appointment.");
                excludes(out, "Total INR");
                break;
            case 43:
                // Reprints do not record a payment, change the visit or alter the stored CSV.
                out = c.run(CONFIRMED, 18, BILL, BILL, 19, 1);
                equal(2, occurrences(out, STANDARD));
                contains(lastAction(out), "CONFIRMED");
                excludes(out, "Save changes?");
                byte[] before = Files.readAllBytes(c.csv);
                contains(c.reload(BILL, 18), STANDARD);
                equal(true, Arrays.equals(before, Files.readAllBytes(c.csv)));
                break;
            case 44:
                Clinic clinic = new Clinic();
                Appointment original = confirmedVisit(clinic);
                BillSummary receipt = BillFactory.create(original, BillFactory.Visit.CONSULTATION,
                        BillingStrategy.STANDARD).generateBill();
                clinic.doctors().update(original.getDoctor().getId(), "Dr Rao", 42, Specialization.CARDIOLOGY,
                        new BigDecimal("999.99"), "2025550102", "rao@example.com");
                equal(new BigDecimal("999.99"), clinic.doctors().get(1).getFee());
                equal(new BigDecimal("800.00"), receipt.getSubtotal());
                equal(new BigDecimal("840.00"), receipt.getTotal());
                equal(STANDARD, receipt.toString());
                equal(STANDARD, BillFactory.create(clinic.appointments().get(1),
                        BillFactory.Visit.CONSULTATION, BillingStrategy.STANDARD).receipt());
                break;
            case 45:
                out = c.run(CONFIRMED, BILL, 16, 1, 1, 2, 16, 1, 2, 1, 16, 1, 2, 2);
                contains(out, STANDARD, "Subtotal 800.00 | Discount 80.00 | Tax 36.00 | Total INR 756.00",
                        "Subtotal 1000.00 | Discount 0.00 | Tax 50.00 | Total INR 1050.00",
                        "Subtotal 1000.00 | Discount 100.00 | Tax 45.00 | Total INR 945.00");
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void menu(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 46:
                contains(c.run(), "MediTrack | Clinic console", "Patients", "Doctors", "Visits", "Choice: ");
                break;
            case 47:
                // The session appends option 0 to exit. Delete only unreferenced profiles.
                out = c.run(PATIENT, 2, EDIT_PATIENT, OTHER, 4, 2, 6, 1, "First visit", 5, 1, 1,
                        DOCTOR, 8, EDIT_DOCTOR, SECOND, 10, 2, 11, 2, "Ali",
                        BOOK, 13, 14, 1, BILL, 15, 1, 19, 1, 17, 18);
                contains(out, "Patient deleted.", "First visit", "Doctor deleted.", "Dr Ali",
                        "Booked Appointment #1", "Confirmed appointment #1", "Total INR 998.03",
                        "Cancelled appointment #1", "CANCELLED", "CSV location:", "Saved ");
                equal(true, Files.exists(c.csv));
                equal(2, occurrences(out, "Patient #1 Mira Sen"));
                equal(2, occurrences(out, "Doctor #1 Dr Rao"));
                equal(2, occurrences(out, "Doctor #1 Dr Ali"));
                equal(2, occurrences(out, " | PENDING | "));
                break;
            case 48:
                equal(2, occurrences(c.reject(2, -1, 99), "Choose a number from 0 to 19."));
                break;
            case 49:
                out = c.reject(2, "word", 1, "Pat", "old", 2);
                equal(2, occurrences(out, "Enter a whole number."));
                contains(out, "No patients registered.");
                break;
            case 50:
                out = c.reject(3, "", "!@#", 1, "!!!", 23, "2025550101", "p@example.com", 2);
                contains(out, "Enter a whole number.", "Name must include at least one letter.",
                        "No patients registered.");
                break;
            case 51:
                out = c.run(CONFIRMED, BILL, 6, 1, "Check history", 5, 1, 1, 15, 1, BOOK, 13);
                contains(out, STANDARD, "Check history", "Booked Appointment #2");
                contains(lastAction(out), "CANCELLED", "PENDING");
                break;
            case 52:
                out = c.reject(2, 1, "Pat", 32, "123", "p@example.com", PATIENT,
                        7, "Dr A", 42, 2, "abc", DOCTOR, BOOK);
                contains(out, "Enter a phone number", "Enter a non-negative fee", "Patient #1 Mira Sen",
                        "Doctor #1 Dr Rao", "Booked Appointment #1");
                break;
            case 53:
                equal(1, occurrences(c.run(), "MediTrack | Clinic console"));
                contains(c.run(PATIENT), "Save changes?");
                equal(false, Files.exists(c.csv));
                contains(c.run(PATIENT, 0, "y"), "Saved ");
                equal(true, Files.exists(c.csv));
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void persistence(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 54:
                contains(c.run(CONFIRMED, 6, 1, "Note, first visit", 18), "Saved ");
                out = new String(Files.readAllBytes(c.csv), StandardCharsets.UTF_8);
                contains(out, "MEDITRACK,2", "COUNTERS,1,1,1", "PATIENT,1,Mira Sen,29,2025550101,mira@example.com",
                        "NOTE,1,\"Note, first visit\"", "DOCTOR,1,Dr Rao,41,CARDIOLOGY,800.00,2025550102,rao@example.com",
                        "APPOINTMENT,1,1,1," + SLOT + ",CONFIRMED,800.00", "END,5");
                break;
            case 55:
                c.run(CONFIRMED, 6, 1, "History preserved", 18);
                out = c.reload(5, 1, 1, 8, 19, 1, BILL);
                contains(out, "Loaded ", "History preserved", "Doctor #1 Dr Rao", "CONFIRMED", STANDARD);
                break;
            case 56:
                contains(c.reload(2), "No saved clinic found.", "No patients registered.");
                equal(false, Files.exists(c.csv));
                Files.createFile(c.csv);
                contains(c.reload(8), "Saved file is empty.", "No doctors registered.");
                equal(0L, Files.size(c.csv));
                contains(c.reload(PATIENT, 18), "Patient #1 Mira Sen", "Saved ");
                break;
            case 57:
                for (String bad : Arrays.asList("bad header", "MEDITRACK,2\nCOUNTERS,1,0,0\nPATIENT,1,broken",
                        "MEDITRACK,1\nNOTE,1,missing patient\nEND,1")) {
                    byte[] bytes = bad.getBytes(StandardCharsets.UTF_8);
                    Files.write(c.csv, bytes);
                    out = c.rejectLoad();
                    contains(out, "Unable to load clinic.", "line ");
                    excludes(out, "MediTrack | Clinic console");
                    equal(true, Arrays.equals(bytes, Files.readAllBytes(c.csv)));
                }
                break;
            case 58:
                c.run(VISIT, OTHER, 4, 2, 18);
                out = c.reload(OTHER, SECOND, 12, 3, 2, SLOT, 18);
                contains(out, "Patient #3 Leo Roy", "Doctor #2 Dr Roy", "Booked Appointment #2");
                contains(c.reload(13), "Mira Sen with Dr Rao", "Leo Roy with Dr Roy");
                break;
            case 59:
                c.run(PATIENT, OTHER, DOCTOR, SECOND, 18);
                c.reload(EDIT_PATIENT, EDIT_DOCTOR, 4, 2, 10, 2, 18);
                out = c.reload(2, 8);
                contains(out, "Patient #1 Mira Ray", "Doctor #1 Dr Ali", "950.50");
                excludes(out, "Leo Roy");
                excludes(out, "Dr Roy");
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void patterns(int id, ConsoleSession c) throws Exception {
        switch (id) {
            case 60:
                IdGenerator generator = new IdGenerator();
                for (long expected = 1; expected <= 100; expected++) {
                    for (Type type : Type.values()) {
                        equal(expected, generator.next(type));
                    }
                }
                generator.reserveThrough(Type.PATIENT, 180);
                equal(181L, generator.next(Type.PATIENT));
                equal(101L, generator.next(Type.DOCTOR));
                equal(101L, generator.next(Type.APPOINTMENT));
                break;
            case 61:
                Appointment visit = confirmedVisit(new Clinic());
                Bill regular = BillFactory.create(visit, BillFactory.Visit.CONSULTATION, BillingStrategy.STANDARD);
                Bill extended = BillFactory.create(visit, BillFactory.Visit.EXTENDED, BillingStrategy.STANDARD);
                equal(Bill.class, regular.getClass());
                equal(false, regular.getClass().equals(extended.getClass()));
                equal(new BigDecimal("800.00"), regular.generateBill().getSubtotal());
                equal(new BigDecimal("1000.00"), extended.generateBill().getSubtotal());
                break;
            case 62:
                String events = c.run(VISIT, 15, 1);
                equal(1, occurrences(events, "[Clinic] Booked Appointment #1"));
                equal(1, occurrences(events, "[Clinic] Cancelled appointment #1"));
                break;
            case 63:
                TestRunner.concurrentIds();
                break;
            default: throw new AssertionError(id);
        }
    }

    private static void workflows(int id, ConsoleSession c) throws Exception {
        String out;
        switch (id) {
            case 74:
                out = c.run(VISIT, 16, 1, "y", 1, 1);
                contains(out, "Patient #1 Mira Sen", "Doctor #1 Dr Rao", "Booked Appointment #1",
                        "Confirm before billing?", "Confirmed appointment #1", STANDARD);
                break;
            case 75:
                out = lastAction(c.run(VISIT, 15, 1, 19, 1));
                contains(out, "Appointment #1 " + SLOT, "CANCELLED");
                break;
            case 76:
                out = c.reject(1, VISIT, BOOK, 15, 1, BOOK, 13);
                contains(out, "already booked at that time", "Cancelled appointment #1", "Booked Appointment #2");
                contains(lastAction(out), "Appointment #1 " + SLOT + " | Mira Sen with Dr Rao | CANCELLED",
                        "Appointment #2 " + SLOT + " | Mira Sen with Dr Rao | PENDING");
                equal(2, occurrences(lastAction(out), "Appointment #"));
                break;
            case 77:
                out = c.run(PATIENT, EDIT_PATIENT, 5, 2, "Ray", 4, 1, 2);
                equal(2, occurrences(out, "Patient #1 Mira Ray (age 30)"));
                contains(out, "Patient deleted.");
                contains(lastAction(out), "No patients registered.");
                break;
            case 78:
                out = c.run(PATIENT, DOCTOR, 9, 1, "Dr Rao", 41, 2, "950.50", "", "",
                        BOOK, 16, 1, "y", 1, 1);
                contains(out, "PENDING | INR 950.50", "Subtotal 950.50 | Discount 0.00 | Tax 47.53 | Total INR 998.03");
                break;
            case 79:
                c.run(CONFIRMED, 18);
                out = c.reload(2, 8, 13);
                contains(out, "Loaded ", "Patient #1 Mira Sen (age 29) | 2025550101 | mira@example.com",
                        "Doctor #1 Dr Rao (age 41) | 2025550102 | rao@example.com",
                        "Appointment #1 " + SLOT + " | Mira Sen with Dr Rao | CONFIRMED | INR 800.00");
                break;
            default: throw new AssertionError(id);
        }
    }
}

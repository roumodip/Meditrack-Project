package com.airtribe.meditrack;

import com.airtribe.meditrack.billing.BillFactory;
import com.airtribe.meditrack.billing.BillingStrategy;
import com.airtribe.meditrack.constants.AppConfig;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.interfaces.Payable;
import com.airtribe.meditrack.service.Clinic;
import com.airtribe.meditrack.service.ClinicFile;
import com.airtribe.meditrack.service.ConsoleNotifier;
import com.airtribe.meditrack.service.ReminderTask;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.Timer;

/** Menu-driven entry point. Use --demo for a read-only example or --loadData to resume. */
public final class Main {
    private static final Path DATA_FILE = AppConfig.getInstance().getDataFile();
    private final Clinic clinic;
    private final Scanner input;
    private boolean changed;

    private Main(Clinic clinic, Scanner input) {
        this.clinic = clinic;
        this.input = input;
        clinic.appointments().subscribe(ConsoleNotifier.INSTANCE);
    }

    public static void main(String[] args) {
        try (Scanner input = new Scanner(System.in, "UTF-8")) {
            if (args.length == 1 && "--demo".equals(args[0])) {
                new Main(new Clinic(), input).demo();
                return;
            }
            boolean resume = args.length == 1 && "--loadData".equals(args[0]);
            if (args.length > 0 && !resume) {
                System.out.println("Usage: java -jar build/meditrack.jar [--loadData | --demo | --help]");
                if (args.length != 1 || !"--help".equals(args[0])) {
                    System.exit(2);
                }
                return;
            }
            boolean missing = Files.notExists(DATA_FILE);
            boolean empty = !missing && Files.isRegularFile(DATA_FILE) && Files.size(DATA_FILE) == 0;
            if (!missing && !empty && !resume) {
                System.out.print("Saved clinic found. Load it? [y/N] ");
                if (!input.hasNextLine() || !"y".equalsIgnoreCase(input.nextLine().trim())) {
                    System.out.println("Exiting without changing the saved file.");
                    return;
                }
                resume = true;
            }
            Clinic clinic;
            if (resume && !missing && !empty) {
                clinic = ClinicFile.load(DATA_FILE);
                System.out.println("Loaded " + DATA_FILE);
            } else {
                if (resume || empty) {
                    System.out.println((missing ? "No saved clinic found." : "Saved file is empty.")
                            + " Starting an empty clinic.");
                }
                clinic = new Clinic();
            }
            new Main(clinic, input).run();
        } catch (IOException | InvalidDataException e) {
            System.err.println("Unable to load clinic. " + e.getMessage());
            System.exit(1);
        }
    }

    private void run() {
        Timer timer = new Timer("clinic-reminders", true);
        timer.schedule(new ReminderTask(clinic.appointments()), 0, 60_000);
        try {
            while (true) {
                System.out.println("\nMediTrack | Clinic console");
                System.out.println("Patients   1 Add     2 List    3 Edit      4 Delete    5 Search    6 Note");
                System.out.println("Doctors    7 Add     8 List    9 Edit     10 Delete   11 Search");
                System.out.println("Appointments    12 Book   13 List   14 Confirm  15 Cancel   16 Bill");
                System.out.println("Clinic    17 Data file   18 Save   19 View visit by ID    0 Exit");
                try {
                    int choice = number("Choice");
                    if (choice == 0) {
                        if (!changed) {
                            return;
                        }
                        String answer = ask("Save changes? [y = save, n = discard, Enter = back]");
                        if ("y".equalsIgnoreCase(answer)) {
                            save();
                            return;
                        }
                        if ("n".equalsIgnoreCase(answer)) {
                            return;
                        }
                    } else {
                        handle(choice);
                    }
                } catch (InvalidDataException e) {
                    System.out.println("Check input. " + e.getMessage());
                } catch (IOException e) {
                    System.err.println("Save failed. " + e.getMessage());
                }
            }
        } catch (NoSuchElementException end) {
            System.out.println(changed ? "Input closed. Unsaved changes discarded." : "Input closed.");
        } finally {
            timer.cancel();
        }
    }

    private void handle(int choice) throws IOException {
        switch (choice) {
            case 1:
                System.out.println(clinic.patients().create(ask("Patient name"), number("Age"),
                        ask("Phone number"), ask("Email")));
                break;
            case 2:
                display(clinic.patients().list(), "No patients registered.");
                return;
            case 3:
                Patient patient = clinic.patients().get(id("Patient"));
                System.out.println(clinic.patients().update(patient.getId(), ask("New name"), number("Age"),
                        contactField("Phone number", patient.getPhoneNumber()),
                        contactField("Email", patient.getEmail())));
                break;
            case 4:
                clinic.patients().delete(id("Patient"));
                System.out.println("Patient deleted.");
                break;
            case 5:
                searchPatients();
                return;
            case 6:
                clinic.patients().addNote(id("Patient"), ask("History note"));
                System.out.println("Note added.");
                break;
            case 7:
                System.out.println(clinic.doctors().create(ask("Doctor name"), number("Age"),
                        choose(Specialization.values()), Validator.fee(ask("Fee in INR")),
                        ask("Phone number"), ask("Email")));
                break;
            case 8:
                display(clinic.doctors().list(), "No doctors registered.");
                return;
            case 9:
                Doctor doctor = clinic.doctors().get(id("Doctor"));
                System.out.println(clinic.doctors().update(doctor.getId(), ask("New name"), number("Age"),
                        choose(Specialization.values()), Validator.fee(ask("Fee in INR")),
                        contactField("Phone number", doctor.getPhoneNumber()),
                        contactField("Email", doctor.getEmail())));
                break;
            case 10:
                clinic.doctors().delete(id("Doctor"));
                System.out.println("Doctor deleted.");
                break;
            case 11:
                searchDoctors();
                return;
            case 12:
                if (clinic.patients().isEmpty() || clinic.doctors().isEmpty()) {
                    throw new InvalidDataException("Register a patient and a doctor before booking.");
                }
                clinic.appointments().create(id("Patient"), id("Doctor"),
                        DateUtil.parse(ask("Start (yyyy-MM-dd HH:mm, on the hour or half hour)")));
                break;
            case 13:
                display(clinic.appointments().list(), "No appointments booked.");
                return;
            case 14:
                clinic.appointments().confirm(id("Appointment"));
                break;
            case 15:
                clinic.appointments().cancel(id("Appointment"));
                break;
            case 16:
                printBill();
                return;
            case 17:
                System.out.println("CSV location: " + DATA_FILE.toAbsolutePath().normalize());
                System.out.println("Save includes profiles, contacts, notes, appointments, booked fees and ID counters.");
                System.out.println("Bill summaries are displayed only.");
                return;
            case 18:
                save();
                return;
            case 19:
                System.out.println(clinic.appointments().get(id("Appointment")));
                return;
            default:
                throw new InvalidDataException("Choose a number from 0 to 19.");
        }
        changed = true;
    }

    private void printBill() {
        long visitId = id("Appointment");
        Appointment visit = clinic.appointments().get(visitId);
        if (visit.getStatus() == AppointmentStatus.PENDING) {
            if (!"y".equalsIgnoreCase(ask("Appointment is pending. Confirm before billing? [y/N]"))) {
                System.out.println("Appointment remains pending. No bill generated.");
                return;
            }
            clinic.appointments().confirm(visitId);
            changed = true;
            visit = clinic.appointments().get(visitId);
        }
        visit.requireBillable();
        Payable bill = BillFactory.create(visit, choose(BillFactory.Visit.values()),
                choose(BillingStrategy.values()));
        System.out.println(bill.receipt());
    }

    private void searchPatients() {
        switch (number("1 ID, 2 Name, 3 Age")) {
            case 1:
                Patient patient = clinic.patients().searchPatient(id("Patient"));
                System.out.println(patient);
                for (String note : patient.getHistory()) {
                    System.out.println("  " + note);
                }
                break;
            case 2:
                display(clinic.patients().searchPatient(ask("Part of name")));
                break;
            case 3:
                display(clinic.patients().searchPatient(number("Age")));
                break;
            default:
                throw new InvalidDataException("Unknown search option.");
        }
    }

    private void searchDoctors() {
        switch (number("1 ID, 2 Name, 3 Specialization")) {
            case 1:
                System.out.println(clinic.doctors().get(id("Doctor")));
                break;
            case 2:
                display(clinic.doctors().search(ask("Part of name")));
                break;
            case 3:
                display(clinic.doctors().bySpecialization(choose(Specialization.values())));
                break;
            default:
                throw new InvalidDataException("Unknown search option.");
        }
    }

    private void save() throws IOException {
        ClinicFile.save(clinic, DATA_FILE);
        changed = false;
        System.out.println("Saved " + DATA_FILE);
    }

    private void demo() {
        System.out.println("MediTrack | Fictional consultation");
        Patient patient = clinic.patients().create("Mira Sen", 29, "2025550101", "mira@example.com");
        Doctor doctor = clinic.doctors().create("Dr Ravi Rao", 41, Specialization.CARDIOLOGY,
                new BigDecimal("800.00"), "2025550102", "rao@example.com");
        System.out.println(patient);
        System.out.println(doctor);
        Appointment visit = clinic.appointments().create(patient.getId(), doctor.getId(),
                LocalDate.now().plusDays(1).atTime(10, 30));
        clinic.appointments().confirm(visit.getId());
        Payable bill = BillFactory.create(clinic.appointments().get(visit.getId()),
                BillFactory.Visit.CONSULTATION, BillingStrategy.MEMBER);
        System.out.println(bill.receipt());
        System.out.println("Demo complete. No files changed.");
    }

    private String contactField(String label, String current) {
        if (current.isEmpty()) {
            return ask(label);
        }
        String value = ask(label + " [Enter keeps " + current + "]");
        return value.isEmpty() ? current : value;
    }

    private String ask(String label) {
        System.out.print(label + ": ");
        System.out.flush();
        return input.nextLine().trim();
    }

    private int number(String label) {
        try {
            return Integer.parseInt(ask(label));
        } catch (NumberFormatException e) {
            throw new InvalidDataException("Enter a whole number.", e);
        }
    }

    private long id(String label) {
        return Validator.id(number(label + " ID"));
    }

    private <T extends Enum<T>> T choose(T[] choices) {
        for (int i = 0; i < choices.length; i++) {
            System.out.println((i + 1) + " " + choices[i]);
        }
        int index = number("Select");
        if (index < 1 || index > choices.length) {
            throw new InvalidDataException("Select one of the listed numbers.");
        }
        return choices[index - 1];
    }

    private static void display(List<?> items) {
        display(items, "No matching records.");
    }

    private static void display(List<?> items, String emptyMessage) {
        Iterator<?> cursor = items.iterator();
        if (!cursor.hasNext()) {
            System.out.println(emptyMessage);
        }
        while (cursor.hasNext()) {
            System.out.println(cursor.next());
        }
    }
}

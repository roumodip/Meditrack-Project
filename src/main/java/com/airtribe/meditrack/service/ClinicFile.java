package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.CSVUtil;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator.Type;
import com.airtribe.meditrack.util.Validator;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** A versioned clinic snapshot keeps every cross-reference in the same UTF-8 file. */
public final class ClinicFile {
    private static final String HEADER = "MEDITRACK,2";
    private static final String LEGACY_HEADER = "MEDITRACK,1";

    private ClinicFile() { }

    private static List<String> rows(Clinic clinic) {
        List<String> rows = new ArrayList<>();
        synchronized (clinic) {
            rows.add(CSVUtil.row("COUNTERS", clinic.ids.last(Type.PATIENT),
                    clinic.ids.last(Type.DOCTOR), clinic.ids.last(Type.APPOINTMENT)));
            for (Patient p : clinic.patients().list()) {
                rows.add(CSVUtil.row("PATIENT", p.getId(), p.getName(), p.getAge(),
                        p.getPhoneNumber(), p.getEmail()));
                for (String note : p.getHistory()) {
                    rows.add(CSVUtil.row("NOTE", p.getId(), note));
                }
            }
            for (Doctor d : clinic.doctors().list()) {
                rows.add(CSVUtil.row("DOCTOR", d.getId(), d.getName(), d.getAge(),
                        d.getSpecialization(), d.getFee(), d.getPhoneNumber(), d.getEmail()));
            }
            for (Appointment a : clinic.appointments().list()) {
                rows.add(CSVUtil.row("APPOINTMENT", a.getId(), a.getPatient().getId(),
                        a.getDoctor().getId(), a.getTime().format(DateUtil.FORMAT),
                        a.getStatus(), a.getBookedFee()));
            }
        }
        return rows;
    }

    /** Write a complete temporary file before replacing the previous version. */
    public static void save(Clinic clinic, Path path) throws IOException {
        List<String> snapshot = rows(clinic);
        Path target = path.toAbsolutePath();
        Path directory = Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(directory, "clinic-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(HEADER);
                writer.newLine();
                for (String row : snapshot) {
                    writer.write(row);
                    writer.newLine();
                }
                writer.write(CSVUtil.row("END", snapshot.size()));
                writer.newLine();
            }
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unavailable) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Parses a new clinic without exposing partially restored records.
     * @param path versioned CSV file written by {@link #save(Clinic, Path)}
     * @return fully validated clinic with resolved patient and doctor references
     * @throws IOException when the file cannot be read
     * @throws InvalidDataException when a row, reference or footer is invalid
     */
    public static Clinic load(Path path) throws IOException {
        Clinic clinic = new Clinic();
        int number = 1;
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            boolean legacy = LEGACY_HEADER.equals(header);
            if (!legacy && !HEADER.equals(header)) {
                throw new InvalidDataException("Missing or unsupported snapshot header.");
            }
            if (!legacy) {
                number++;
                String counters = reader.readLine();
                if (counters == null) {
                    throw new InvalidDataException("Missing counter record.");
                }
                restoreCounters(clinic, CSVUtil.parse(counters));
            }
            while (true) {
                number++;
                String line = reader.readLine();
                if (line == null) {
                    throw new InvalidDataException("Missing END record.");
                }
                List<String> fields = CSVUtil.parse(line);
                if ("END".equals(fields.get(0))) {
                    columns(fields, 2);
                    if (Integer.parseInt(fields.get(1)) != number - 2 || reader.readLine() != null) {
                        throw new InvalidDataException("Wrong row count or extra rows.");
                    }
                    break;
                }
                restore(clinic, fields, legacy);
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(path + " line " + number + " - " + e.getMessage(), e);
        }
        return clinic;
    }

    private static void columns(List<String> fields, int expected) {
        if (fields.size() != expected) {
            throw new InvalidDataException("Expected " + expected + " columns.");
        }
    }

    private static void restoreCounters(Clinic clinic, List<String> fields) {
        columns(fields, 4);
        if (!"COUNTERS".equals(fields.get(0))) {
            throw new InvalidDataException("Expected patient, doctor and appointment counters.");
        }
        clinic.ids.reserveThrough(Type.PATIENT, Long.parseLong(fields.get(1)));
        clinic.ids.reserveThrough(Type.DOCTOR, Long.parseLong(fields.get(2)));
        clinic.ids.reserveThrough(Type.APPOINTMENT, Long.parseLong(fields.get(3)));
    }

    private static Contact contact(Clinic clinic, List<String> fields, int index, boolean legacy) {
        if (legacy || (fields.get(index).isEmpty() && fields.get(index + 1).isEmpty())) {
            return Contact.MISSING;
        }
        Contact contact = new Contact(fields.get(index), fields.get(index + 1));
        clinic.checkContact(contact, null);
        return contact;
    }

    private static void restore(Clinic clinic, List<String> fields, boolean legacy) {
        if (fields.size() < 2) {
            throw new InvalidDataException("Missing ID.");
        }
        long id = Validator.id(Long.parseLong(fields.get(1)));
        String type = fields.get(0);
        // Each service owns its ID index. Matching numbers in other indexes are valid.
        if (!"NOTE".equals(type)) {
            Type kind = Type.valueOf(type);
            if (legacy) {
                clinic.ids.reserveThrough(kind, id);
            } else if (id > clinic.ids.last(kind)) {
                throw new InvalidDataException(type + " ID exceeds its saved counter.");
            }
        }
        synchronized (clinic) {
            switch (type) {
                case "PATIENT":
                    columns(fields, legacy ? 4 : 6);
                    clinic.patients().insert(new Patient(id, fields.get(2), Integer.parseInt(fields.get(3)),
                            contact(clinic, fields, 4, legacy)));
                    break;
                case "NOTE":
                    columns(fields, 3);
                    clinic.patients().addNote(id, fields.get(2));
                    break;
                case "DOCTOR":
                    columns(fields, legacy ? 6 : 8);
                    clinic.doctors().insert(new Doctor(id, fields.get(2), Integer.parseInt(fields.get(3)),
                            Specialization.valueOf(fields.get(4)), Validator.fee(fields.get(5)),
                            contact(clinic, fields, 6, legacy)));
                    break;
                case "APPOINTMENT":
                    columns(fields, 7);
                    Patient patient = clinic.patients().stored(Long.parseLong(fields.get(2)));
                    Doctor doctor = clinic.doctors().stored(Long.parseLong(fields.get(3)));
                    clinic.appointments().insert(new Appointment(id, patient, doctor, DateUtil.parse(fields.get(4)),
                            AppointmentStatus.valueOf(fields.get(5)), Validator.fee(fields.get(6))));
                    break;
                default:
                    throw new InvalidDataException("Unknown record type.");
            }
        }
    }
}

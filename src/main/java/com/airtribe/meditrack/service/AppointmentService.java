package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.exception.AppointmentNotFoundException;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.interfaces.AppointmentObserver;
import com.airtribe.meditrack.util.DataStore;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.IdGenerator.Type;
import com.airtribe.meditrack.util.Validator;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Serializes booking decisions and publishes changes after releasing the clinic lock. */
public final class AppointmentService {
    private static final Comparator<Appointment> DISPLAY_ORDER = new Comparator<Appointment>() {
        @Override
        public int compare(Appointment left, Appointment right) {
            int order = left.getTime().compareTo(right.getTime());
            return order != 0 ? order : Long.compare(left.getId(), right.getId());
        }
    };

    private final Clinic clinic;
    private final Clock clock;
    private final DataStore<Appointment> records = new DataStore<>();
    private final List<AppointmentObserver> observers = new CopyOnWriteArrayList<>();

    AppointmentService(Clinic clinic, Clock clock) {
        this.clinic = clinic;
        this.clock = clock;
    }

    public void subscribe(AppointmentObserver observer) {
        observers.add(Validator.required(observer, "Observer"));
    }

    private void publish(String event) {
        for (AppointmentObserver observer : observers) {
            try {
                observer.onNotification(event);
            } catch (RuntimeException e) {
                System.err.println("Notification failed. The appointment change was saved in memory.");
            }
        }
    }

    /**
     * Checks availability and reserves a half-hour slot as a single transaction in memory.
     * @param patientId registered patient
     * @param doctorId registered doctor
     * @param time future local start time
     * @return a detached copy of the pending visit
     * @throws InvalidDataException for missing participants, invalid times or booking conflicts
     */
    public Appointment create(long patientId, long doctorId, LocalDateTime time) {
        Appointment result;
        synchronized (clinic) {
            if (!DateUtil.slot(time).isAfter(LocalDateTime.now(clock))) {
                throw new InvalidDataException("Select a future time.");
            }
            Patient patient = clinic.patients().stored(patientId);
            Doctor doctor = clinic.doctors().stored(doctorId);
            checkSlot(patient, doctor, time);
            Appointment booking = new Appointment(clinic.ids.next(Type.APPOINTMENT), patient, doctor, time);
            records.add(booking);
            result = booking.clone();
        }
        publish("Booked " + result);
        return result;
    }

    // Loading accepts past visits but must still reject overlapping active bookings.
    void insert(Appointment booking) {
        if (booking.getStatus() != AppointmentStatus.CANCELLED) {
            checkSlot(booking.getPatient(), booking.getDoctor(), booking.getTime());
        }
        records.add(booking);
    }

    private void checkSlot(Patient patient, Doctor doctor, LocalDateTime time) {
        for (Appointment existing : records.all()) {
            if (existing.getStatus() == AppointmentStatus.CANCELLED || !existing.getTime().equals(time)) {
                continue;
            }
            if (existing.getDoctor().equals(doctor) || existing.getPatient().equals(patient)) {
                throw new InvalidDataException("The patient or doctor is already booked at that time.");
            }
        }
    }

    private Appointment stored(long id) {
        Appointment appointment = records.find(id);
        if (appointment == null) {
            throw new AppointmentNotFoundException(id);
        }
        return appointment;
    }

    /**
     * @param id appointment ID
     * @return a deep copy of the current appointment
     * @throws AppointmentNotFoundException when the appointment is absent
     */
    public Appointment get(long id) {
        synchronized (clinic) {
            return stored(id).clone();
        }
    }

    public List<Appointment> list() {
        synchronized (clinic) {
            List<Appointment> result = new ArrayList<>();
            for (Appointment item : records.all()) {
                result.add(item.clone());
            }
            result.sort(DISPLAY_ORDER);
            return result;
        }
    }

    /** Changes a pending appointment to confirmed and notifies the observers. */
    public void confirm(long id) {
        synchronized (clinic) {
            stored(id).confirm();
        }
        publish("Confirmed appointment #" + id);
    }

    /** Releases the slot without removing the appointment from the history. */
    public void cancel(long id) {
        synchronized (clinic) {
            stored(id).cancel();
        }
        publish("Cancelled appointment #" + id);
    }

    boolean hasDoctor(long id) {
        for (Appointment appointment : records.all()) {
            if (appointment.getDoctor().getId() == id) {
                return true;
            }
        }
        return false;
    }

    boolean hasPatient(long id) {
        for (Appointment appointment : records.all()) {
            if (appointment.getPatient().getId() == id) {
                return true;
            }
        }
        return false;
    }

    void remind(Appointment appointment) {
        publish("Reminder #" + appointment.getId() + " at " + appointment.getTime().format(DateUtil.FORMAT));
    }

    LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

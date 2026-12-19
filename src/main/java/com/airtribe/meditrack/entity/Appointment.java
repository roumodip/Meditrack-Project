package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.util.DateUtil;
import com.airtribe.meditrack.util.Validator;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A booking retains its agreed price even if the doctor's fee changes. */
public final class Appointment extends MedicalEntity implements Cloneable {
    private Patient patient;
    private Doctor doctor;
    private final LocalDateTime time;
    private final BigDecimal bookedFee;
    private AppointmentStatus status;

    public Appointment(long id, Patient patient, Doctor doctor, LocalDateTime time) {
        this(id, patient, doctor, time, AppointmentStatus.PENDING,
                Validator.required(doctor, "Doctor").getFee());
    }

    public Appointment(long id, Patient patient, Doctor doctor, LocalDateTime time,
                       AppointmentStatus status, BigDecimal bookedFee) {
        super(id);
        this.patient = Validator.required(patient, "Patient");
        this.doctor = Validator.required(doctor, "Doctor");
        this.time = DateUtil.slot(time);
        this.status = Validator.required(status, "Status");
        this.bookedFee = Validator.money(bookedFee);
    }

    public Patient getPatient() { return patient; }
    public Doctor getDoctor() { return doctor; }
    public LocalDateTime getTime() { return time; }
    public AppointmentStatus getStatus() { return status; }
    public BigDecimal getBookedFee() { return bookedFee; }

    public void confirm() {
        if (status != AppointmentStatus.PENDING) {
            throw new InvalidDataException("Only a pending appointment can be confirmed.");
        }
        status = AppointmentStatus.CONFIRMED;
    }

    public void cancel() {
        if (status == AppointmentStatus.CANCELLED) {
            throw new InvalidDataException("Appointment already cancelled.");
        }
        status = AppointmentStatus.CANCELLED;
    }

    /** Billing requires explicit confirmation, and cancellation is final. */
    public void requireBillable() {
        if (status == AppointmentStatus.CANCELLED) {
            throw new InvalidDataException("Cannot bill a cancelled appointment.");
        }
        if (status != AppointmentStatus.CONFIRMED) {
            throw new InvalidDataException("Only confirmed appointments can be billed.");
        }
    }

    public Appointment shallowCopy() {
        try {
            return (Appointment) super.clone();
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }

    @Override
    public Appointment clone() {
        Appointment copy = shallowCopy();
        copy.patient = patient.clone();
        copy.doctor = new Doctor(doctor);
        return copy;
    }

    @Override
    public String describe() {
        return time.format(DateUtil.FORMAT) + " | " + patient.getName() + " with "
                + doctor.getName() + " | " + status + " | INR " + bookedFee;
    }
}

package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.entity.Person;
import com.airtribe.meditrack.util.IdGenerator;
import com.airtribe.meditrack.util.Validator;
import java.time.Clock;

/** One clinic is also the monitor for changes spanning more than one directory. */
public final class Clinic {
    final IdGenerator ids = new IdGenerator();
    private final PatientService patients = new PatientService(this);
    private final DoctorService doctors = new DoctorService(this);
    private final AppointmentService appointments;

    public Clinic() {
        this(Clock.systemDefaultZone());
    }

    public Clinic(Clock clock) {
        appointments = new AppointmentService(this, Validator.required(clock, "Clock"));
    }

    // Check both directories inside the same critical section as insertion or update.
    void checkContact(Contact contact, Person editing) {
        if (contact != Contact.MISSING) {
            patients.checkAvailable(contact, editing);
            doctors.checkAvailable(contact, editing);
        }
    }

    public PatientService patients() { return patients; }
    public DoctorService doctors() { return doctors; }
    public AppointmentService appointments() { return appointments; }
}

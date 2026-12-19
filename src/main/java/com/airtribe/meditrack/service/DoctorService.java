package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;
import com.airtribe.meditrack.util.IdGenerator.Type;
import com.airtribe.meditrack.util.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Doctor registration, search and profile updates. */
public final class DoctorService extends Directory<Doctor> {
    DoctorService(Clinic clinic) {
        super(clinic, "doctor");
    }

    @Override
    Doctor copy(Doctor person) {
        return new Doctor(person);
    }

    @Override
    boolean isReferenced(long id) {
        return clinic.appointments().hasDoctor(id);
    }

    public Doctor create(String name, int age, Specialization specialization, BigDecimal fee,
            String phoneNumber, String email) {
        Validator.name(name);
        Validator.age(age);
        Validator.required(specialization, "Specialization");
        Validator.money(fee);
        Contact contact = new Contact(phoneNumber, email);
        synchronized (clinic) {
            clinic.checkContact(contact, null);
            long id = clinic.ids.next(Type.DOCTOR);
            return insert(new Doctor(id, name, age, specialization, fee, contact));
        }
    }

    public Doctor update(long id, String name, int age, Specialization specialization, BigDecimal fee,
            String phoneNumber, String email) {
        Contact contact = new Contact(phoneNumber, email);
        Doctor validated = new Doctor(id, name, age, specialization, fee, contact);
        synchronized (clinic) {
            Doctor person = stored(id);
            clinic.checkContact(contact, person);
            person.setName(validated.getName());
            person.setAge(validated.getAge());
            person.setContact(contact);
            person.setSpecialization(validated.getSpecialization());
            person.setFee(validated.getFee());
            return copy(person);
        }
    }

    /** Find all doctors in the selected specialty in the same order as the directory. */
    public List<Doctor> bySpecialization(Specialization specialty) {
        Validator.required(specialty, "Specialization");
        List<Doctor> matches = new ArrayList<>();
        for (Doctor doctor : list()) {
            if (doctor.getSpecialization() == specialty) {
                matches.add(doctor);
            }
        }
        return matches;
    }
}

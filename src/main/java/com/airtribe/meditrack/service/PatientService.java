package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.entity.Patient;
import com.airtribe.meditrack.util.IdGenerator.Type;
import com.airtribe.meditrack.util.Validator;
import java.util.ArrayList;
import java.util.List;

/** Patient registration, updates and overloaded search operations. */
public final class PatientService extends Directory<Patient> {
    PatientService(Clinic clinic) {
        super(clinic, "patient");
    }

    @Override
    Patient copy(Patient person) {
        return person.clone();
    }

    @Override
    boolean isReferenced(long id) {
        return clinic.appointments().hasPatient(id);
    }

    public Patient create(String name, int age,
            String phoneNumber, String email) {
        Validator.name(name);
        Validator.age(age);
        Contact contact = new Contact(phoneNumber, email);
        synchronized (clinic) {
            clinic.checkContact(contact, null);
            long id = clinic.ids.next(Type.PATIENT);
            return insert(new Patient(id, name, age, contact));
        }
    }

    public Patient update(long id, String name, int age,
            String phoneNumber, String email) {
        Contact contact = new Contact(phoneNumber, email);
        Patient validated = new Patient(id, name, age, contact);
        synchronized (clinic) {
            Patient person = stored(id);
            clinic.checkContact(contact, person);
            person.setName(validated.getName());
            person.setAge(validated.getAge());
            person.setContact(contact);
            return copy(person);
        }
    }

    public void addNote(long id, String note) {
        synchronized (clinic) {
            stored(id).addNote(note);
        }
    }

    /**
     * Looks up one patient. Use a long literal such as 12L for an ID.
     * @param id immutable patient ID
     * @return a detached patient including a copy of the notes
     * @throws com.airtribe.meditrack.exception.InvalidDataException if the ID is missing
     */
    public Patient searchPatient(long id) {
        return get(id);
    }

    /** Finds all case-insensitive substring matches, ordered by name and then ID. */
    public List<Patient> searchPatient(String name) {
        return search(name);
    }

    /** Finds matching ages. An int literal such as 12 selects this overload. */
    public List<Patient> searchPatient(int age) {
        Validator.age(age);
        List<Patient> matches = new ArrayList<>();
        for (Patient patient : list()) {
            if (patient.getAge() == age) {
                matches.add(patient);
            }
        }
        return matches;
    }
}

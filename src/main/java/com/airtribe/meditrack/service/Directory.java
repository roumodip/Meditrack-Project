package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Contact;
import com.airtribe.meditrack.entity.Person;
import com.airtribe.meditrack.exception.InvalidDataException;
import com.airtribe.meditrack.interfaces.Searchable;
import com.airtribe.meditrack.util.DataStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Template methods enforce the same read and deletion rules for both directories. */
public abstract class Directory<T extends Person> implements Searchable<T> {
    private static final Comparator<Person> DISPLAY_ORDER = new Comparator<Person>() {
        @Override
        public int compare(Person left, Person right) {
            int order = left.getName().compareToIgnoreCase(right.getName());
            return order != 0 ? order : Long.compare(left.getId(), right.getId());
        }
    };

    final Clinic clinic;
    private final DataStore<T> people = new DataStore<>();

    private final String role;

    Directory(Clinic clinic, String role) {
        this.role = role;
        this.clinic = clinic;
    }

    abstract T copy(T person);
    abstract boolean isReferenced(long id);

    // Identity excludes only the stored record being edited. IDs can repeat across roles.
    final void checkAvailable(Contact contact, Person editing) {
        for (T person : people.all()) {
            if (person == editing) {
                continue;
            }
            if (person.getPhoneNumber().equals(contact.getPhoneNumber())) {
                throw new InvalidDataException("Phone number already registered.");
            }
            if (person.getEmail().equals(contact.getEmail())) {
                throw new InvalidDataException("Email already registered.");
            }
        }
    }

    final T insert(T person) {
        synchronized (clinic) {
            people.add(person);
            return copy(person);
        }
    }

    // Only services holding the clinic monitor may access the canonical person.
    final T stored(long id) {
        T person = people.find(id);
        if (person == null) {
            throw new InvalidDataException("No matching " + role + " with ID " + id + ".");
        }
        return person;
    }

    public final boolean isEmpty() {
        synchronized (clinic) {
            return people.isEmpty();
        }
    }

    public final T get(long id) {
        synchronized (clinic) {
            return copy(stored(id));
        }
    }

    @Override
    public final List<T> list() {
        synchronized (clinic) {
            List<T> result = new ArrayList<>();
            for (T item : people.all()) {
                result.add(copy(item));
            }
            result.sort(DISPLAY_ORDER);
            return result;
        }
    }

    /** A person still needed for booking history cannot be deleted. */
    public final void delete(long id) {
        synchronized (clinic) {
            stored(id);
            if (isReferenced(id)) {
                throw new InvalidDataException("Cannot delete a person referenced by appointment history.");
            }
            people.remove(id);
        }
    }
}

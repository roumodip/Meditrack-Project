package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A patient owns a mutable list of immutable history entries. */
public final class Patient extends Person implements Cloneable {
    private List<String> history = new ArrayList<>();

    public Patient(long id, String name, int age, Contact contact) {
        super(id, name, age, contact);
    }

    public void addNote(String note) {
        history.add(Validator.text(note, "History note"));
    }

    public List<String> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /** Teaching example only. Both patients will see changes to the same list. */
    public Patient shallowCopy() {
        try {
            return (Patient) super.clone();
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }

    /** Copies the list so edits to the clone cannot change the source. */
    @Override
    public Patient clone() {
        Patient copy = shallowCopy();
        copy.history = new ArrayList<>(history);
        return copy;
    }
}

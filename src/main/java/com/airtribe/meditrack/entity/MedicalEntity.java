package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;
import java.util.Objects;

/** Identity is independent of changes to a patient's name or a doctor's fee. */
public abstract class MedicalEntity {
    private final long id;

    protected MedicalEntity(long id) {
        this.id = Validator.id(id);
    }

    public final long getId() {
        return id;
    }

    public abstract String describe();

    @Override
    public final boolean equals(Object other) {
        if (other == null || other.getClass() != getClass()) {
            return false;
        }
        return id == ((MedicalEntity) other).id;
    }

    @Override
    public final int hashCode() {
        return Objects.hash(getClass(), id);
    }

    @Override
    public final String toString() {
        return getClass().getSimpleName() + " #" + id + " " + describe();
    }
}

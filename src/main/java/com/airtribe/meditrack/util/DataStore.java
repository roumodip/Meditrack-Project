package com.airtribe.meditrack.util;

import com.airtribe.meditrack.entity.MedicalEntity;
import com.airtribe.meditrack.exception.InvalidDataException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A type-safe ID index. Its owning service synchronizes compound operations. */
public final class DataStore<T extends MedicalEntity> {
    private final Map<Long, T> records = new HashMap<>();

    public void add(T item) {
        if (records.putIfAbsent(item.getId(), item) != null) {
            throw new InvalidDataException("Duplicate ID " + item.getId());
        }
    }

    public boolean isEmpty() {
        return records.isEmpty();
    }

    public T find(long id) {
        return records.get(id);
    }

    public void remove(long id) {
        records.remove(id);
    }

    /** Returns an unordered snapshot of the index. The caller controls display order. */
    public List<T> all() {
        return new ArrayList<>(records.values());
    }
}

package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;
import java.util.EnumMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Each clinic owns three independent sequences. The first ID in every sequence is 1. */
public final class IdGenerator {
    public enum Type { PATIENT, DOCTOR, APPOINTMENT }

    private final EnumMap<Type, AtomicInteger> counters = new EnumMap<>(Type.class);

    public IdGenerator() {
        for (Type type : Type.values()) {
            counters.put(type, new AtomicInteger());
        }
    }

    /** Returns zero for an unused sequence, otherwise its most recently issued ID. */
    public int last(Type type) {
        return counters.get(type).get();
    }

    public long next(Type type) {
        AtomicInteger counter = counters.get(type);
        int current;
        do {
            current = counter.get();
            if (current == Integer.MAX_VALUE) {
                throw new InvalidDataException("No more IDs available for " + type);
            }
        } while (!counter.compareAndSet(current, current + 1));
        return current + 1L;
    }

    /** During import, advance only the specified sequence. Never reuse a deleted ID. */
    public void reserveThrough(Type type, long id) {
        if (id == 0) {
            return;
        }
        int target = (int) Validator.id(id);
        AtomicInteger counter = counters.get(type);
        int current;
        do {
            current = counter.get();
            if (current >= target) {
                return;
            }
        } while (!counter.compareAndSet(current, target));
    }
}

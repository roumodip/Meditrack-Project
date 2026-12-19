package com.airtribe.meditrack.interfaces;

import com.airtribe.meditrack.entity.Person;
import com.airtribe.meditrack.util.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shared case-insensitive name search on directory snapshots. */
public interface Searchable<T extends Person> {
    List<T> list();

    default List<T> search(String query) {
        String term = Validator.text(query, "Search term").toLowerCase(Locale.ROOT);
        List<T> matches = new ArrayList<>();
        for (T person : list()) {
            if (person.getName().toLowerCase(Locale.ROOT).contains(term)) {
                matches.add(person);
            }
        }
        return matches;
    }
}

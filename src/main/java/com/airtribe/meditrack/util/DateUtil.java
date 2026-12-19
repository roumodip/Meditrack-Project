package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.exception.InvalidDataException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Appointments use the clinic's local clock and fixed half-hour slots. */
public final class DateUtil {
    public static final DateTimeFormatter FORMAT = DateTimeFormatter
            .ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private DateUtil() { }

    public static LocalDateTime parse(String input) {
        try {
            return slot(LocalDateTime.parse(Validator.required(input, "Date"), FORMAT));
        } catch (DateTimeParseException e) {
            throw new InvalidDataException("Use a valid date and time in yyyy-MM-dd HH:mm format.", e);
        }
    }

    public static LocalDateTime slot(LocalDateTime value) {
        Validator.required(value, "Appointment time");
        if (value.getMinute() % Constants.SLOT_MINUTES != 0 || value.getSecond() != 0 || value.getNano() != 0) {
            throw new InvalidDataException("Choose a slot on the hour or half hour.");
        }
        return value;
    }
}

package com.airtribe.meditrack.util;

import com.airtribe.meditrack.exception.InvalidDataException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

/** Shared checks used at the console, in constructors and when restoring data. */
public final class Validator {
    private static final Pattern EMAIL = Pattern.compile(
            "[a-z0-9_%+'-]+(?:[.][a-z0-9_%+'-]+)*@"
            + "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?[.])+[a-z]{2,63}");

    private Validator() { }

    public static <T> T required(T value, String label) {
        if (value == null) {
            throw new InvalidDataException(label + " is required.");
        }
        return value;
    }

    public static String text(String value, String label) {
        required(value, label);
        if (value.trim().isEmpty() || value.length() > 200 || containsControlCharacter(value)) {
            throw new InvalidDataException(label + " must be 1 to 200 characters on one line.");
        }
        return value.trim();
    }

    /** Accept names in any script, including spaces and punctuation, but require a letter. */
    public static String name(String value) {
        String name = text(value, "Name");
        for (int i = 0; i < name.length(); i += Character.charCount(name.codePointAt(i))) {
            if (Character.isLetter(name.codePointAt(i))) {
                return name;
            }
        }
        throw new InvalidDataException("Name must include at least one letter.");
    }

    private static boolean containsControlCharacter(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Store only digits, preserving leading zeroes and any supplied country code. */
    public static String phoneNumber(String value) {
        String phone = text(value, "Phone number");
        if (phone.startsWith("+")) {
            phone = phone.substring(1);
        }
        String digits = phone.replaceAll("[ ().-]", "");
        if (!digits.matches("[0-9]{7,15}")) {
            throw new InvalidDataException("Enter a phone number with 7 to 15 digits.");
        }
        return digits;
    }

    /** Use one case-insensitive key for storing and comparing email addresses. */
    public static String email(String value) {
        String address = text(value, "Email").toLowerCase(Locale.ROOT);
        if (address.indexOf('@') > 64 || !EMAIL.matcher(address).matches()) {
            throw new InvalidDataException("Enter a valid email address such as name@example.com.");
        }
        return address;
    }

    public static int age(int value) {
        if (value < 0 || value > 130) {
            throw new InvalidDataException("Age must be between 0 and 130.");
        }
        return value;
    }

    public static long id(long value) {
        if (value <= 0 || value > Integer.MAX_VALUE) {
            throw new InvalidDataException("IDs must be positive 32-bit integers.");
        }
        return value;
    }

    public static BigDecimal money(BigDecimal value) {
        required(value, "Amount");
        if (value.signum() < 0 || value.scale() > 2
                || value.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new InvalidDataException("Use an amount from 0 to 99999999.99 with up to two decimals.");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal fee(String value) {
        if (!required(value, "Fee").matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) {
            throw new InvalidDataException("Enter a non-negative fee such as 750.00.");
        }
        return money(new BigDecimal(value));
    }
}

package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;

/** Immutable phone/email pair. Only imported legacy profiles may lack a pair. */
public final class Contact {
    public static final Contact MISSING = new Contact();
    private final String phoneNumber;
    private final String email;

    private Contact() {
        phoneNumber = "";
        email = "";
    }

    public Contact(String phoneNumber, String email) {
        this.phoneNumber = Validator.phoneNumber(phoneNumber);
        this.email = Validator.email(email);
    }

    public String getPhoneNumber() { return phoneNumber; }
    public String getEmail() { return email; }

    @Override
    public String toString() {
        return this == MISSING ? "Contact details needed" : phoneNumber + " | " + email;
    }
}

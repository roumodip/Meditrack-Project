package com.airtribe.meditrack.exception;

/** Indicates that the requested appointment ID is not on file. */
public final class AppointmentNotFoundException extends InvalidDataException {
    private static final long serialVersionUID = 1L;

    public AppointmentNotFoundException(long id) {
        super("No appointment with ID " + id);
    }
}

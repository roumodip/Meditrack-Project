package com.airtribe.meditrack.service;

import com.airtribe.meditrack.interfaces.AppointmentObserver;

/** Eager singleton used as an appointment observer in the console application. */
public final class ConsoleNotifier implements AppointmentObserver {
    public static final ConsoleNotifier INSTANCE = new ConsoleNotifier();

    private ConsoleNotifier() { }

    @Override
    public void onNotification(String message) {
        System.out.println("[Clinic] " + message);
    }
}

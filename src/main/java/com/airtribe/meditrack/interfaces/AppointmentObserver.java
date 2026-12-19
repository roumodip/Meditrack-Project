package com.airtribe.meditrack.interfaces;

/** Receives booking changes and reminders from the appointment service. */
public interface AppointmentObserver {
    void onNotification(String message);
}

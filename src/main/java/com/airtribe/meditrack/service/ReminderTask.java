package com.airtribe.meditrack.service;

import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.AppointmentStatus;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.TimerTask;

/** Once per confirmed visit, notify observers in the 30 minutes before its start. */
public final class ReminderTask extends TimerTask {
    private final AppointmentService service;
    private final Set<Long> announced = new HashSet<>();

    public ReminderTask(AppointmentService service) {
        this.service = service;
    }

    @Override
    public void run() {
        LocalDateTime now = service.now();
        for (Appointment appointment : service.list()) {
            LocalDateTime time = appointment.getTime();
            if (appointment.getStatus() == AppointmentStatus.CONFIRMED
                    && time.isAfter(now) && !time.isAfter(now.plusMinutes(30))
                    && announced.add(appointment.getId())) {
                service.remind(appointment);
            }
        }
    }
}

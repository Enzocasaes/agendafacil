package com.agendafacil.dto;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;

import java.time.LocalDateTime;

public record AppointmentResponse(
        Long id,
        String clientName,
        String clientContact,
        Long serviceId,
        String serviceName,
        int durationMinutes,
        LocalDateTime startDateTime,
        LocalDateTime endDateTime,
        AppointmentStatus status,
        LocalDateTime createdAt,
        LocalDateTime cancelledAt) {

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(
                a.getId(), a.getClientName(), a.getClientContact(),
                a.getService().getId(), a.getService().getName(), a.getService().getDurationMinutes(),
                a.getStartDateTime(), a.getEndDateTime(), a.getStatus(),
                a.getCreatedAt(), a.getCancelledAt());
    }
}

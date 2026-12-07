package com.agendafacil.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Horários de início livres para o serviço na data informada (RF05). */
public record AvailabilityResponse(
        LocalDate date,
        Long serviceId,
        String serviceName,
        int durationMinutes,
        @JsonFormat(pattern = "HH:mm") List<LocalTime> availableSlots) {
}

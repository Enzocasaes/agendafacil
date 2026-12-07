package com.agendafacil.dto;

import com.agendafacil.domain.ServiceOffering;

import java.math.BigDecimal;

public record ServiceOfferingResponse(Long id, String name, String description, BigDecimal price, int durationMinutes) {

    public static ServiceOfferingResponse from(ServiceOffering s) {
        return new ServiceOfferingResponse(s.getId(), s.getName(), s.getDescription(), s.getPrice(), s.getDurationMinutes());
    }
}

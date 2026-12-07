package com.agendafacil.service;

import com.agendafacil.config.AgendaProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** RN08: horário de funcionamento (padrão 08:00 às 18:00). */
@Component
public class BusinessHours {

    private final LocalTime opening;
    private final LocalTime closing;

    @Autowired
    public BusinessHours(AgendaProperties properties) {
        this(properties.openingTime(), properties.closingTime());
    }

    public BusinessHours(LocalTime opening, LocalTime closing) {
        this.opening = opening;
        this.closing = closing;
    }

    /** O intervalo [start, end) precisa estar inteiro dentro do expediente do mesmo dia. */
    public boolean contains(LocalDateTime start, LocalDateTime end) {
        return start.toLocalDate().equals(end.toLocalDate())
                && !start.toLocalTime().isBefore(opening)
                && !end.toLocalTime().isAfter(closing);
    }

    public LocalDateTime openingOn(LocalDate date) { return date.atTime(opening); }
    public LocalDateTime closingOn(LocalDate date) { return date.atTime(closing); }
    public LocalTime opening() { return opening; }
    public LocalTime closing() { return closing; }
}

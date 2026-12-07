package com.agendafacil.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Relógio injetável. Em produção usa o relógio do sistema; nos testes o profile "test"
 * define agendafacil.fixed-clock, o que torna as regras de "data passada" determinísticas.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(AgendaProperties properties) {
        ZoneId zone = ZoneId.of(properties.zone());
        if (properties.fixedClock() != null) {
            return Clock.fixed(properties.fixedClock().atZone(zone).toInstant(), zone);
        }
        return Clock.system(zone);
    }
}

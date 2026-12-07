package com.agendafacil.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Configurações de negócio da agenda.
 *
 * @param openingTime    início do expediente (RN08)
 * @param closingTime    fim do expediente (RN08)
 * @param slotMinutes    granularidade dos horários oferecidos em /availability (RF05)
 * @param readTimeoutMs  tempo máximo das consultas de leitura (RF01/RF05) antes de responder 503
 * @param zone           fuso horário usado para "agora"
 * @param fixedClock     se informado, congela o relógio (usado nos testes)
 */
@ConfigurationProperties(prefix = "agendafacil")
public record AgendaProperties(
        @DefaultValue("08:00") LocalTime openingTime,
        @DefaultValue("18:00") LocalTime closingTime,
        @DefaultValue("30") int slotMinutes,
        @DefaultValue("3000") long readTimeoutMs,
        @DefaultValue("America/Sao_Paulo") String zone,
        LocalDateTime fixedClock) {
}

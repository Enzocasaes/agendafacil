package com.agendafacil.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Linha única usada como "trava" da agenda (lock pessimista).
 * A criação de agendamento faz SELECT ... FOR UPDATE nesta linha antes de verificar conflitos,
 * serializando as criações concorrentes e impedindo dois agendamentos sobrepostos.
 */
@Entity
@Table(name = "schedule_lock")
public class ScheduleLock {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id;

    protected ScheduleLock() {
    }

    public ScheduleLock(Long id) {
        this.id = id;
    }

    public Long getId() { return id; }
}

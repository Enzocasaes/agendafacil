package com.agendafacil.exception;

/** RN04: sobreposição com outro agendamento ativo → 409. */
public class ScheduleConflictException extends RuntimeException {
    public ScheduleConflictException() {
        super("Horário indisponível");
    }
}

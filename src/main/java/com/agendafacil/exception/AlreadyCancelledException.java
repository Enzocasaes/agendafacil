package com.agendafacil.exception;

/** RN05: agendamento já cancelado → 409. */
public class AlreadyCancelledException extends RuntimeException {
    public AlreadyCancelledException(Long id) {
        super("O agendamento " + id + " já está cancelado");
    }
}

package com.agendafacil.exception;

/** RN03: agendamento em data/hora passada → 422. */
public class PastDateException extends BusinessRuleException {
    public PastDateException() {
        super("Não é permitido agendar em data/hora passada");
    }
}

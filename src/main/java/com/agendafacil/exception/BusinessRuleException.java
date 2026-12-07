package com.agendafacil.exception;

/** Violação de regra de negócio sobre a data/hora → 422. */
public abstract class BusinessRuleException extends RuntimeException {
    protected BusinessRuleException(String message) {
        super(message);
    }
}

package com.agendafacil.exception;

/** A operação excedeu o tempo limite configurado → 503. */
public class ServiceTimeoutException extends RuntimeException {
    public ServiceTimeoutException(long timeoutMs, Throwable cause) {
        super("A operação excedeu o tempo limite de " + timeoutMs + " ms", cause);
    }
}

package com.agendafacil.exception;

/** Recurso inexistente → 404 (RN02, RN05). */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}

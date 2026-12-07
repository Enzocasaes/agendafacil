package com.agendafacil.dto;

import java.time.OffsetDateTime;

/** Formato padrão de erro da API. */
public record ErrorResponse(OffsetDateTime timestamp, int status, String error, String message, String path) {
}

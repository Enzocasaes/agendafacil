package com.agendafacil.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "Dados para realizar um agendamento")
public record AppointmentRequest(
        @Schema(example = "João Silva")
        @NotBlank(message = "O nome do cliente é obrigatório")
        @Size(max = 120, message = "O nome do cliente deve ter no máximo 120 caracteres")
        String clientName,

        @Schema(example = "(11) 99999-0000")
        @NotBlank(message = "O contato do cliente é obrigatório")
        @Size(max = 120, message = "O contato do cliente deve ter no máximo 120 caracteres")
        String clientContact,

        @Schema(example = "1")
        @NotNull(message = "O serviço é obrigatório")
        Long serviceId,

        @Schema(example = "2030-01-10T10:00:00")
        @NotNull(message = "A data/hora de início é obrigatória")
        LocalDateTime startDateTime) {
}

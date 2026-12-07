package com.agendafacil.controller;

import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.dto.AppointmentRequest;
import com.agendafacil.dto.AppointmentResponse;
import com.agendafacil.dto.AvailabilityResponse;
import com.agendafacil.dto.ErrorResponse;
import com.agendafacil.service.AppointmentService;
import com.agendafacil.service.AvailabilityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/appointments")
@Tag(name = "Agendamentos", description = "RF02 a RF05")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final AvailabilityService availabilityService;

    public AppointmentController(AppointmentService appointmentService, AvailabilityService availabilityService) {
        this.appointmentService = appointmentService;
        this.availabilityService = availabilityService;
    }

    @PostMapping
    @Operation(summary = "Realiza um agendamento (RF02)")
    @ApiResponse(responseCode = "201", description = "Agendamento criado com status ATIVO")
    @ApiResponse(responseCode = "400", description = "Campos obrigatórios ausentes (RN01)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Serviço inexistente (RN02)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Horário indisponível (RN04)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "422", description = "Data passada (RN03) ou fora do expediente (RN08)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Falha de infraestrutura",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<AppointmentResponse> create(@Valid @RequestBody AppointmentRequest request) {
        AppointmentResponse created = appointmentService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Lista agendamentos, com filtros opcionais por data e status (RF03)")
    public List<AppointmentResponse> list(
            @Parameter(description = "Data no formato yyyy-MM-dd", example = "2030-01-10")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "ATIVO ou CANCELADO")
            @RequestParam(required = false) AppointmentStatus status) {
        return appointmentService.list(date, status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um agendamento pelo id (RF03)")
    public AppointmentResponse findById(@PathVariable Long id) {
        return appointmentService.findById(id);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancela um agendamento (RF04)")
    @ApiResponse(responseCode = "200", description = "Agendamento cancelado")
    @ApiResponse(responseCode = "404", description = "Agendamento inexistente (RN05)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Agendamento já cancelado (RN05)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public AppointmentResponse cancel(@PathVariable Long id) {
        return appointmentService.cancel(id);
    }

    @GetMapping("/availability")
    @Operation(summary = "Horários livres do dia para um serviço, de 30 em 30 minutos (RF05)")
    public AvailabilityResponse availability(
            @Parameter(description = "Data no formato yyyy-MM-dd", example = "2030-01-10")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(example = "1") @RequestParam Long serviceId) {
        return availabilityService.getAvailability(date, serviceId);
    }
}

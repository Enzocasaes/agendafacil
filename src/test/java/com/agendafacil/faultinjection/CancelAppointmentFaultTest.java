package com.agendafacil.faultinjection;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

/**
 * Cenário 2 - RF04 (cancelar agendamento): falha ao gravar a mudança de status.
 */
@DisplayName("Fault Injection 2 - RF04: falha ao salvar o cancelamento")
class CancelAppointmentFaultTest extends FaultInjectionTestBase {

    private static final long CORTE = 1L;
    private long appointmentId;

    @BeforeEach
    void createAppointment() {
        // Pré-condição criada SEM falha: um agendamento ATIVO às 14:00
        Response created = postAppointment(CORTE, "14:00");
        assertThat(created.statusCode()).isEqualTo(201);
        appointmentId = created.jsonPath().getLong("id");
        assertThat(availableSlots(CORTE)).doesNotContain("14:00");
    }

    @Test
    @DisplayName("save do cancelamento lança exceção → 503, agendamento continua ATIVO e horário ocupado")
    void saveFails() {
        // INJEÇÃO
        doThrow(new DataAccessResourceFailureException("Falha de escrita no banco (falha injetada)"))
                .when(appointmentRepository).save(any(Appointment.class));

        Response response = cancel(appointmentId);

        assertFriendlyError(response, 503, DATABASE_UNAVAILABLE);
        assertStillActiveAndSlotBusy();

        // Recuperação: sem a falha, o cancelamento funciona e o horário é liberado
        Mockito.reset(appointmentRepository);
        assertThat(cancel(appointmentId).statusCode()).isEqualTo(200);
        assertThat(availableSlots(CORTE)).contains("14:00");
    }

    @Test
    @DisplayName("UPDATE enviado ao banco e falha antes do commit → 503 e rollback do status (RN07)")
    void failureAfterUpdateIsRolledBack() {
        // INJEÇÃO: o UPDATE status='CANCELADO' é efetivamente executado (flush) e só então a conexão cai.
        doAnswer(invocation -> {
            callRealBehavior(invocation);
            appointmentRepository.flush(); // UPDATE enviado ao banco dentro da transação
            throw new DataAccessResourceFailureException("Conexão perdida antes do commit (falha injetada)");
        }).when(appointmentRepository).save(any(Appointment.class));

        Response response = cancel(appointmentId);

        assertFriendlyError(response, 503, DATABASE_UNAVAILABLE);
        assertStillActiveAndSlotBusy();
    }

    /** Consistência após a falha: conferida no banco (repositório) E pela API. */
    private void assertStillActiveAndSlotBusy() {
        Appointment fromDb = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(fromDb.getStatus()).isEqualTo(AppointmentStatus.ATIVO);
        assertThat(fromDb.getCancelledAt()).isNull();

        Response fromApi = given().get("/appointments/{id}", appointmentId);
        assertThat(fromApi.jsonPath().getString("status")).isEqualTo("ATIVO");
        assertThat(fromApi.jsonPath().getString("cancelledAt")).isNull();

        assertThat(availableSlots(CORTE)).as("horário continua ocupado").doesNotContain("14:00");
        // e continua bloqueando novos agendamentos no mesmo horário
        assertThat(postAppointment(CORTE, "14:00").statusCode()).isEqualTo(409);
    }
}

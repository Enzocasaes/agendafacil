package com.agendafacil.faultinjection;

import com.agendafacil.domain.Appointment;
import io.restassured.response.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Cenário 1 - RF02 (realizar agendamento): falha na persistência.
 */
@DisplayName("Fault Injection 1 - RF02: falha ao persistir o agendamento")
class CreateAppointmentPersistenceFaultTest extends FaultInjectionTestBase {

    private static final long CORTE = 1L;

    @Test
    @DisplayName("save lança DataAccessResourceFailureException → 503, nada gravado, horário continua livre")
    void saveFails() {
        // INJEÇÃO: o banco "cai" exatamente no momento de gravar o agendamento
        doThrow(new DataAccessResourceFailureException("Conexão com o banco perdida (falha injetada)"))
                .when(appointmentRepository).save(any(Appointment.class));

        Response response = postAppointment(CORTE, "10:00");

        // Resposta HTTP: 503 com mensagem amigável, sem stack trace
        assertFriendlyError(response, 503, DATABASE_UNAVAILABLE);
        verify(appointmentRepository, times(1)).save(any(Appointment.class)); // a falha foi de fato exercitada

        // Consistência do banco: nenhum agendamento gravado
        assertThat(appointmentRepository.count()).isZero();
        // ... e o horário continua disponível
        assertThat(availableSlots(CORTE)).contains("10:00");

        // Recuperação: removida a falha, a mesma requisição funciona
        Mockito.reset(appointmentRepository);
        assertThat(postAppointment(CORTE, "10:00").statusCode()).isEqualTo(201);
        assertThat(appointmentRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("INSERT executado e a conexão cai antes do commit → 503 e rollback completo (RN07)")
    void failureAfterInsertIsRolledBack() {
        // INJEÇÃO: o INSERT chega a ser executado no banco (IDENTITY), e só depois a falha acontece.
        // Prova que a transação é desfeita por inteiro: não fica "meio agendamento" gravado.
        doAnswer(invocation -> {
            Appointment saved = (Appointment) callRealBehavior(invocation);
            assertThat(saved.getId()).as("o INSERT foi executado").isNotNull();
            throw new DataAccessResourceFailureException("Conexão perdida antes do commit (falha injetada)");
        }).when(appointmentRepository).save(any(Appointment.class));

        Response response = postAppointment(CORTE, "11:00");

        assertFriendlyError(response, 503, DATABASE_UNAVAILABLE);
        assertThat(appointmentRepository.count()).as("rollback do INSERT").isZero();
        assertThat(availableSlots(CORTE)).contains("11:00");
    }

    @Test
    @DisplayName("lock da agenda indisponível (banco travado) → 503 e nada gravado")
    void lockAcquisitionFails() {
        // INJEÇÃO: o SELECT ... FOR UPDATE estoura o tempo de espera pelo lock
        doThrow(new CannotAcquireLockException("Timeout aguardando lock (falha injetada)"))
                .when(lockRepository).acquire(anyLong());

        Response response = postAppointment(CORTE, "15:00");

        assertFriendlyError(response, 503, DATABASE_UNAVAILABLE);
        verify(appointmentRepository, times(0)).save(any(Appointment.class)); // nem chegou a tentar gravar
        assertThat(appointmentRepository.count()).isZero();
        assertThat(availableSlots(CORTE)).contains("15:00");
    }
}

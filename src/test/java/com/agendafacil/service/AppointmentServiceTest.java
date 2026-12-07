package com.agendafacil.service;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.ScheduleLock;
import com.agendafacil.domain.ServiceOffering;
import com.agendafacil.dto.AppointmentRequest;
import com.agendafacil.dto.AppointmentResponse;
import com.agendafacil.exception.AlreadyCancelledException;
import com.agendafacil.exception.OutsideBusinessHoursException;
import com.agendafacil.exception.PastDateException;
import com.agendafacil.exception.ResourceNotFoundException;
import com.agendafacil.exception.ScheduleConflictException;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ScheduleLockRepository;
import com.agendafacil.repository.ServiceOfferingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AppointmentService - regras de negócio (unitário)")
class AppointmentServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    /** "Agora" = 05/01/2026 07:00 */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 5, 7, 0);
    private static final LocalDateTime TOMORROW_10H = LocalDateTime.of(2026, 1, 6, 10, 0);

    @Mock AppointmentRepository appointmentRepository;
    @Mock ServiceOfferingRepository serviceRepository;
    @Mock ScheduleLockRepository lockRepository;

    private AppointmentService service;
    private ServiceOffering corte;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        BusinessHours hours = new BusinessHours(LocalTime.of(8, 0), LocalTime.of(18, 0));
        service = new AppointmentService(appointmentRepository, serviceRepository, lockRepository, hours, clock);
        corte = new ServiceOffering("Corte", "Corte de cabelo", new BigDecimal("40.00"), 30);
        corte.setId(1L);
    }

    private AppointmentRequest request(LocalDateTime start) {
        return new AppointmentRequest("João", "11999990000", 1L, start);
    }

    @Nested
    @DisplayName("create (RF02)")
    class Create {

        @Test
        @DisplayName("cria agendamento ATIVO com fim calculado pela duração do serviço")
        void createsActiveAppointment() {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
            when(lockRepository.acquire(ScheduleLock.SINGLETON_ID)).thenReturn(Optional.of(new ScheduleLock(1L)));
            when(appointmentRepository.existsActiveOverlapping(TOMORROW_10H, TOMORROW_10H.plusMinutes(30))).thenReturn(false);
            when(appointmentRepository.save(any())).thenAnswer(inv -> {
                Appointment a = inv.getArgument(0);
                a.setId(42L);
                return a;
            });

            AppointmentResponse response = service.create(request(TOMORROW_10H));

            assertThat(response.id()).isEqualTo(42L);
            assertThat(response.status()).isEqualTo(AppointmentStatus.ATIVO);
            assertThat(response.startDateTime()).isEqualTo(TOMORROW_10H);
            assertThat(response.endDateTime()).isEqualTo(LocalDateTime.of(2026, 1, 6, 10, 30));
            assertThat(response.serviceName()).isEqualTo("Corte");
            assertThat(response.createdAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("RN02: serviço inexistente lança ResourceNotFoundException e nada é salvo")
        void unknownService() {
            when(serviceRepository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(request(TOMORROW_10H)))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Serviço não encontrado");
            verify(appointmentRepository, never()).save(any());
        }

        @ParameterizedTest(name = "início {0} → data passada")
        @CsvSource({"2026-01-04T10:00", "2026-01-05T06:30", "2026-01-05T07:00"})
        @DisplayName("RN03: data/hora passada (ou igual a agora) é rejeitada")
        void pastDate(LocalDateTime start) {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));

            assertThatThrownBy(() -> service.create(request(start))).isInstanceOf(PastDateException.class);
            verify(appointmentRepository, never()).save(any());
        }

        @ParameterizedTest(name = "início {0} → fora do expediente")
        @CsvSource({"2026-01-06T07:30", "2026-01-06T17:45", "2026-01-06T18:00", "2026-01-06T22:00"})
        @DisplayName("RN08: precisa começar e terminar entre 08:00 e 18:00")
        void outsideBusinessHours(LocalDateTime start) {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));

            assertThatThrownBy(() -> service.create(request(start))).isInstanceOf(OutsideBusinessHoursException.class);
            verify(appointmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("RN08: último horário possível termina exatamente às 18:00")
        void lastSlotEndingAtClosingIsAccepted() {
            LocalDateTime start = LocalDateTime.of(2026, 1, 6, 17, 30);
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
            when(lockRepository.acquire(1L)).thenReturn(Optional.of(new ScheduleLock(1L)));
            when(appointmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.create(request(start)).endDateTime()).isEqualTo(LocalDateTime.of(2026, 1, 6, 18, 0));
        }

        @Test
        @DisplayName("RN04: sobreposição com agendamento ativo lança ScheduleConflictException e nada é salvo")
        void conflict() {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
            when(lockRepository.acquire(1L)).thenReturn(Optional.of(new ScheduleLock(1L)));
            when(appointmentRepository.existsActiveOverlapping(any(), any())).thenReturn(true);

            assertThatThrownBy(() -> service.create(request(TOMORROW_10H)))
                    .isInstanceOf(ScheduleConflictException.class)
                    .hasMessage("Horário indisponível");
            verify(appointmentRepository, never()).save(any());
        }

        @Test
        @DisplayName("RN07: o lock é adquirido antes da checagem de conflito")
        void acquiresLockBeforeCheckingConflict() {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
            when(lockRepository.acquire(1L)).thenReturn(Optional.of(new ScheduleLock(1L)));
            when(appointmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.create(request(TOMORROW_10H));

            var inOrder = org.mockito.Mockito.inOrder(lockRepository, appointmentRepository);
            inOrder.verify(lockRepository).acquire(1L);
            inOrder.verify(appointmentRepository).existsActiveOverlapping(any(), any());
            inOrder.verify(appointmentRepository).save(any());
        }

        @Test
        @DisplayName("nome e contato são gravados sem espaços nas pontas e segundos são descartados")
        void normalizesInput() {
            when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
            when(lockRepository.acquire(1L)).thenReturn(Optional.of(new ScheduleLock(1L)));
            when(appointmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.create(new AppointmentRequest("  Ana  ", " ana@email.com ", 1L, TOMORROW_10H.plusSeconds(42)));

            ArgumentCaptor<Appointment> captor = ArgumentCaptor.forClass(Appointment.class);
            verify(appointmentRepository).save(captor.capture());
            assertThat(captor.getValue().getClientName()).isEqualTo("Ana");
            assertThat(captor.getValue().getClientContact()).isEqualTo("ana@email.com");
            assertThat(captor.getValue().getStartDateTime()).isEqualTo(TOMORROW_10H);
        }
    }

    @Nested
    @DisplayName("cancel (RF04)")
    class Cancel {

        @Test
        @DisplayName("cancela agendamento ativo gravando a data/hora do cancelamento")
        void cancelsActive() {
            Appointment a = new Appointment("João", "119", corte, TOMORROW_10H, NOW);
            a.setId(7L);
            when(appointmentRepository.findById(7L)).thenReturn(Optional.of(a));
            when(appointmentRepository.save(a)).thenReturn(a);

            AppointmentResponse response = service.cancel(7L);

            assertThat(response.status()).isEqualTo(AppointmentStatus.CANCELADO);
            assertThat(response.cancelledAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("RN05: agendamento inexistente → ResourceNotFoundException")
        void notFound() {
            when(appointmentRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.cancel(99L)).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("RN05: agendamento já cancelado → AlreadyCancelledException e nada é salvo")
        void alreadyCancelled() {
            Appointment a = new Appointment("João", "119", corte, TOMORROW_10H, NOW);
            a.setId(7L);
            a.cancel(NOW);
            when(appointmentRepository.findById(7L)).thenReturn(Optional.of(a));

            assertThatThrownBy(() -> service.cancel(7L)).isInstanceOf(AlreadyCancelledException.class);
            verify(appointmentRepository, never()).save(any());
        }
    }

    @Test
    @DisplayName("findById: inexistente → ResourceNotFoundException")
    void findByIdNotFound() {
        when(appointmentRepository.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(5L)).isInstanceOf(ResourceNotFoundException.class);
    }
}

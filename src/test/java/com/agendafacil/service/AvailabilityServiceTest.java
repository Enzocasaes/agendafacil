package com.agendafacil.service;

import com.agendafacil.config.AgendaProperties;
import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.ServiceOffering;
import com.agendafacil.dto.AvailabilityResponse;
import com.agendafacil.exception.ResourceNotFoundException;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceOfferingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AvailabilityService - cálculo de horários livres (unitário)")
class AvailabilityServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 5, 7, 0);
    private static final LocalDate TOMORROW = LocalDate.of(2026, 1, 6);

    @Mock AppointmentRepository appointmentRepository;
    @Mock ServiceOfferingRepository serviceRepository;

    private AvailabilityService service;
    private ServiceOffering corte;
    private ServiceOffering combo;

    @BeforeEach
    void setUp() {
        AgendaProperties props = new AgendaProperties(LocalTime.of(8, 0), LocalTime.of(18, 0), 30, 2000,
                "America/Sao_Paulo", null);
        service = new AvailabilityService(appointmentRepository, serviceRepository,
                new BusinessHours(props), new TimeLimiter(props), clockAt(NOW), props);
        corte = service("Corte", 30, 1L);
        combo = service("Corte + Barba", 50, 3L);
    }

    private static Clock clockAt(LocalDateTime now) {
        return Clock.fixed(now.atZone(ZONE).toInstant(), ZONE);
    }

    private static ServiceOffering service(String name, int minutes, long id) {
        ServiceOffering s = new ServiceOffering(name, name, BigDecimal.TEN, minutes);
        s.setId(id);
        return s;
    }

    private void busy(Appointment... appointments) {
        when(appointmentRepository.findByStatusAndStartDateTimeBeforeAndEndDateTimeAfter(
                eq(AppointmentStatus.ATIVO), any(), any())).thenReturn(List.of(appointments));
    }

    private Appointment at(int hour, int minute, ServiceOffering s) {
        return new Appointment("X", "Y", s, TOMORROW.atTime(hour, minute), NOW);
    }

    @Test
    @DisplayName("dia livre: 20 horários de 30 min entre 08:00 e 17:30 para Corte")
    void emptyDay() {
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
        busy();

        AvailabilityResponse r = service.getAvailability(TOMORROW, 1L);

        assertThat(r.availableSlots()).hasSize(20)
                .startsWith(LocalTime.of(8, 0))
                .endsWith(LocalTime.of(17, 30));
    }

    @Test
    @DisplayName("serviço de 50 min: último início possível é 17:00 (termina 17:50)")
    void longServiceRespectsClosingTime() {
        when(serviceRepository.findById(3L)).thenReturn(Optional.of(combo));
        busy();

        assertThat(service.getAvailability(TOMORROW, 3L).availableSlots()).endsWith(LocalTime.of(17, 0));
    }

    @Test
    @DisplayName("desconta agendamento ativo considerando a duração dos dois serviços")
    void removesOverlappingSlots() {
        // Combo 10:00-10:50 ocupado. Para um Corte (30 min): 09:30 (até 10:00) é livre,
        // 10:00 e 10:30 conflitam, 11:00 é livre.
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
        busy(at(10, 0, combo));

        List<LocalTime> slots = service.getAvailability(TOMORROW, 1L).availableSlots();

        assertThat(slots).contains(LocalTime.of(9, 30), LocalTime.of(11, 0))
                .doesNotContain(LocalTime.of(10, 0), LocalTime.of(10, 30))
                .hasSize(18);
    }

    @Test
    @DisplayName("serviço longo não cabe antes de um agendamento ocupado")
    void longServiceCannotFitBeforeBusySlot() {
        // Corte 10:00-10:30 ocupado. Combo (50 min) às 09:30 terminaria 10:20 → conflito; 09:00 termina 09:50 → ok.
        when(serviceRepository.findById(3L)).thenReturn(Optional.of(combo));
        busy(at(10, 0, corte));

        List<LocalTime> slots = service.getAvailability(TOMORROW, 3L).availableSlots();

        assertThat(slots).contains(LocalTime.of(9, 0), LocalTime.of(10, 30))
                .doesNotContain(LocalTime.of(9, 30), LocalTime.of(10, 0));
    }

    @Test
    @DisplayName("no dia de hoje, horários que já passaram não são oferecidos")
    void todayExcludesPastSlots() {
        AgendaProperties props = new AgendaProperties(LocalTime.of(8, 0), LocalTime.of(18, 0), 30, 2000,
                "America/Sao_Paulo", null);
        AvailabilityService at1015 = new AvailabilityService(appointmentRepository, serviceRepository,
                new BusinessHours(props), new TimeLimiter(props), clockAt(TOMORROW.atTime(10, 15)), props);
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
        busy();

        assertThat(at1015.getAvailability(TOMORROW, 1L).availableSlots()).first().isEqualTo(LocalTime.of(10, 30));
    }

    @Test
    @DisplayName("data passada não tem horários livres")
    void pastDayHasNoSlots() {
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(corte));
        busy();

        assertThat(service.getAvailability(LocalDate.of(2026, 1, 1), 1L).availableSlots()).isEmpty();
    }

    @Test
    @DisplayName("serviço inexistente → ResourceNotFoundException (propagada pelo TimeLimiter)")
    void unknownService() {
        when(serviceRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAvailability(TOMORROW, 9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}

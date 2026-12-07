package com.agendafacil.service;

import com.agendafacil.config.AgendaProperties;
import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.ServiceOffering;
import com.agendafacil.dto.AvailabilityResponse;
import com.agendafacil.exception.ResourceNotFoundException;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceOfferingRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * RF05: horários livres do dia para um serviço, de {@code slot-minutes} em {@code slot-minutes},
 * descontando agendamentos ATIVOS e respeitando a duração do serviço e o expediente (RN08).
 */
@Service
public class AvailabilityService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final BusinessHours businessHours;
    private final TimeLimiter timeLimiter;
    private final Clock clock;
    private final int slotMinutes;

    public AvailabilityService(AppointmentRepository appointmentRepository,
                               ServiceOfferingRepository serviceRepository,
                               BusinessHours businessHours,
                               TimeLimiter timeLimiter,
                               Clock clock,
                               AgendaProperties properties) {
        this.appointmentRepository = appointmentRepository;
        this.serviceRepository = serviceRepository;
        this.businessHours = businessHours;
        this.timeLimiter = timeLimiter;
        this.clock = clock;
        this.slotMinutes = properties.slotMinutes();
    }

    public AvailabilityResponse getAvailability(LocalDate date, Long serviceId) {
        return timeLimiter.call(() -> calculate(date, serviceId));
    }

    AvailabilityResponse calculate(LocalDate date, Long serviceId) {
        ServiceOffering service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Serviço não encontrado: " + serviceId));

        LocalDateTime dayStart = businessHours.openingOn(date);
        LocalDateTime dayEnd = businessHours.closingOn(date);
        LocalDateTime now = LocalDateTime.now(clock);

        List<Appointment> busy = appointmentRepository
                .findByStatusAndStartDateTimeBeforeAndEndDateTimeAfter(AppointmentStatus.ATIVO, dayEnd, dayStart);

        List<LocalTime> slots = new ArrayList<>();
        for (LocalDateTime start = dayStart;
             !start.plusMinutes(service.getDurationMinutes()).isAfter(dayEnd);
             start = start.plusMinutes(slotMinutes)) {
            LocalDateTime end = start.plusMinutes(service.getDurationMinutes());
            final LocalDateTime s = start;
            boolean free = start.isAfter(now) && busy.stream().noneMatch(a -> a.overlaps(s, end));
            if (free) {
                slots.add(start.toLocalTime());
            }
        }
        return new AvailabilityResponse(date, service.getId(), service.getName(), service.getDurationMinutes(), slots);
    }
}

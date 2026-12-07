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
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** RF02, RF03 e RF04: criação, consulta e cancelamento de agendamentos. */
@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final ScheduleLockRepository lockRepository;
    private final BusinessHours businessHours;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              ServiceOfferingRepository serviceRepository,
                              ScheduleLockRepository lockRepository,
                              BusinessHours businessHours,
                              Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.serviceRepository = serviceRepository;
        this.lockRepository = lockRepository;
        this.businessHours = businessHours;
        this.clock = clock;
    }

    /**
     * RF02. Todas as validações acontecem antes do save (RN07); qualquer exceção desfaz a transação.
     * O timeout transacional (5 s) é uma proteção extra contra espera indefinida pelo lock.
     */
    @Transactional(timeout = 5)
    public AppointmentResponse create(AppointmentRequest request) {
        // RN02: serviço precisa existir
        ServiceOffering service = serviceRepository.findById(request.serviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Serviço não encontrado: " + request.serviceId()));

        LocalDateTime start = request.startDateTime().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime end = start.plusMinutes(service.getDurationMinutes());

        // RN03: não agendar no passado
        if (!start.isAfter(now())) {
            throw new PastDateException();
        }
        // RN08: começar e terminar dentro do expediente
        if (!businessHours.contains(start, end)) {
            throw new OutsideBusinessHoursException(businessHours.opening(), businessHours.closing());
        }

        // Lock pessimista: serializa criações concorrentes, então a checagem abaixo não sofre race condition
        lockRepository.acquire(ScheduleLock.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Linha de lock da agenda não encontrada"));

        // RN04 / RN06: só agendamentos ATIVOS contam como conflito
        if (appointmentRepository.existsActiveOverlapping(start, end)) {
            throw new ScheduleConflictException();
        }

        Appointment appointment = new Appointment(request.clientName().trim(), request.clientContact().trim(),
                service, start, now());
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    /** RF04 + RN05. */
    @Transactional(timeout = 5)
    public AppointmentResponse cancel(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agendamento não encontrado: " + id));
        if (appointment.isCancelled()) {
            throw new AlreadyCancelledException(id);
        }
        appointment.cancel(now());
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    /** RF03. */
    @Transactional(readOnly = true)
    public AppointmentResponse findById(Long id) {
        return appointmentRepository.findById(id)
                .map(AppointmentResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Agendamento não encontrado: " + id));
    }

    /** RF03 com filtros opcionais de data e status. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> list(LocalDate date, AppointmentStatus status) {
        Specification<Appointment> spec = (root, query, cb) -> cb.conjunction();
        if (date != null) {
            LocalDateTime from = date.atStartOfDay();
            LocalDateTime to = date.plusDays(1).atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.and(
                    cb.greaterThanOrEqualTo(root.get("startDateTime"), from),
                    cb.lessThan(root.get("startDateTime"), to)));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return appointmentRepository.findAll(spec, Sort.by("startDateTime", "id")).stream()
                .map(AppointmentResponse::from)
                .toList();
    }
}

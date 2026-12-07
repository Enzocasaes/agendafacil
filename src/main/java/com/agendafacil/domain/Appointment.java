package com.agendafacil.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

/** Agendamento de um cliente para um serviço, no intervalo [start, end). */
@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "client_contact", nullable = false, length = 120)
    private String clientContact;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private ServiceOffering service;

    @Column(name = "start_date_time", nullable = false)
    private LocalDateTime startDateTime;

    /** Fim calculado (início + duração do serviço). Persistido para simplificar a busca por sobreposição. */
    @Column(name = "end_date_time", nullable = false)
    private LocalDateTime endDateTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /** Lock otimista: dois cancelamentos simultâneos do mesmo agendamento não sobrescrevem um ao outro. */
    @Version
    private Long version;

    protected Appointment() {
    }

    public Appointment(String clientName, String clientContact, ServiceOffering service,
                       LocalDateTime startDateTime, LocalDateTime createdAt) {
        this.clientName = clientName;
        this.clientContact = clientContact;
        this.service = service;
        this.startDateTime = startDateTime;
        this.endDateTime = startDateTime.plusMinutes(service.getDurationMinutes());
        this.status = AppointmentStatus.ATIVO;
        this.createdAt = createdAt;
    }

    public void cancel(LocalDateTime when) {
        this.status = AppointmentStatus.CANCELADO;
        this.cancelledAt = when;
    }

    public boolean isCancelled() {
        return status == AppointmentStatus.CANCELADO;
    }

    /** Intervalos semiabertos [a, b) e [c, d) se sobrepõem se a < d e c < b. */
    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return startDateTime.isBefore(otherEnd) && otherStart.isBefore(endDateTime);
    }

    public Long getId() { return id; }
    public String getClientName() { return clientName; }
    public String getClientContact() { return clientContact; }
    public ServiceOffering getService() { return service; }
    public LocalDateTime getStartDateTime() { return startDateTime; }
    public LocalDateTime getEndDateTime() { return endDateTime; }
    public AppointmentStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }

    /** Usado apenas em testes unitários. */
    public void setId(Long id) { this.id = id; }
}

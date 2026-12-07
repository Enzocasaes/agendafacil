package com.agendafacil.repository;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>,
        JpaSpecificationExecutor<Appointment> {

    /** RN04: existe agendamento ATIVO cujo intervalo [início, fim) cruza [start, end)? */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.status = com.agendafacil.domain.AppointmentStatus.ATIVO
              and a.startDateTime < :end
              and a.endDateTime > :start
            """)
    boolean existsActiveOverlapping(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** RF05: agendamentos com o status informado que cruzam a janela [from, to). */
    List<Appointment> findByStatusAndStartDateTimeBeforeAndEndDateTimeAfter(
            AppointmentStatus status, LocalDateTime to, LocalDateTime from);
}

package com.agendafacil.repository;

import com.agendafacil.domain.ScheduleLock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ScheduleLockRepository extends JpaRepository<ScheduleLock, Long> {

    /** SELECT ... FOR UPDATE: bloqueia a linha até o fim da transação corrente. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from ScheduleLock l where l.id = :id")
    Optional<ScheduleLock> acquire(@Param("id") Long id);
}

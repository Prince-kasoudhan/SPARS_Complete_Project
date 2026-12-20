package com.spars.repository;

import com.spars.entity.WelcomeEmailLog;
import com.spars.entity.WelcomeEmailStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WelcomeEmailLogRepository extends JpaRepository<WelcomeEmailLog, Long> {

    Optional<WelcomeEmailLog> findByStudentId(Long studentId);

    boolean existsByStudentId(Long studentId);

    List<WelcomeEmailLog> findByStatusAndAttemptCountLessThan(WelcomeEmailStatus status, int maxAttempts);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM WelcomeEmailLog l WHERE l.id = :id")
    Optional<WelcomeEmailLog> findByIdForUpdate(@Param("id") Long id);
}

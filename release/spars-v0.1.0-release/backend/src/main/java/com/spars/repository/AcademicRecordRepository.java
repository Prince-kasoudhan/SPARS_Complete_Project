package com.spars.repository;

import com.spars.entity.AcademicRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AcademicRecordRepository extends JpaRepository<AcademicRecord, Long> {
    Optional<AcademicRecord> findByStudentId(Long studentId);
    boolean existsByStudentId(Long studentId);
    void deleteByStudentId(Long studentId);
}

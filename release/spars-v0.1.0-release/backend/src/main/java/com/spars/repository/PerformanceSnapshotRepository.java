package com.spars.repository;

import com.spars.entity.PerformanceSnapshot;
import com.spars.entity.UserRole;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PerformanceSnapshotRepository extends JpaRepository<PerformanceSnapshot, Long> {
    List<PerformanceSnapshot> findByStudentIdOrderByCalculatedAtDesc(Long studentId, Pageable pageable);

    @Query("SELECT s.id, ps.readinessScore FROM PerformanceSnapshot ps " +
           "JOIN ps.student s " +
           "WHERE s.role = :role " +
           "AND EXISTS (SELECT 1 FROM SkillAssessment sa WHERE sa.student.id = s.id) " +
           "AND ps.id IN (SELECT MAX(ps2.id) FROM PerformanceSnapshot ps2 GROUP BY ps2.student.id)")
    List<Object[]> findLatestReadinessScoresForAssessedStudents(@Param("role") UserRole role);
}

package com.spars.repository;

import com.spars.entity.SkillAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkillAssessmentRepository extends JpaRepository<SkillAssessment, Long> {
    List<SkillAssessment> findByStudentIdOrderByAssessedAtDesc(Long studentId);
    List<SkillAssessment> findByStudentIdAndSkillIdOrderByAssessedAtDesc(Long studentId, Long skillId);

    @Query("SELECT sa FROM SkillAssessment sa JOIN FETCH sa.skill WHERE sa.student.id = :studentId ORDER BY sa.assessedAt DESC")
    List<SkillAssessment> findByStudentIdWithSkill(@Param("studentId") Long studentId);
}

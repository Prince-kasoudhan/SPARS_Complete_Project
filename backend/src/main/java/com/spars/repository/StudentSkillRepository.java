package com.spars.repository;

import com.spars.entity.StudentSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentSkillRepository extends JpaRepository<StudentSkill, Long> {
    List<StudentSkill> findByStudentId(Long studentId);
    Optional<StudentSkill> findByStudentIdAndSkillId(Long studentId, Long skillId);

    @Query("SELECT ss FROM StudentSkill ss JOIN FETCH ss.skill s JOIN FETCH s.category WHERE ss.student.id = :studentId")
    List<StudentSkill> findByStudentIdWithSkillDetails(@Param("studentId") Long studentId);

    boolean existsByStudentIdAndSkillId(Long studentId, Long skillId);
    long countByStudentId(Long studentId);
}

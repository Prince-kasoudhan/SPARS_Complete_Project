package com.spars.repository;

import com.spars.entity.SkillProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SkillProfileRepository extends JpaRepository<SkillProfile, Long> {
    Optional<SkillProfile> findByStudentId(Long studentId);
    boolean existsByStudentId(Long studentId);
    void deleteByStudentId(Long studentId);
}

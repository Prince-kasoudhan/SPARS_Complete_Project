package com.spars.repository;

import com.spars.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SkillRepository extends JpaRepository<Skill, Long> {
    Optional<Skill> findBySkillNameIgnoreCase(String skillName);
    List<Skill> findByActiveTrue();
    List<Skill> findByCategoryId(Long categoryId);
}

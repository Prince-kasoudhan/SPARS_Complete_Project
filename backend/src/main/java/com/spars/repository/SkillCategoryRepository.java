package com.spars.repository;

import com.spars.entity.SkillCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SkillCategoryRepository extends JpaRepository<SkillCategory, Long> {
    Optional<SkillCategory> findByCategoryNameIgnoreCase(String categoryName);
}

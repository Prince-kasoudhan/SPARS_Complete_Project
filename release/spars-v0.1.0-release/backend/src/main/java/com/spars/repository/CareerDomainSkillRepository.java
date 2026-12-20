package com.spars.repository;

import com.spars.entity.CareerDomainSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CareerDomainSkillRepository extends JpaRepository<CareerDomainSkill, Long> {
    List<CareerDomainSkill> findByCareerDomainId(Long careerDomainId);

    @Query("SELECT cds FROM CareerDomainSkill cds JOIN FETCH cds.skill s JOIN FETCH s.category WHERE cds.careerDomain.id = :careerDomainId")
    List<CareerDomainSkill> findByCareerDomainIdWithSkill(@Param("careerDomainId") Long careerDomainId);

    @Query("SELECT cds FROM CareerDomainSkill cds JOIN FETCH cds.careerDomain cd JOIN FETCH cds.skill s LEFT JOIN FETCH s.category c WHERE cd.active = true")
    List<CareerDomainSkill> findAllActiveWithSkill();
}

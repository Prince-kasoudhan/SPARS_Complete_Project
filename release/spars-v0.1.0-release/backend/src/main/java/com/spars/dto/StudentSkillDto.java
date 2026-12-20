package com.spars.dto;

import com.spars.entity.AssessmentStatus;
import com.spars.entity.SkillLevel;

public record StudentSkillDto(
        Long id,
        Long skillId,
        String skillName,
        String categoryName,
        SkillLevel selfReportedLevel,
        Double assessmentScore,
        AssessmentStatus assessmentStatus,
        String evidenceBadge
) {}

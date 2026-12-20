package com.spars.dto;

import com.spars.entity.AssessmentType;
import java.time.LocalDateTime;

public record SkillAssessmentDto(
        Long id,
        Long skillId,
        String skillName,
        AssessmentType assessmentType,
        Double score,
        Double maxScore,
        Double percentage,
        LocalDateTime assessedAt,
        String assessmentVersion
) {}

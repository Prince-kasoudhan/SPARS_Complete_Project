package com.spars.dto;

import com.spars.entity.SkillLevel;

public record AssessmentResultDto(
        Long assessmentId,
        Long skillId,
        String skillName,
        Double score,
        Double maxScore,
        Double percentage,
        boolean passed,
        SkillLevel verifiedLevel,
        String feedback
) {}

package com.spars.dto;

import com.spars.entity.SkillLevel;
import jakarta.validation.constraints.NotNull;

public record UpsertStudentSkillRequest(
        Long skillId,
        String skillName,
        @NotNull(message = "Self-reported level is required")
        SkillLevel selfReportedLevel
) {}

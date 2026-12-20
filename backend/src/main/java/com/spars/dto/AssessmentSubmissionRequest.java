package com.spars.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record AssessmentSubmissionRequest(
        @NotNull(message = "Skill ID is required")
        Long skillId,

        @NotNull(message = "Answers map is required")
        Map<Integer, Integer> answers
) {}

package com.spars.dto;

import com.spars.entity.SkillProfile.SkillLevel;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record SkillProfileDto(
        Long id,
        Boolean leetCodeProfile,
        @Size(max = 500)
        String leetCodeUrl,
        @Min(value = 0, message = "LeetCode questions solved cannot be negative")
        Integer leetCodeQuestionsSolved,
        @Size(max = 1000)
        String technicalSkills,
        SkillLevel skillLevel
) {}

package com.spars.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentProjectDto(
        Long id,
        @NotBlank(message = "Project name is required")
        @Size(max = 150, message = "Project name must not exceed 150 characters")
        String projectName,

        @NotBlank(message = "Technologies used is required")
        @Size(max = 500, message = "Technologies used must not exceed 500 characters")
        String technologiesUsed,

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @Size(max = 500, message = "Project URL must not exceed 500 characters")
        String projectUrl
) {}

package com.spars.dto;

import com.spars.entity.Internship.InternshipType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InternshipDto(
        Long id,
        @NotBlank(message = "Internship name is required")
        @Size(max = 120, message = "Internship name must not exceed 120 characters")
        String internshipName,

        @NotNull(message = "Internship type is required (VIRTUAL or PHYSICAL)")
        InternshipType internshipType,

        @Size(max = 500)
        String certificateStorageKey
) {}

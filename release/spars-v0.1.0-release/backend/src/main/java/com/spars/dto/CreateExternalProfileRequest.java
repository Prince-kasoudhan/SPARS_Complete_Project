package com.spars.dto;

import com.spars.entity.ExternalPlatform;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateExternalProfileRequest(
        @NotNull(message = "Platform is required")
        ExternalPlatform platform,

        @NotNull(message = "Profile URL is required")
        @Size(max = 500, message = "URL too long")
        String profileUrl,

        Integer selfReportedQuestionCount
) {}

package com.spars.dto;

import com.spars.entity.VerificationResult;
import java.time.LocalDateTime;

public record VerificationAttemptDto(
        Long id,
        Long externalProfileId,
        String verificationMethod,
        VerificationResult result,
        String reasonCode,
        LocalDateTime attemptedAt
) {}

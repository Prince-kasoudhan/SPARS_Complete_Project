package com.spars.dto;

import com.spars.entity.DataStatus;
import com.spars.entity.ExternalPlatform;
import com.spars.entity.OwnershipStatus;
import com.spars.entity.VerificationMethod;

import java.time.LocalDateTime;

public record ExternalProfileDto(
        Long id,
        ExternalPlatform platform,
        String profileUrl,
        String platformUsername,
        OwnershipStatus ownershipStatus,
        DataStatus dataStatus,
        Integer verifiedQuestionCount,
        Integer selfReportedQuestionCount,
        VerificationMethod verificationMethod,
        LocalDateTime sourceCheckedAt,
        LocalDateTime lastVerifiedAt,
        boolean hasDiscrepancy,
        String discrepancyMessage,
        String ownershipChallengeToken
) {}

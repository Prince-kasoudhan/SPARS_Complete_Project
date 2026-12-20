package com.spars.dto;

import com.spars.entity.RecommendationPriority;
import com.spars.entity.RecommendationStatus;
import com.spars.entity.RecommendationType;

import java.time.LocalDateTime;

public record StudentRecommendationDto(
        Long id,
        Long careerDomainId,
        String domainName,
        RecommendationType recommendationType,
        String title,
        String reason,
        RecommendationPriority priority,
        RecommendationStatus status,
        LocalDateTime createdAt
) {}

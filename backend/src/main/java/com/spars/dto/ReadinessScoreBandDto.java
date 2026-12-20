package com.spars.dto;

public record ReadinessScoreBandDto(
        String bandKey,
        String bandLabel,
        String scoreRange,
        long studentCount,
        double percentageOfAssessed
) {}

package com.spars.dto;

public record DataQualityIssueDto(
        String id,
        String category,
        String title,
        String description,
        long affectedCount,
        String severity,
        boolean isOptionalField,
        String directoryFilterParam
) {}

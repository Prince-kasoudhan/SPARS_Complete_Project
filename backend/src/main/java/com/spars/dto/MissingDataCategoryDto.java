package com.spars.dto;

public record MissingDataCategoryDto(
        String categoryKey,
        String label,
        long missingCount,
        boolean isRequired,
        String filterParam
) {}

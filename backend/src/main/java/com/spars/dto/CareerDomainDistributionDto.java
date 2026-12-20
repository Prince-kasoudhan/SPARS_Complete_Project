package com.spars.dto;

public record CareerDomainDistributionDto(
        Long domainId,
        String domainName,
        long studentCount,
        double percentageOfTotal
) {}

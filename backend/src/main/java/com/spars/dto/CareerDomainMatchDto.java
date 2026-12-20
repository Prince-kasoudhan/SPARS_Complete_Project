package com.spars.dto;

import java.util.List;

public record CareerDomainMatchDto(
        Long domainId,
        String domainName,
        String description,
        double matchPercentage,
        List<String> demonstratedStrengths,
        List<String> missingCoreSkills,
        List<String> assessedWeakAreas,
        String matchReason
) {
    public CareerDomainMatchDto(
            Long domainId,
            String domainName,
            String description,
            double matchPercentage,
            List<String> demonstratedStrengths,
            List<String> missingCoreSkills,
            List<String> assessedWeakAreas
    ) {
        this(domainId, domainName, description, matchPercentage, demonstratedStrengths, missingCoreSkills, assessedWeakAreas, "");
    }
}

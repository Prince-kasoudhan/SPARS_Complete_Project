package com.spars.dto;

import java.util.List;
import java.util.Map;

public record DataQualityReportDto(
        long totalStudents,
        long completeProfiles,
        long incompleteProfiles,
        double completenessRatePercentage,
        long assessedStudents,
        long notAssessedStudents,
        List<DataQualityIssueDto> issues,
        Map<String, Long> summaryCounts
) {}

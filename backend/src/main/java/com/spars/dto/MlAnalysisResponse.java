package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record MlAnalysisResponse(
        String status,
        @JsonProperty("performance_index")
        Double performanceIndex,
        @JsonProperty("risk_level")
        String riskLevel,
        @JsonProperty("predicted_outcome")
        String predictedOutcome,
        List<String> recommendations,
        @JsonProperty("skill_gap_analysis")
        List<String> skillGapAnalysis,
        String source
) {}

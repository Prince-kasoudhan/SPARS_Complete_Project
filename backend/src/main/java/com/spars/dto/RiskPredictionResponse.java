package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RiskPredictionResponse(
        String prediction,
        @JsonProperty("at_risk_probability")
        Double atRiskProbability,
        String recommendation,
        String notice
) {}

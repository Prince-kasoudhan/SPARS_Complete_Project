package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PlacementPredictionResponse(
        String prediction,
        @JsonProperty("at_risk_probability")
        Double atRiskProbability,
        @JsonProperty("placement_probability")
        Double placementProbability,
        String recommendation,
        String notice
) {}

package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RiskModelStatusResponse(
        String status,
        @JsonProperty("model_name")
        String modelName,
        @JsonProperty("training_source")
        String trainingSource,
        String target,
        @JsonProperty("training_samples")
        Integer trainingSamples,
        @JsonProperty("test_samples")
        Integer testSamples,
        Double accuracy,
        Double precision,
        Double recall,
        @JsonProperty("trained_at")
        String trainedAt,
        String notice
) {}

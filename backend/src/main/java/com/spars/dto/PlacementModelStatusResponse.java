package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record PlacementModelStatusResponse(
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
        @JsonProperty("feature_columns")
        List<String> featureColumns,
        @JsonProperty("label_mapping")
        Map<String, String> labelMapping,
        String notice
) {}

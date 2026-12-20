package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PlacementPredictionRequest(
        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("24.0")
        @JsonProperty("study_hours")
        Double studyHours,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        Double attendance,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("24.0")
        @JsonProperty("sleep_hours")
        Double sleepHours,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("24.0")
        @JsonProperty("internet_usage")
        Double internetUsage,

        @NotNull
        @Min(0)
        @Max(100)
        @JsonProperty("assignments_completed")
        Integer assignmentsCompleted,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        @JsonProperty("previous_score")
        Double previousScore

) {}

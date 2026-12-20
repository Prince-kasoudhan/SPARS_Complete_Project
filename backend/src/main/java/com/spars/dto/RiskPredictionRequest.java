package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RiskPredictionRequest(
        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("10.0")
        @JsonProperty("last_semester_sgpa")
        Double lastSemesterSgpa,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("10.0")
        @JsonProperty("last_academic_year_cgpa")
        Double lastAcademicYearCgpa,

        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        @JsonProperty("attendance_percentage")
        Double attendancePercentage,

        @NotNull
        @Min(0)
        @JsonProperty("active_backlogs")
        Integer activeBacklogs
) {}

package com.spars.dto;

import java.util.List;

public record AssessmentQuestionDto(
        int questionIndex,
        String questionText,
        List<String> options
) {}

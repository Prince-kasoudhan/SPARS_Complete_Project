package com.spars.dto;

import jakarta.validation.constraints.Size;

public record StudentUpdateRequest(
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @Size(max = 30, message = "Phone must be at most 30 characters")
        String phone,

        @Size(max = 500, message = "Bio must be at most 500 characters")
        String bio
) {
    public StudentUpdateRequest(String fullName, String phone) {
        this(fullName, phone, null);
    }
}

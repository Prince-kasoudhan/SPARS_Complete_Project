package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentRegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Valid email is required")
        @Size(max = 190, message = "Email must not exceed 190 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
        String password,

        String confirmPassword,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        String phone
) {
    @JsonCreator
    public StudentRegisterRequest(
            @JsonProperty("fullName") String fullName,
            @JsonProperty("email") String email,
            @JsonProperty("password") String password,
            @JsonProperty("confirmPassword") String confirmPassword,
            @JsonProperty("phone") String phone
    ) {
        this.fullName = fullName;
        this.email = email != null ? email.trim().toLowerCase() : null;
        this.password = password;
        this.confirmPassword = confirmPassword != null ? confirmPassword : password;
        this.phone = phone;
    }

    public StudentRegisterRequest(String fullName, String email, String password, String phone) {
        this(fullName, email, password, password, phone);
    }
}

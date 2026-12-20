package com.spars.dto;

import com.spars.entity.ContactType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactVerifyRequest(
        @NotNull(message = "Contact type (EMAIL or PHONE) is required")
        ContactType contactType,

        @NotBlank(message = "New contact value is required")
        @Size(min = 3, max = 190, message = "Contact must be between 3 and 190 characters")
        String newContact,

        @NotBlank(message = "Verification code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Verification code must be exactly 6 digits")
        String otpCode
) {
}

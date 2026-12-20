package com.spars.dto;

import com.spars.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(
        @NotNull(message = "Account status cannot be null")
        AccountStatus status
) {}

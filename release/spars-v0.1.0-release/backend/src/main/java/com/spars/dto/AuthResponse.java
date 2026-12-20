package com.spars.dto;

import com.spars.entity.AccountStatus;
import com.spars.entity.UserRole;

public record AuthResponse(
        String token,
        Long id,
        String fullName,
        String email,
        String phone,
        UserRole role,
        AccountStatus status
) {
    public AuthResponse(String token, Long id, String fullName, String email, String phone) {
        this(token, id, fullName, email, phone, UserRole.STUDENT, AccountStatus.ACTIVE);
    }
}

package com.spars.dto;

import com.spars.entity.ContactType;

public record ContactChangeResponse(
        String status,
        ContactType contactType,
        String currentContactMasked,
        String newContact,
        int expiresInSeconds,
        int resendCooldownSeconds,
        boolean providerConfigured,
        String message,
        String newToken
) {
    public ContactChangeResponse(String status, ContactType contactType, String currentContactMasked, String newContact, int expiresInSeconds, int resendCooldownSeconds, boolean providerConfigured, String message) {
        this(status, contactType, currentContactMasked, newContact, expiresInSeconds, resendCooldownSeconds, providerConfigured, message, null);
    }
}

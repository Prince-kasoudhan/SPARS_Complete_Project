package com.spars.service;

public interface OtpDeliveryService {

    boolean isEmailConfigured();

    boolean isSmsConfigured();

    boolean sendEmailOtp(String toEmail, String otpCode, String purpose);

    boolean sendSmsOtp(String toPhone, String otpCode, String purpose);

    String getLastDeliveredCodeForTesting(String contact);
}

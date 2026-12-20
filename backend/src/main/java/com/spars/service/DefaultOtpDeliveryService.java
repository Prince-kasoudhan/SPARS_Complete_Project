package com.spars.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DefaultOtpDeliveryService implements OtpDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(DefaultOtpDeliveryService.class);

    private final org.springframework.core.env.Environment environment;
    private final JavaMailSender mailSender;

    @Value("${spars.mail.host:}")
    private String mailHost;

    @Value("${spars.mail.from:noreply@spars.edu}")
    private String mailFrom;

    @Value("${spars.sms.api-key:}")
    private String smsApiKey;

    @Value("${spars.sms.account-sid:}")
    private String smsAccountSid;

    @Value("${spars.sms.from-number:}")
    private String smsFromNumber;

    @Value("${spars.mail.enabled:${SPARS_EMAIL_SENDING_ENABLED:true}}")
    private boolean mailEnabled = true;

    private final Map<String, String> lastDeliveredCodesForTesting = new ConcurrentHashMap<>();

    public DefaultOtpDeliveryService(
            org.springframework.core.env.Environment environment,
            @Autowired(required = false) JavaMailSender mailSender
    ) {
        this.environment = environment;
        this.mailSender = mailSender;
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void setMailEnabledForTesting(boolean mailEnabled) {
        this.mailEnabled = mailEnabled;
    }

    private boolean isProduction() {
        return environment != null && environment.acceptsProfiles(org.springframework.core.env.Profiles.of("prod", "production"));
    }

    @Override
    public boolean isEmailConfigured() {
        return mailEnabled && mailHost != null && !mailHost.isBlank() && mailSender != null;
    }

    @Override
    public boolean isSmsConfigured() {
        return smsApiKey != null && !smsApiKey.isBlank()
                && smsAccountSid != null && !smsAccountSid.isBlank()
                && smsFromNumber != null && !smsFromNumber.isBlank();
    }

    @Override
    public boolean sendEmailOtp(String toEmail, String otpCode, String purpose) {
        lastDeliveredCodesForTesting.put(toEmail.toLowerCase().trim(), otpCode);

        if (!mailEnabled) {
            log.warn("[OTP-EMAIL-PAUSED] Outbound email sending is temporarily paused (SPARS_EMAIL_SENDING_ENABLED=false). Email OTP delivery to {} blocked.",
                    maskEmail(toEmail));
            return false;
        }

        if (isEmailConfigured()) {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(mailFrom != null && !mailFrom.isBlank() ? mailFrom : "noreply@spars.edu");
                helper.setTo(toEmail.trim());
                String subject = "SPARS Security Code — " + (purpose != null ? purpose : "Security Verification");
                helper.setSubject(subject);

                String textBody = "Your SPARS verification code is: " + otpCode + "\n\n"
                        + "This code expires in 5 minutes and can only be used once.\n"
                        + "For security reasons, never share this verification code with anyone.\n"
                        + "If you did not request this verification code, please review your account immediately.";
                String htmlBody = buildOtpHtmlBody(otpCode, purpose);

                helper.setText(textBody, htmlBody);
                mailSender.send(mimeMessage);
                log.info("[OTP-EMAIL-DELIVERED] Dispatched email OTP to {}", maskEmail(toEmail));
                return true;
            } catch (Exception ex) {
                log.error("[OTP-EMAIL-FAILED] Failed delivering email OTP to {}. Error: {}", maskEmail(toEmail), sanitizeError(ex.getMessage()));
                return false;
            }
        } else {
            if (isProduction()) {
                log.warn("[OTP-DELIVERY-BLOCKED] External email provider credentials are not configured in application.properties. Email delivery to {} blocked.",
                        maskEmail(toEmail));
            } else {
                log.warn("[OTP-DELIVERY-BLOCKED] External email provider credentials are not configured in application.properties. Email delivery to {} blocked. Safe test OTP: {}",
                        maskEmail(toEmail), otpCode);
            }
            return false;
        }
    }

    @Override
    public boolean sendSmsOtp(String toPhone, String otpCode, String purpose) {
        lastDeliveredCodesForTesting.put(toPhone.trim(), otpCode);

        if (isSmsConfigured()) {
            try {
                String accountSid = smsAccountSid.trim();
                String authToken = smsApiKey.trim();
                String from = smsFromNumber.trim();
                String to = toPhone.trim();
                String body = "SPARS Security Code: " + otpCode + ". Valid for 5 minutes. Do not share.";

                String form = "To=" + URLEncoder.encode(to, StandardCharsets.UTF_8)
                        + "&From=" + URLEncoder.encode(from, StandardCharsets.UTF_8)
                        + "&Body=" + URLEncoder.encode(body, StandardCharsets.UTF_8);

                String auth = Base64.getEncoder().encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json"))
                        .header("Authorization", "Basic " + auth)
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .timeout(Duration.ofSeconds(8))
                        .POST(HttpRequest.BodyPublishers.ofString(form))
                        .build();

                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());

                if (resp.statusCode() == 201 || resp.statusCode() == 200) {
                    log.info("[OTP-SMS-DELIVERED] Dispatched SMS OTP to {}", maskPhone(toPhone));
                    return true;
                } else {
                    log.error("[OTP-SMS-FAILED] Twilio returned status {}: {}", resp.statusCode(), sanitizeError(resp.body()));
                    return false;
                }
            } catch (Exception ex) {
                log.error("[OTP-SMS-FAILED] Failed delivering SMS OTP to {}. Error: {}", maskPhone(toPhone), sanitizeError(ex.getMessage()));
                return false;
            }
        } else {
            if (isProduction()) {
                log.warn("[OTP-DELIVERY-BLOCKED] External SMS provider credentials (e.g. Twilio) are not configured in application.properties. SMS delivery to {} blocked.",
                        maskPhone(toPhone));
            } else {
                log.warn("[OTP-DELIVERY-BLOCKED] External SMS provider credentials (e.g. Twilio) are not configured in application.properties. SMS delivery to {} blocked. Safe test OTP: {}",
                        maskPhone(toPhone), otpCode);
            }
            return false;
        }
    }

    private String buildOtpHtmlBody(String otpCode, String purpose) {
        String safePurpose = HtmlUtils.htmlEscape(purpose != null ? purpose : "Security Verification");
        String safeCode = HtmlUtils.htmlEscape(otpCode != null ? otpCode : "------");
        String template = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>SPARS Verification Code</title>
                  <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; line-height: 1.6; color: #1e293b; background-color: #f8fafc; margin: 0; padding: 0; }
                    .wrapper { width: 100%; max-width: 520px; margin: 24px auto; background-color: #ffffff; border: 1px solid #e2e8f0; border-radius: 8px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.05); }
                    .header { background: linear-gradient(135deg, #1e3a8a 0%, #2563eb 100%); color: #ffffff; padding: 24px; text-align: center; }
                    .header h1 { margin: 0; font-size: 22px; font-weight: 700; letter-spacing: -0.025em; }
                    .header p { margin: 4px 0 0; font-size: 13px; opacity: 0.9; }
                    .content { padding: 28px 24px; }
                    .message { font-size: 14px; color: #334155; margin-bottom: 20px; }
                    .otp-box { background-color: #f0fdf4; border: 2px dashed #22c55e; border-radius: 8px; padding: 18px; text-align: center; margin: 20px 0; }
                    .otp-code { font-size: 32px; font-weight: 800; letter-spacing: 6px; color: #15803d; font-family: monospace; }
                    .expiry-notice { font-size: 13px; color: #64748b; margin-top: 8px; font-weight: 500; }
                    .warning-box { background-color: #fffbeb; border-left: 4px solid #f59e0b; padding: 12px 16px; border-radius: 4px; font-size: 12px; color: #92400e; margin: 20px 0 0; }
                    .footer { background-color: #f1f5f9; padding: 16px 20px; text-align: center; font-size: 11px; color: #64748b; border-top: 1px solid #e2e8f0; }
                  </style>
                </head>
                <body>
                  <div class="wrapper">
                    <div class="header">
                      <h1>SPARS Security</h1>
                      <p>Student Placement & Academic Readiness System</p>
                    </div>
                    <div class="content">
                      <p class="message">You recently initiated an action: <strong>{{safePurpose}}</strong>. Use the verification code below to authorize this change:</p>
                      <div class="otp-box">
                        <div class="otp-code">{{safeCode}}</div>
                        <div class="expiry-notice">&#x23F1;&#xFE0F; This code expires in 5 minutes and can only be used once.</div>
                      </div>
                      <div class="warning-box">
                        <strong>Security Reminder:</strong> Never share this code with anyone, including SPARS administrators. If you did not request this code, your account credentials may be compromised.
                      </div>
                    </div>
                    <div class="footer">
                      &copy; 2026 SPARS Academic Systems. Automated security dispatch &bull; Do not reply to this email.
                    </div>
                  </div>
                </body>
                </html>
                """;
        return template.replace("{{safePurpose}}", safePurpose).replace("{{safeCode}}", safeCode);
    }

    @Override
    public String getLastDeliveredCodeForTesting(String contact) {
        if (contact == null) return null;
        return lastDeliveredCodesForTesting.get(contact.toLowerCase().trim());
    }

    private String sanitizeError(String error) {
        if (error == null) return "Unknown delivery error";
        return error.replaceAll("(?i)(password|secret|key|token|auth)=[^&\\s]+", "$1=***");
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIdx = email.indexOf('@');
        String name = email.substring(0, atIdx);
        String domain = email.substring(atIdx);
        if (name.length() <= 2) return name.charAt(0) + "***" + domain;
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) return "****";
        return "****" + phone.substring(phone.length() - 4);
    }
}

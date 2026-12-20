package com.spars.service;

import com.spars.entity.WelcomeEmailLog;
import com.spars.entity.WelcomeEmailStatus;
import com.spars.repository.WelcomeEmailLogRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class WelcomeEmailService {

    private static final Logger log = LoggerFactory.getLogger(WelcomeEmailService.class);
    public static final String WELCOME_SUBJECT = "Welcome to SPARS — Thank You for Registering!";

    private final WelcomeEmailLogRepository welcomeEmailLogRepository;
    private final JavaMailSender mailSender;
    private final TransactionTemplate transactionTemplate;

    @Value("${spars.website.url:http://localhost:5173}")
    private String websiteUrl;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spars.mail.from:noreply@spars.edu}")
    private String mailFrom;

    @Value("${spars.mail.enabled:${SPARS_EMAIL_SENDING_ENABLED:true}}")
    private boolean mailEnabled = true;

    // In-memory test inspection buffer for automated tests
    private final List<SentEmailRecord> sentEmailsForTesting = new CopyOnWriteArrayList<>();
    private volatile boolean simulateDeliveryFailureForTesting = false;

    @Autowired
    public WelcomeEmailService(
            WelcomeEmailLogRepository welcomeEmailLogRepository,
            @Autowired(required = false) JavaMailSender mailSender,
            PlatformTransactionManager transactionManager
    ) {
        this.welcomeEmailLogRepository = welcomeEmailLogRepository;
        this.mailSender = mailSender;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public WelcomeEmailService(
            WelcomeEmailLogRepository welcomeEmailLogRepository,
            JavaMailSender mailSender,
            TransactionTemplate transactionTemplate
    ) {
        this.welcomeEmailLogRepository = welcomeEmailLogRepository;
        this.mailSender = mailSender;
        this.transactionTemplate = transactionTemplate;
        if (this.transactionTemplate != null) {
            this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        }
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void setMailEnabledForTesting(boolean mailEnabled) {
        this.mailEnabled = mailEnabled;
    }

    public boolean isMailConfigured() {
        return mailEnabled && mailHost != null && !mailHost.isBlank() && mailSender != null;
    }

    public void sendWelcomeEmailForStudent(Long studentId, String fullName, String email) {
        if (studentId == null || email == null || email.isBlank()) {
            log.warn("Cannot process welcome email with null studentId or empty email.");
            return;
        }

        // If email sending is explicitly paused/disabled, record a DISABLED log entry without attempting delivery
        if (!mailEnabled) {
            log.info("[WELCOME-EMAIL-PAUSED] Outbound email sending is paused (SPARS_EMAIL_SENDING_ENABLED=false). Recording welcome email log with status DISABLED for student ID: {}", studentId);
            try {
                transactionTemplate.execute(status -> {
                    if (welcomeEmailLogRepository.existsByStudentId(studentId)) {
                        log.warn("Welcome email record already exists for student ID: {}. Skipping duplicate dispatch.", studentId);
                        return null;
                    }

                    WelcomeEmailLog newLog = new WelcomeEmailLog(studentId, email.trim().toLowerCase(), fullName != null ? fullName.trim() : "Student");
                    newLog.setStatus(WelcomeEmailStatus.DISABLED);
                    newLog.setLastError("Outbound email delivery is temporarily paused (SPARS_EMAIL_SENDING_ENABLED=false)");
                    newLog.setAttemptCount(0);
                    welcomeEmailLogRepository.saveAndFlush(newLog);
                    return newLog.getId();
                });
            } catch (Exception ex) {
                log.warn("Welcome email record collision for student ID: {}: {}", studentId, ex.getMessage());
            }
            return;
        }

        // 1. Strict deduplication check & log creation in a short dedicated transaction
        Long emailLogId;
        try {
            emailLogId = transactionTemplate.execute(status -> {
                if (welcomeEmailLogRepository.existsByStudentId(studentId)) {
                    log.warn("Welcome email record already exists for student ID: {}. Skipping duplicate dispatch.", studentId);
                    return null;
                }

                WelcomeEmailLog newLog = new WelcomeEmailLog(studentId, email.trim().toLowerCase(), fullName != null ? fullName.trim() : "Student");
                newLog = welcomeEmailLogRepository.saveAndFlush(newLog);
                return newLog.getId();
            });
        } catch (Exception ex) {
            log.warn("Welcome email record already initiated or concurrent conflict for student ID: {}: {}", studentId, ex.getMessage());
            return;
        }

        if (emailLogId == null) {
            return;
        }

        // 2. Perform decoupled delivery outside of any active database transaction
        attemptDeliveryDecoupled(emailLogId);
    }

    public boolean retryWelcomeEmail(Long studentId) {
        if (!mailEnabled) {
            log.info("[WELCOME-EMAIL-PAUSED] Outbound email delivery is paused. Cannot retry welcome email for student ID: {}", studentId);
            return false;
        }

        Long logId = transactionTemplate.execute(status -> {
            Optional<WelcomeEmailLog> optionalLog = welcomeEmailLogRepository.findByStudentId(studentId);
            if (optionalLog.isEmpty()) {
                log.warn("No welcome email record found for student ID: {} to retry.", studentId);
                return null;
            }

            WelcomeEmailLog emailLog = optionalLog.get();

            // Deduplication safeguard: Never re-send if already marked SENT
            if (emailLog.getStatus() == WelcomeEmailStatus.SENT) {
                log.info("Welcome email for student ID: {} was already delivered successfully. Skipping retry.", studentId);
                return null;
            }

            // Bounded retry safeguard: Do not exceed max attempts
            if (emailLog.getAttemptCount() >= emailLog.getMaxAttempts()) {
                log.warn("Welcome email for student ID: {} reached maximum retry attempts ({}/{}).",
                        studentId, emailLog.getAttemptCount(), emailLog.getMaxAttempts());
                return null;
            }

            return emailLog.getId();
        });

        if (logId == null) {
            return false;
        }

        return attemptDeliveryDecoupled(logId);
    }

    public int retryPendingEmails() {
        if (!mailEnabled) {
            return 0;
        }

        // Step 1: Query pending logs within a short transaction
        List<Long> pendingLogIds = transactionTemplate.execute(status -> {
            List<WelcomeEmailLog> pendingLogs = welcomeEmailLogRepository.findByStatusAndAttemptCountLessThan(
                    WelcomeEmailStatus.FAILED, 3
            );
            return pendingLogs.stream().map(WelcomeEmailLog::getId).toList();
        });

        if (pendingLogIds == null || pendingLogIds.isEmpty()) {
            return 0;
        }

        // Step 2: Deliver each email individually without holding an ongoing database transaction
        int successfulRetries = 0;
        for (Long logId : pendingLogIds) {
            if (attemptDeliveryDecoupled(logId)) {
                successfulRetries++;
            }
        }
        return successfulRetries;
    }

    public int resumeDisabledEmails() {
        if (!mailEnabled) {
            return 0;
        }

        List<Long> disabledLogIds = transactionTemplate.execute(status -> {
            List<WelcomeEmailLog> disabledLogs = welcomeEmailLogRepository.findByStatusAndAttemptCountLessThan(
                    WelcomeEmailStatus.DISABLED, 3
            );
            return disabledLogs.stream().map(WelcomeEmailLog::getId).toList();
        });

        if (disabledLogIds == null || disabledLogIds.isEmpty()) {
            return 0;
        }

        int delivered = 0;
        for (Long logId : disabledLogIds) {
            if (attemptDeliveryDecoupled(logId)) {
                delivered++;
            }
        }
        return delivered;
    }

    @Scheduled(fixedDelayString = "${spars.mail.welcome-retry.interval-ms:300000}", initialDelay = 60000)
    public void scheduledRetryPendingEmails() {
        if (!mailEnabled || !isMailConfigured()) {
            return;
        }
        try {
            int retried = retryPendingEmails();
            if (retried > 0) {
                log.info("[WELCOME-EMAIL-RECOVERY] Successfully recovered and delivered {} pending welcome emails.", retried);
            }
        } catch (Exception ex) {
            log.error("[WELCOME-EMAIL-RECOVERY] Error during automated welcome email recovery: {}", ex.getMessage());
        }
    }

    private record DeliverySnapshot(Long logId, Long studentId, String recipientEmail, String recipientName) {}

    private boolean attemptDeliveryDecoupled(Long logId) {
        if (!mailEnabled) {
            log.info("[WELCOME-EMAIL-PAUSED] Outbound email delivery is paused. Delivery attempt for log ID: {} blocked.", logId);
            return false;
        }

        if (logId == null) {
            log.warn("Cannot attempt welcome email delivery with null logId");
            return false;
        }

        // Phase 1: Atomically prepare attempt in a short transaction with pessimistic row lock
        DeliverySnapshot snapshot = transactionTemplate.execute(status -> {
            Optional<WelcomeEmailLog> opt = welcomeEmailLogRepository.findByIdForUpdate(logId);
            if (opt.isEmpty()) return null;
            WelcomeEmailLog emailLog = opt.get();
            if (emailLog.getStatus() == WelcomeEmailStatus.SENT) return null;
            if (emailLog.getAttemptCount() >= emailLog.getMaxAttempts()) return null;

            // Concurrency guard: If already in-flight (PENDING with recent attempt within 30 seconds), prevent concurrent duplicate dispatch
            if (emailLog.getStatus() == WelcomeEmailStatus.PENDING && emailLog.getLastAttemptAt() != null
                    && emailLog.getLastAttemptAt().isAfter(LocalDateTime.now().minusSeconds(30))) {
                log.info("Welcome email for log ID: {} is currently in-flight. Skipping concurrent attempt.", logId);
                return null;
            }

            emailLog.setStatus(WelcomeEmailStatus.PENDING);
            emailLog.setAttemptCount(emailLog.getAttemptCount() + 1);
            emailLog.setLastAttemptAt(LocalDateTime.now());
            welcomeEmailLogRepository.saveAndFlush(emailLog);
            return new DeliverySnapshot(emailLog.getId(), emailLog.getStudentId(), emailLog.getRecipientEmail(), emailLog.getRecipientName());
        });

        if (snapshot == null) {
            return false;
        }

        // Phase 2: External SMTP dispatch executed strictly OUTSIDE any database transaction
        boolean success = false;
        String errorMessage = null;
        try {
            if (simulateDeliveryFailureForTesting) {
                throw new RuntimeException("Simulated SMTP delivery failure for testing");
            }

            String htmlBody = buildHtmlBody(snapshot.recipientName(), websiteUrl);
            String textBody = buildTextBody(snapshot.recipientName(), websiteUrl);

            if (isMailConfigured()) {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(mailFrom);
                helper.setTo(snapshot.recipientEmail());
                helper.setSubject(WELCOME_SUBJECT);
                helper.setText(textBody, htmlBody);
                mailSender.send(mimeMessage);
                log.info("[WELCOME-EMAIL-DELIVERED] Sent welcome email to {}", maskEmail(snapshot.recipientEmail()));
            } else {
                log.info("[WELCOME-EMAIL-MOCK] Simulated welcome email for student ID: {} to {} using URL: {}",
                        snapshot.studentId(), maskEmail(snapshot.recipientEmail()), websiteUrl);
            }

            sentEmailsForTesting.add(new SentEmailRecord(
                    snapshot.studentId(),
                    snapshot.recipientEmail(),
                    snapshot.recipientName(),
                    WELCOME_SUBJECT,
                    htmlBody,
                    textBody,
                    websiteUrl
            ));
            success = true;

        } catch (Exception ex) {
            errorMessage = sanitizeError(ex.getMessage());
            log.error("[WELCOME-EMAIL-FAILED] Failed delivering welcome email to student ID: {}. Error: {}",
                    snapshot.studentId(), errorMessage);
            success = false;
        }

        // Phase 3: Atomically record final delivery status in a short transaction
        final boolean finalSuccess = success;
        final String finalErrorMessage = errorMessage;
        transactionTemplate.executeWithoutResult(status -> {
            Optional<WelcomeEmailLog> opt = welcomeEmailLogRepository.findById(snapshot.logId());
            if (opt.isPresent()) {
                WelcomeEmailLog emailLog = opt.get();
                if (finalSuccess) {
                    emailLog.setStatus(WelcomeEmailStatus.SENT);
                    emailLog.setSentAt(LocalDateTime.now());
                    emailLog.setLastError(null);
                } else {
                    emailLog.setStatus(WelcomeEmailStatus.FAILED);
                    emailLog.setLastError(finalErrorMessage);
                }
                welcomeEmailLogRepository.saveAndFlush(emailLog);
            }
        });

        return success;
    }

    public String buildHtmlBody(String recipientName, String url) {
        String safeName = HtmlUtils.htmlEscape(recipientName != null ? recipientName : "Student");
        String safeUrl = HtmlUtils.htmlEscape(url != null ? url : "https://spars.edu");

        String template = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Welcome to SPARS</title>
                  <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; line-height: 1.6; color: #1e293b; background-color: #f8fafc; margin: 0; padding: 0; }
                    .wrapper { width: 100%; max-width: 600px; margin: 24px auto; background-color: #ffffff; border: 1px solid #e2e8f0; border-radius: 8px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.05); }
                    .header { background: linear-gradient(135deg, #1e3a8a 0%, #2563eb 100%); color: #ffffff; padding: 28px 24px; text-align: center; }
                    .header h1 { margin: 0; font-size: 24px; font-weight: 700; letter-spacing: -0.025em; }
                    .header p { margin: 6px 0 0; font-size: 14px; opacity: 0.9; }
                    .content { padding: 32px 28px; }
                    .greeting { font-size: 18px; font-weight: 600; color: #0f172a; margin-bottom: 16px; }
                    .message { font-size: 15px; color: #334155; margin-bottom: 20px; }
                    .highlight-box { background-color: #eff6ff; border-left: 4px solid #3b82f6; padding: 16px 20px; border-radius: 4px; margin: 24px 0; font-size: 14px; color: #1e40af; }
                    .cta-container { text-align: center; margin: 32px 0; }
                    .cta-button { display: inline-block; background-color: #2563eb; color: #ffffff !important; text-decoration: none; font-weight: 600; font-size: 15px; padding: 12px 28px; border-radius: 6px; }
                    .link-fallback { font-size: 13px; color: #64748b; word-break: break-all; margin-top: 16px; text-align: center; }
                    .link-fallback a { color: #2563eb; text-decoration: underline; }
                    .footer { background-color: #f1f5f9; padding: 20px 24px; text-align: center; font-size: 12px; color: #64748b; border-top: 1px solid #e2e8f0; }
                  </style>
                </head>
                <body>
                  <div class="wrapper">
                    <div class="header">
                      <h1>SPARS</h1>
                      <p>Student Placement & Academic Readiness System</p>
                    </div>
                    <div class="content">
                      <div class="greeting">Dear {{safeName}},</div>
                      <p class="message">Thank you for registering with <strong>SPARS (Student Placement & Academic Readiness System)</strong>!</p>
                      <div class="highlight-box">
                        <strong>About SPARS:</strong><br>
                        SPARS empowers students to track academic milestones, verify technical skills, benchmark career placement readiness, and prepare for industry opportunities through transparent, evidence-based performance insights.
                      </div>
                      <p class="message">Your account has been successfully created. Click below to sign in and begin exploring your readiness dashboard:</p>
                      <div class="cta-container">
                        <a href="{{safeUrl}}" class="cta-button" target="_blank" rel="noopener noreferrer">Access SPARS Portal</a>
                      </div>
                      <div class="link-fallback">
                        Or open this link directly in your browser:<br>
                        <a href="{{safeUrl}}" target="_blank" rel="noopener noreferrer">{{safeUrl}}</a>
                      </div>
                    </div>
                    <div class="footer">
                      <p>This is an automated message from the Student Placement & Academic Readiness System.</p>
                      <p>If you did not register for an account on SPARS, please contact your institutional administrator.</p>
                      <p>&copy; 2026 SPARS. All rights reserved.</p>
                    </div>
                  </div>
                </body>
                </html>
                """;
        return template.replace("{{safeName}}", safeName).replace("{{safeUrl}}", safeUrl);
    }

    public String buildTextBody(String recipientName, String url) {
        String name = recipientName != null ? recipientName : "Student";
        String link = url != null ? url : "https://spars.edu";

        String template = """
                Dear {{name}},

                Thank you for registering with SPARS (Student Placement & Academic Readiness System)!

                About SPARS:
                SPARS empowers students to track academic milestones, verify technical skills, benchmark career placement readiness, and prepare for industry opportunities through transparent, evidence-based performance insights.

                Your account has been successfully created and is ready to use. You can access the SPARS portal at:
                {{link}}

                If you did not register for an account on SPARS, please contact your institutional administrator.

                Best regards,
                The SPARS Team
                """;
        return template.replace("{{name}}", name).replace("{{link}}", link);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIdx = email.indexOf('@');
        String name = email.substring(0, atIdx);
        String domain = email.substring(atIdx);
        if (name.length() <= 2) return name.charAt(0) + "***" + domain;
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
    }

    private String sanitizeError(String errorMsg) {
        if (errorMsg == null) return "Unknown delivery error";
        String sanitized = errorMsg.replaceAll("(?i)(password|secret|key|token|auth)=[^&\\s]+", "$1=***");
        if (sanitized.length() > 490) {
            sanitized = sanitized.substring(0, 490) + "...";
        }
        return sanitized;
    }

    // Testing and inspection helpers
    public List<SentEmailRecord> getSentEmailsForTesting() {
        return Collections.unmodifiableList(sentEmailsForTesting);
    }

    public void clearSentEmailsForTesting() {
        sentEmailsForTesting.clear();
    }

    public void setSimulateDeliveryFailureForTesting(boolean simulate) {
        this.simulateDeliveryFailureForTesting = simulate;
    }

    public void setWebsiteUrl(String websiteUrl) {
        this.websiteUrl = websiteUrl;
    }

    public record SentEmailRecord(
            Long studentId,
            String recipientEmail,
            String recipientName,
            String subject,
            String htmlBody,
            String textBody,
            String websiteUrl
    ) {}
}

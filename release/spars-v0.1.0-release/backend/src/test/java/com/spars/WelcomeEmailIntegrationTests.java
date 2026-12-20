package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.LoginRequest;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.Student;
import com.spars.entity.WelcomeEmailLog;
import com.spars.entity.WelcomeEmailStatus;
import com.spars.repository.StudentRepository;
import com.spars.repository.WelcomeEmailLogRepository;
import com.spars.service.WelcomeEmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class WelcomeEmailIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private WelcomeEmailLogRepository welcomeEmailLogRepository;

    @Autowired
    private WelcomeEmailService welcomeEmailService;

    @BeforeEach
    void setup() {
        welcomeEmailService.clearSentEmailsForTesting();
        welcomeEmailService.setSimulateDeliveryFailureForTesting(false);
        welcomeEmailLogRepository.deleteAll();
        studentRepository.deleteAll();
    }

    @Test
    @DisplayName("1: Successful registration triggers exactly one welcome email after transaction commit")
    void testSuccessfulRegistrationTriggersWelcomeEmailAfterCommit() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("Grace Hopper", "grace.hopper@example.edu", "StrongPass@2026", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        Optional<Student> studentOpt = studentRepository.findByEmail("grace.hopper@example.edu");
        assertThat(studentOpt).isPresent();
        Long studentId = studentOpt.get().getId();

        Optional<WelcomeEmailLog> emailLogOpt = welcomeEmailLogRepository.findByStudentId(studentId);
        assertThat(emailLogOpt).isPresent();
        WelcomeEmailLog emailLog = emailLogOpt.get();

        assertThat(emailLog.getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
        assertThat(emailLog.getRecipientEmail()).isEqualTo("grace.hopper@example.edu");
        assertThat(emailLog.getRecipientName()).isEqualTo("Grace Hopper");
        assertThat(emailLog.getSentAt()).isNotNull();
        assertThat(emailLog.getAttemptCount()).isEqualTo(1);
        assertThat(emailLog.getLastError()).isNull();

        List<WelcomeEmailService.SentEmailRecord> sentEmails = welcomeEmailService.getSentEmailsForTesting();
        assertThat(sentEmails).hasSize(1);
        WelcomeEmailService.SentEmailRecord sent = sentEmails.get(0);
        assertThat(sent.studentId()).isEqualTo(studentId);
        assertThat(sent.subject()).isEqualTo("Welcome to SPARS — Thank You for Registering!");
        assertThat(sent.recipientEmail()).isEqualTo("grace.hopper@example.edu");
    }

    @Test
    @DisplayName("2: Welcome email body contains student name and configured website URL")
    void testEmailContainsSavedStudentNameAndConfiguredWebsiteUrl() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("Alan Turing", "alan.turing@example.edu", "StrongPass@2026", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        List<WelcomeEmailService.SentEmailRecord> sentEmails = welcomeEmailService.getSentEmailsForTesting();
        assertThat(sentEmails).hasSize(1);
        WelcomeEmailService.SentEmailRecord record = sentEmails.get(0);

        // Name and Website URL in HTML Body
        assertThat(record.htmlBody()).contains("Dear Alan Turing,");
        assertThat(record.htmlBody()).contains(record.websiteUrl());
        assertThat(record.htmlBody()).contains("Student Placement & Academic Readiness System");

        // Name and Website URL in Text Fallback
        assertThat(record.textBody()).contains("Dear Alan Turing,");
        assertThat(record.textBody()).contains(record.websiteUrl());
        assertThat(record.textBody()).contains("SPARS empowers students to track academic milestones");
    }

    @Test
    @DisplayName("3a: Failed registration due to validation error sends no welcome email")
    void testFailedRegistrationSendsNoEmail() throws Exception {
        // Password and confirmation password mismatch
        StudentRegisterRequest req = new StudentRegisterRequest("Invalid User", "invalid@example.edu", "Pass@123", "Mismatch@123", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        assertThat(welcomeEmailLogRepository.count()).isEqualTo(0);
        assertThat(welcomeEmailService.getSentEmailsForTesting()).isEmpty();
    }

    @Test
    @DisplayName("3b: Duplicate registration conflict sends no additional welcome email")
    void testDuplicateRegistrationSendsNoAdditionalEmail() throws Exception {
        StudentRegisterRequest req1 = new StudentRegisterRequest("Ada Lovelace", "ada.lovelace@example.edu", "StrongPass@2026", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);

        // Attempt duplicate registration
        StudentRegisterRequest req2 = new StudentRegisterRequest("Ada Lovelace", "ada.lovelace@example.edu", "StrongPass@2026", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isConflict());

        // Still exactly 1 log and 1 email sent
        assertThat(welcomeEmailLogRepository.count()).isEqualTo(1);
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);
    }

    @Test
    @DisplayName("3c: User login does not trigger a welcome email")
    void testLoginSendsNoWelcomeEmail() throws Exception {
        StudentRegisterRequest regReq = new StudentRegisterRequest("Katherine Johnson", "katherine@example.edu", "StrongPass@2026", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andExpect(status().isCreated());

        welcomeEmailService.clearSentEmailsForTesting();

        // Perform login
        LoginRequest loginReq = new LoginRequest("katherine@example.edu", "StrongPass@2026");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk());

        // Zero welcome emails dispatched on login
        assertThat(welcomeEmailService.getSentEmailsForTesting()).isEmpty();
    }

    @Test
    @DisplayName("4: Email delivery failure does not delete account or fail registration")
    void testEmailDeliveryFailureDoesNotFailRegistration() throws Exception {
        welcomeEmailService.setSimulateDeliveryFailureForTesting(true);

        StudentRegisterRequest req = new StudentRegisterRequest("Margaret Hamilton", "margaret@example.edu", "StrongPass@2026", "9876543210");

        // Registration MUST still return 201 Created
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        // Account is safely saved in DB
        Optional<Student> studentOpt = studentRepository.findByEmail("margaret@example.edu");
        assertThat(studentOpt).isPresent();
        Long studentId = studentOpt.get().getId();

        // Email log records FAILED status safely
        Optional<WelcomeEmailLog> emailLogOpt = welcomeEmailLogRepository.findByStudentId(studentId);
        assertThat(emailLogOpt).isPresent();
        WelcomeEmailLog emailLog = emailLogOpt.get();
        assertThat(emailLog.getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(emailLog.getAttemptCount()).isEqualTo(1);
        assertThat(emailLog.getLastError()).contains("Simulated SMTP delivery failure");
        assertThat(emailLog.getSentAt()).isNull();
    }

    @Test
    @DisplayName("5: Bounded retries succeed and do not produce duplicate welcome emails")
    void testRetriesDoNotProduceDuplicateEmails() {
        Long dummyStudentId = 9999L;
        String email = "retry.test@example.edu";
        String name = "Retry Student";

        // Simulate initial failure
        welcomeEmailService.setSimulateDeliveryFailureForTesting(true);
        welcomeEmailService.sendWelcomeEmailForStudent(dummyStudentId, name, email);

        Optional<WelcomeEmailLog> failedLog = welcomeEmailLogRepository.findByStudentId(dummyStudentId);
        assertThat(failedLog).isPresent();
        assertThat(failedLog.get().getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(failedLog.get().getAttemptCount()).isEqualTo(1);

        // Turn off simulated failure and execute retry
        welcomeEmailService.setSimulateDeliveryFailureForTesting(false);
        boolean retrySuccess = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
        assertThat(retrySuccess).isTrue();

        Optional<WelcomeEmailLog> successLog = welcomeEmailLogRepository.findByStudentId(dummyStudentId);
        assertThat(successLog).isPresent();
        assertThat(successLog.get().getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
        assertThat(successLog.get().getAttemptCount()).isEqualTo(2);
        assertThat(successLog.get().getSentAt()).isNotNull();

        // Verify sent record count is 1
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);

        // Calling retry again on an already SENT email MUST return false and NOT send again (deduplication)
        boolean secondRetry = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
        assertThat(secondRetry).isFalse();
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1); // Still exactly 1
    }

    @Test
    @DisplayName("7: HTML escaping prevents injection and emails contain no credentials or tokens")
    void testHtmlEscapingAndNoSensitiveCredentials() {
        String xssName = "Student <script>alert('xss')</script> & Partners \"Quote\"";
        String sampleUrl = "https://spars.example.com";

        String htmlBody = welcomeEmailService.buildHtmlBody(xssName, sampleUrl);
        String textBody = welcomeEmailService.buildTextBody(xssName, sampleUrl);

        // Escaped HTML checks
        assertThat(htmlBody).doesNotContain("<script>");
        assertThat(htmlBody).contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;");
        assertThat(htmlBody).contains("&amp; Partners");
        assertThat(htmlBody).contains("&quot;Quote&quot;");

        // Zero credentials / tokens check
        assertThat(htmlBody).doesNotContain("password");
        assertThat(htmlBody).doesNotContain("Bearer");
        assertThat(htmlBody).doesNotContain("jwt");
        assertThat(htmlBody).doesNotContain("otp");

        assertThat(textBody).doesNotContain("password");
        assertThat(textBody).doesNotContain("Bearer");
        assertThat(textBody).doesNotContain("jwt");
        assertThat(textBody).doesNotContain("otp");
    }

    @Test
    @DisplayName("8: Automated bounded retry recovers failed welcome emails up to max attempts")
    void testAutomatedBoundedRetryRecoversFailedEmails() {
        Long dummyId1 = 8001L;
        Long dummyId2 = 8002L;

        // 1. Send with simulated failure
        welcomeEmailService.setSimulateDeliveryFailureForTesting(true);
        welcomeEmailService.sendWelcomeEmailForStudent(dummyId1, "Failed One", "failed1@example.edu");
        welcomeEmailService.sendWelcomeEmailForStudent(dummyId2, "Failed Two", "failed2@example.edu");

        assertThat(welcomeEmailLogRepository.findByStudentId(dummyId1).orElseThrow().getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(welcomeEmailLogRepository.findByStudentId(dummyId2).orElseThrow().getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);

        // 2. Clear failure and execute retryPendingEmails()
        welcomeEmailService.setSimulateDeliveryFailureForTesting(false);
        int recovered = welcomeEmailService.retryPendingEmails();
        assertThat(recovered).isEqualTo(2);

        // 3. Verify both are now SENT with attemptCount = 2
        WelcomeEmailLog log1 = welcomeEmailLogRepository.findByStudentId(dummyId1).orElseThrow();
        WelcomeEmailLog log2 = welcomeEmailLogRepository.findByStudentId(dummyId2).orElseThrow();
        assertThat(log1.getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
        assertThat(log1.getAttemptCount()).isEqualTo(2);
        assertThat(log2.getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
        assertThat(log2.getAttemptCount()).isEqualTo(2);

        // 4. Running retry again finds 0 pending
        int recoveredSecond = welcomeEmailService.retryPendingEmails();
        assertThat(recoveredSecond).isEqualTo(0);
    }

    @Test
    @DisplayName("9: Concurrency safeguard prevents duplicate emails when delivery is already in-flight")
    void testConcurrentDeliverySafeguardPreventsDuplicateSend() {
        Long dummyStudentId = 8999L;

        // 1. First send completes
        welcomeEmailService.sendWelcomeEmailForStudent(dummyStudentId, "Concurrent Student", "concurrent@example.edu");
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);

        // 2. Immediate second retry while SENT is skipped
        boolean secondAttempt = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
        assertThat(secondAttempt).isFalse();
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);

        // 3. If log status is manually set to PENDING with recent attempt timestamp, in-flight guard prevents duplicate send
        WelcomeEmailLog log = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        log.setStatus(WelcomeEmailStatus.PENDING);
        log.setLastAttemptAt(java.time.LocalDateTime.now());
        welcomeEmailLogRepository.saveAndFlush(log);

        boolean inFlightAttempt = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
        assertThat(inFlightAttempt).isFalse();
        assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);
    }

    @Test
    @DisplayName("10: Multithreaded concurrent retry attempts execute atomic row-level claim preventing duplicate emails")
    void testMultithreadedConcurrentClaimPreventsDuplicateDelivery() throws Exception {
        Long dummyStudentId = 9111L;

        // 1. Setup a welcome email log in FAILED status
        WelcomeEmailLog initialLog = new WelcomeEmailLog(dummyStudentId, "multithread@example.edu", "Concurrent Student");
        initialLog.setStatus(WelcomeEmailStatus.FAILED);
        initialLog.setAttemptCount(1);
        initialLog.setLastAttemptAt(java.time.LocalDateTime.now().minusMinutes(2)); // Old attempt outside lease window
        welcomeEmailLogRepository.saveAndFlush(initialLog);

        int threadCount = 6;
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(threadCount);
        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finishLatch = new java.util.concurrent.CountDownLatch(threadCount);
        java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await(); // Simultaneous release
                    boolean dispatched = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
                    if (dispatched) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception ignored) {
                } finally {
                    finishLatch.countDown();
                }
            });
        }

        // Release all threads simultaneously
        startLatch.countDown();
        finishLatch.await(10, java.util.concurrent.TimeUnit.SECONDS);
        executor.shutdown();

        // 2. Exactly ONE thread must have succeeded in claiming and delivering the email
        assertThat(successCount.get()).isEqualTo(1);

        // 3. Exactly ONE email must be dispatched/recorded in the delivery audit
        List<WelcomeEmailService.SentEmailRecord> sentRecords = welcomeEmailService.getSentEmailsForTesting().stream()
                .filter(r -> r.studentId().equals(dummyStudentId))
                .toList();
        assertThat(sentRecords).hasSize(1);

        // 4. Record status must be SENT and attempt count must be 2 (1 initial + 1 atomic claim retry)
        WelcomeEmailLog finalLog = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        assertThat(finalLog.getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
        assertThat(finalLog.getAttemptCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("11: Permanent SMTP failure stops after reaching max attempts (3) without infinite retries")
    void testPermanentFailureStopsAtMaxAttemptsWithoutInfiniteRetries() {
        Long dummyStudentId = 7777L;
        String email = "permanent.failure@example.edu";
        String name = "Permanent Failure Student";

        // Keep simulated delivery failure permanently active
        welcomeEmailService.setSimulateDeliveryFailureForTesting(true);

        // Attempt 1: Initial dispatch
        welcomeEmailService.sendWelcomeEmailForStudent(dummyStudentId, name, email);
        WelcomeEmailLog log1 = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        assertThat(log1.getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(log1.getAttemptCount()).isEqualTo(1);

        // Attempt 2: First retry
        welcomeEmailService.retryPendingEmails();
        WelcomeEmailLog log2 = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        assertThat(log2.getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(log2.getAttemptCount()).isEqualTo(2);

        // Attempt 3: Second retry (reaches maxAttempts = 3)
        welcomeEmailService.retryPendingEmails();
        WelcomeEmailLog log3 = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        assertThat(log3.getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(log3.getAttemptCount()).isEqualTo(3);

        // Attempt 4: Further automated retry cycles MUST NOT attempt delivery again
        int furtherRecoveries = welcomeEmailService.retryPendingEmails();
        assertThat(furtherRecoveries).isEqualTo(0);

        // Manual retry call directly also returns false and does not exceed maxAttempts
        boolean directRetry = welcomeEmailService.retryWelcomeEmail(dummyStudentId);
        assertThat(directRetry).isFalse();

        WelcomeEmailLog finalLog = welcomeEmailLogRepository.findByStudentId(dummyStudentId).orElseThrow();
        assertThat(finalLog.getStatus()).isEqualTo(WelcomeEmailStatus.FAILED);
        assertThat(finalLog.getAttemptCount()).isEqualTo(3); // Capped at exactly 3
        assertThat(welcomeEmailService.getSentEmailsForTesting()).isEmpty();
    }

    @Test
    @DisplayName("12: Pausing email sending records DISABLED status without outbound dispatch and registration succeeds")
    void testEmailSendingPausedRecordsDisabledStatusWithoutOutboundDispatch() throws Exception {
        try {
            welcomeEmailService.setMailEnabledForTesting(false);

            StudentRegisterRequest req = new StudentRegisterRequest("Grace Hopper Paused", "grace.paused@example.edu", "StrongPass@2026", "9876543210");

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated());

            Optional<Student> studentOpt = studentRepository.findByEmail("grace.paused@example.edu");
            assertThat(studentOpt).isPresent();
            Long studentId = studentOpt.get().getId();

            Optional<WelcomeEmailLog> emailLogOpt = welcomeEmailLogRepository.findByStudentId(studentId);
            assertThat(emailLogOpt).isPresent();
            WelcomeEmailLog emailLog = emailLogOpt.get();

            assertThat(emailLog.getStatus()).isEqualTo(WelcomeEmailStatus.DISABLED);
            assertThat(emailLog.getRecipientEmail()).isEqualTo("grace.paused@example.edu");
            assertThat(emailLog.getAttemptCount()).isEqualTo(0);
            assertThat(emailLog.getLastError()).contains("paused");

            // Zero outbound or simulated emails dispatched
            assertThat(welcomeEmailService.getSentEmailsForTesting()).isEmpty();

            // Direct retry while still paused must also return false
            boolean retryResult = welcomeEmailService.retryWelcomeEmail(studentId);
            assertThat(retryResult).isFalse();

            // Future resumption: when email sending is reactivated
            welcomeEmailService.setMailEnabledForTesting(true);
            int resumed = welcomeEmailService.resumeDisabledEmails();
            assertThat(resumed).isEqualTo(1);

            WelcomeEmailLog resumedLog = welcomeEmailLogRepository.findByStudentId(studentId).orElseThrow();
            assertThat(resumedLog.getStatus()).isEqualTo(WelcomeEmailStatus.SENT);
            assertThat(resumedLog.getSentAt()).isNotNull();
            assertThat(welcomeEmailService.getSentEmailsForTesting()).hasSize(1);

        } finally {
            welcomeEmailService.setMailEnabledForTesting(true);
        }
    }
}

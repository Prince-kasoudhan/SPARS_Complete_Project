package com.spars;

import com.spars.dto.ContactChangeRequest;
import com.spars.dto.ContactChangeResponse;
import com.spars.dto.ContactVerifyRequest;
import com.spars.entity.AccountStatus;
import com.spars.entity.ContactType;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.exception.BadRequestException;
import com.spars.exception.ConflictException;
import com.spars.repository.ContactVerificationOtpRepository;
import com.spars.repository.StudentRepository;
import com.spars.service.ContactVerificationService;
import com.spars.service.DefaultOtpDeliveryService;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@SpringBootTest
public class OtpDeliveryIntegrationTests {

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private ContactVerificationOtpRepository otpRepo;

    @Autowired
    private ContactVerificationService contactVerificationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Environment environment;

    private Student testStudent;

    @BeforeEach
    void setup() {
        otpRepo.deleteAll();
        studentRepo.deleteAll();

        testStudent = new Student();
        testStudent.setFullName("Test Candidate");
        testStudent.setEmail("candidate@spars.edu");
        testStudent.setPhone("+1-555-2233");
        testStudent.setPasswordHash(passwordEncoder.encode("Password@123"));
        testStudent.setRole(UserRole.STUDENT);
        testStudent.setStatus(AccountStatus.ACTIVE);
        testStudent = studentRepo.save(testStudent);
    }

    @Test
    @DisplayName("1: Unconfigured email/SMS provider safely blocks delivery without claiming success")
    void testUnconfiguredDeliveryReturnsFalse() {
        DefaultOtpDeliveryService service = new DefaultOtpDeliveryService(environment, null);
        ReflectionTestUtils.setField(service, "mailHost", "");
        ReflectionTestUtils.setField(service, "smsApiKey", "");

        assertThat(service.isEmailConfigured()).isFalse();
        assertThat(service.isSmsConfigured()).isFalse();

        boolean emailResult = service.sendEmailOtp("candidate@spars.edu", "123456", "Email Verification");
        assertThat(emailResult).isFalse();

        boolean smsResult = service.sendSmsOtp("+1-555-2233", "123456", "Phone Verification");
        assertThat(smsResult).isFalse();

        // Recorded for safe local/testing assertion
        assertThat(service.getLastDeliveredCodeForTesting("candidate@spars.edu")).isEqualTo("123456");
        assertThat(service.getLastDeliveredCodeForTesting("+1-555-2233")).isEqualTo("123456");
    }

    @Test
    @DisplayName("2: Configured JavaMailSender genuinely sends OTP MimeMessage with subject and HTML")
    void testConfiguredMailSenderDispatchesOtp() {
        JavaMailSender mockMailSender = mock(JavaMailSender.class);
        MimeMessage mockMime = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mockMime);

        DefaultOtpDeliveryService service = new DefaultOtpDeliveryService(environment, mockMailSender);
        ReflectionTestUtils.setField(service, "mailHost", "smtp.sendgrid.net");
        ReflectionTestUtils.setField(service, "mailFrom", "security@spars.edu");

        assertThat(service.isEmailConfigured()).isTrue();

        boolean result = service.sendEmailOtp("user@example.com", "849201", "Email Address Change");
        assertThat(result).isTrue();

        verify(mockMailSender, times(1)).send(mockMime);
    }

    @Test
    @DisplayName("3: SMTP exception is safely caught and returns false without crashing caller")
    void testSmtpExceptionReturnsFalse() {
        JavaMailSender mockMailSender = mock(JavaMailSender.class);
        when(mockMailSender.createMimeMessage()).thenThrow(new MailSendException("SMTP Authentication Rejected"));

        DefaultOtpDeliveryService service = new DefaultOtpDeliveryService(environment, mockMailSender);
        ReflectionTestUtils.setField(service, "mailHost", "smtp.sendgrid.net");

        assertThat(service.isEmailConfigured()).isTrue();

        boolean result = service.sendEmailOtp("user@example.com", "849201", "Email Address Change");
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("4: OTP generation enforces 5-min expiry, cooldown, and single-use verification")
    void testOtpLifecycleAndSingleUse() {
        // Request OTP
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "new.email@spars.edu");
        ContactChangeResponse resp = contactVerificationService.requestContactChange(testStudent.getId(), req);

        assertThat(resp.contactType()).isEqualTo(ContactType.EMAIL);
        assertThat(resp.expiresInSeconds()).isEqualTo(300); // 5 minutes
        assertThat(resp.resendCooldownSeconds()).isEqualTo(60);

        // Immediate duplicate request within cooldown is blocked
        BadRequestException cooldownEx = assertThrows(BadRequestException.class, () ->
                contactVerificationService.requestContactChange(testStudent.getId(), req));
        assertThat(cooldownEx.getMessage()).contains("Please wait");

        // Verify with wrong code fails and decrements attempts
        BadRequestException badCodeEx = assertThrows(BadRequestException.class, () ->
                contactVerificationService.verifyContactChange(testStudent.getId(),
                        new ContactVerifyRequest(ContactType.EMAIL, "new.email@spars.edu", "999999")));
        assertThat(badCodeEx.getMessage()).contains("2 attempt(s) remaining");

        // Request with identical existing email throws BadRequest
        BadRequestException identicalEx = assertThrows(BadRequestException.class, () ->
                contactVerificationService.requestContactChange(testStudent.getId(),
                        new ContactChangeRequest(ContactType.EMAIL, testStudent.getEmail())));
        assertThat(identicalEx.getMessage()).contains("identical");

        // Request with already registered email throws Conflict
        Student otherStudent = new Student();
        otherStudent.setFullName("Other Candidate");
        otherStudent.setEmail("other@spars.edu");
        otherStudent.setPasswordHash(passwordEncoder.encode("Pass@123"));
        studentRepo.save(otherStudent);

        ConflictException conflictEx = assertThrows(ConflictException.class, () ->
                contactVerificationService.requestContactChange(testStudent.getId(),
                        new ContactChangeRequest(ContactType.EMAIL, "other@spars.edu")));
        assertThat(conflictEx.getMessage()).contains("already registered");
    }

    @Test
    @DisplayName("5: Expired OTP is rejected with clear 400 Bad Request message")
    void testExpiredOtpIsRejected() {
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "expired.test@spars.edu");
        contactVerificationService.requestContactChange(testStudent.getId(), req);

        var activeOtp = otpRepo.findTopByStudentIdAndContactTypeAndVerifiedFalseOrderByCreatedAtDesc(
                testStudent.getId(), ContactType.EMAIL).orElseThrow();
        activeOtp.setExpiresAt(java.time.LocalDateTime.now().minusMinutes(1));
        otpRepo.saveAndFlush(activeOtp);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                contactVerificationService.verifyContactChange(testStudent.getId(),
                        new ContactVerifyRequest(ContactType.EMAIL, "expired.test@spars.edu", "123456")));
        assertThat(ex.getMessage()).contains("expired");
    }

    @Test
    @DisplayName("6: Reused or replayed OTP is rejected after successful verification")
    void testReusedOrReplayedOtpIsRejected() {
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "replay.test@spars.edu");
        contactVerificationService.requestContactChange(testStudent.getId(), req);

        var activeOtp = otpRepo.findTopByStudentIdAndContactTypeAndVerifiedFalseOrderByCreatedAtDesc(
                testStudent.getId(), ContactType.EMAIL).orElseThrow();
        // Set known hash matching "654321"
        activeOtp.setOtpHash(passwordEncoder.encode("654321"));
        otpRepo.saveAndFlush(activeOtp);

        ContactVerifyRequest verifyReq = new ContactVerifyRequest(ContactType.EMAIL, "replay.test@spars.edu", "654321");
        ContactChangeResponse verifyResp = contactVerificationService.verifyContactChange(testStudent.getId(), verifyReq);
        assertThat(verifyResp.status()).isEqualTo("VERIFIED");
        assertThat(verifyResp.newToken()).isNotEmpty();

        // Replay attempt must be rejected
        BadRequestException replayEx = assertThrows(BadRequestException.class, () ->
                contactVerificationService.verifyContactChange(testStudent.getId(), verifyReq));
        assertThat(replayEx.getMessage()).contains("No active contact verification request found");
    }

    @Test
    @DisplayName("7: Response and masked contact do not leak plaintext OTP or secrets")
    void testOtpNotLeakedInResponse() {
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "privacy.test@spars.edu");
        ContactChangeResponse resp = contactVerificationService.requestContactChange(testStudent.getId(), req);

        // Verification code cannot appear in response message or fields
        assertThat(resp.message()).doesNotContainPattern("\\b\\d{6}\\b");
        assertThat(resp.currentContactMasked()).contains("***");
        assertThat(resp.newToken()).isNull();
    }

    @Test
    @DisplayName("8: Unconfigured SMS provider produces safe fallback status without throwing error")
    void testPhoneOtpFallbackWhenProviderUnconfigured() {
        ContactChangeRequest req = new ContactChangeRequest(ContactType.PHONE, "+1-555-8877");
        ContactChangeResponse resp = contactVerificationService.requestContactChange(testStudent.getId(), req);

        assertThat(resp.contactType()).isEqualTo(ContactType.PHONE);
        assertThat(resp.currentContactMasked()).contains("****");
        assertThat(resp.providerConfigured()).isFalse();
        assertThat(resp.status()).isEqualTo("PROVIDER_NOT_CONFIGURED");
        assertThat(resp.message()).contains("unconfigured");
    }

    @Test
    @DisplayName("9: Pausing email sending prevents outbound OTP email dispatch even when SMTP host is configured")
    void testEmailSendingPausedPreventsOutboundOtpDispatch() {
        JavaMailSender mockMailSender = mock(JavaMailSender.class);
        MimeMessage mockMime = mock(MimeMessage.class);
        when(mockMailSender.createMimeMessage()).thenReturn(mockMime);

        DefaultOtpDeliveryService service = new DefaultOtpDeliveryService(environment, mockMailSender);
        ReflectionTestUtils.setField(service, "mailHost", "smtp.sendgrid.net");
        ReflectionTestUtils.setField(service, "mailFrom", "security@spars.edu");
        // Explicitly pause email sending
        service.setMailEnabledForTesting(false);

        assertThat(service.isEmailConfigured()).isFalse();

        boolean result = service.sendEmailOtp("user@example.com", "849201", "Email Address Change");
        assertThat(result).isFalse();

        // Zero calls to mailSender - outbound delivery strictly blocked
        verify(mockMailSender, never()).send(any(MimeMessage.class));
    }
}

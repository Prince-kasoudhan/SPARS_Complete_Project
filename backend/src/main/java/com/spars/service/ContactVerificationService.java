package com.spars.service;

import com.spars.dto.ContactChangeRequest;
import com.spars.dto.ContactChangeResponse;
import com.spars.dto.ContactVerifyRequest;
import com.spars.entity.ContactType;
import com.spars.entity.ContactVerificationOtp;
import com.spars.entity.Student;
import com.spars.exception.BadRequestException;
import com.spars.exception.ConflictException;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.ContactVerificationOtpRepository;
import com.spars.repository.StudentRepository;
import com.spars.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ContactVerificationService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[+0-9()\\s-]{7,25}$");
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 3;

    private final StudentRepository studentRepo;
    private final ContactVerificationOtpRepository otpRepo;
    private final OtpDeliveryService deliveryService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final org.springframework.transaction.support.TransactionTemplate transactionTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    @org.springframework.beans.factory.annotation.Autowired
    public ContactVerificationService(
            StudentRepository studentRepo,
            ContactVerificationOtpRepository otpRepo,
            OtpDeliveryService deliveryService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditLogService auditLogService,
            org.springframework.transaction.PlatformTransactionManager transactionManager
    ) {
        this.studentRepo = studentRepo;
        this.otpRepo = otpRepo;
        this.deliveryService = deliveryService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
    }

    public ContactVerificationService(
            StudentRepository studentRepo,
            ContactVerificationOtpRepository otpRepo,
            OtpDeliveryService deliveryService,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditLogService auditLogService,
            org.springframework.transaction.support.TransactionTemplate transactionTemplate
    ) {
        this.studentRepo = studentRepo;
        this.otpRepo = otpRepo;
        this.deliveryService = deliveryService;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = transactionTemplate;
    }

    private record OtpDispatchPayload(
            String currentContact,
            String code,
            String studentPhone,
            String studentEmail,
            ContactType contactType,
            String target
    ) {}

    public ContactChangeResponse requestContactChange(Long studentId, ContactChangeRequest request) {
        // Phase 1: Atomically validate and persist OTP in a short transaction
        OtpDispatchPayload payload = transactionTemplate.execute(status -> {
            Student student = studentRepo.findById(studentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Student not found"));

            if (request.contactType() == null) {
                throw new BadRequestException("Contact type must be either EMAIL or PHONE");
            }

            String target = request.newContact() != null ? request.newContact().trim() : "";
            if (target.isBlank()) {
                throw new BadRequestException("New contact value cannot be empty");
            }

            String currentContact;
            if (request.contactType() == ContactType.EMAIL) {
                if (!EMAIL_PATTERN.matcher(target).matches()) {
                    throw new BadRequestException("Invalid email format");
                }
                if (target.equalsIgnoreCase(student.getEmail())) {
                    throw new BadRequestException("New email is identical to current email");
                }
                if (studentRepo.findByEmail(target).isPresent()) {
                    throw new ConflictException("Email is already registered by another account");
                }
                currentContact = student.getEmail();
            } else {
                if (!PHONE_PATTERN.matcher(target).matches()) {
                    throw new BadRequestException("Invalid phone number format");
                }
                if (target.equals(student.getPhone())) {
                    throw new BadRequestException("New phone is identical to current phone");
                }
                currentContact = (student.getPhone() != null && !student.getPhone().isBlank())
                        ? student.getPhone()
                        : student.getEmail();
            }

            // Check resend cooldown
            var activeOpt = otpRepo.findTopByStudentIdAndContactTypeAndVerifiedFalseOrderByCreatedAtDesc(
                    studentId,
                    request.contactType()
            );
            if (activeOpt.isPresent()) {
                ContactVerificationOtp existing = activeOpt.get();
                if (existing.getResendAvailableAt().isAfter(LocalDateTime.now())) {
                    long waitSeconds = Duration.between(LocalDateTime.now(), existing.getResendAvailableAt()).getSeconds() + 1;
                    throw new BadRequestException("Please wait " + waitSeconds + " seconds before requesting another verification code.");
                }
            }

            // Invalidate previous unverified OTPs for this student and contact type
            List<ContactVerificationOtp> stale = otpRepo.findByStudentIdAndContactTypeAndVerifiedFalse(studentId, request.contactType());
            for (ContactVerificationOtp o : stale) {
                o.setAttemptsRemaining(0);
            }
            otpRepo.saveAllAndFlush(stale);

            // Generate 6-digit numeric OTP
            int codeInt = 100000 + secureRandom.nextInt(900000);
            String code = String.valueOf(codeInt);

            ContactVerificationOtp otp = new ContactVerificationOtp();
            otp.setStudent(student);
            otp.setContactType(request.contactType());
            otp.setCurrentContact(currentContact);
            otp.setNewContact(target);
            otp.setOtpHash(passwordEncoder.encode(code));
            otp.setExpiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES));
            otp.setResendAvailableAt(LocalDateTime.now().plusSeconds(RESEND_COOLDOWN_SECONDS));
            otp.setAttemptsRemaining(MAX_ATTEMPTS);
            otp.setVerified(false);
            otp.setCreatedAt(LocalDateTime.now());
            otpRepo.saveAndFlush(otp);

            return new OtpDispatchPayload(
                    currentContact,
                    code,
                    student.getPhone(),
                    student.getEmail(),
                    request.contactType(),
                    target
            );
        });

        if (payload == null) {
            throw new BadRequestException("Unable to initiate contact verification request");
        }

        // Phase 2: Dispatch OTP via delivery provider strictly OUTSIDE the database transaction
        boolean dispatched;
        boolean providerConfigured;
        if (payload.contactType() == ContactType.EMAIL) {
            dispatched = deliveryService.sendEmailOtp(payload.currentContact(), payload.code(), "Email Address Change");
            providerConfigured = deliveryService.isEmailConfigured();
        } else {
            if (payload.studentPhone() != null && !payload.studentPhone().isBlank()) {
                dispatched = deliveryService.sendSmsOtp(payload.currentContact(), payload.code(), "Mobile Number Change");
                providerConfigured = deliveryService.isSmsConfigured();
            } else {
                dispatched = deliveryService.sendEmailOtp(payload.studentEmail(), payload.code(), "Mobile Number Change");
                providerConfigured = deliveryService.isEmailConfigured();
            }
        }

        String maskedContact = maskContact(payload.currentContact());
        String status = dispatched ? "OTP_DELIVERED" : (providerConfigured ? "DELIVERY_FAILED" : "PROVIDER_NOT_CONFIGURED");
        String message = providerConfigured
                ? (dispatched ? "Verification code sent to " + maskedContact : "Failed to deliver OTP via provider.")
                : "Verification code generated. Delivery provider is unconfigured in this environment (logged to server output for local test/verification).";

        return new ContactChangeResponse(
                status,
                payload.contactType(),
                maskedContact,
                payload.target(),
                OTP_EXPIRY_MINUTES * 60,
                RESEND_COOLDOWN_SECONDS,
                providerConfigured,
                message,
                null
        );
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public ContactChangeResponse verifyContactChange(Long studentId, ContactVerifyRequest request) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found"));

        if (request.contactType() == null) {
            throw new BadRequestException("Contact type must be either EMAIL or PHONE");
        }

        String target = request.newContact() != null ? request.newContact().trim() : "";
        String code = request.otpCode() != null ? request.otpCode().trim() : "";

        if (code.isBlank()) {
            throw new BadRequestException("Verification code cannot be empty");
        }

        var activeOpt = otpRepo.findTopByStudentIdAndContactTypeAndVerifiedFalseOrderByCreatedAtDesc(
                studentId,
                request.contactType()
        );

        if (activeOpt.isEmpty()) {
            throw new BadRequestException("No active contact verification request found. Please request a new verification code.");
        }

        ContactVerificationOtp otp = activeOpt.get();

        if (!otp.getNewContact().equalsIgnoreCase(target)) {
            throw new BadRequestException("Contact value does not match the active verification request.");
        }

        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Verification code has expired. Please request a new code.");
        }

        if (otp.getAttemptsRemaining() <= 0) {
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new code.");
        }

        if (!passwordEncoder.matches(code, otp.getOtpHash())) {
            int remaining = otp.getAttemptsRemaining() - 1;
            otp.setAttemptsRemaining(remaining);
            otpRepo.save(otp);
            if (remaining <= 0) {
                throw new BadRequestException("Invalid verification code. Maximum attempts reached. Please request a new code.");
            } else {
                throw new BadRequestException("Invalid verification code. " + remaining + " attempt(s) remaining.");
            }
        }

        // OTP code matches!
        otp.setVerified(true);
        otp.setVerifiedAt(LocalDateTime.now());
        otpRepo.save(otp);

        String newToken = null;
        if (request.contactType() == ContactType.EMAIL) {
            if (studentRepo.findByEmail(target).isPresent() && !target.equalsIgnoreCase(student.getEmail())) {
                throw new ConflictException("Email is already registered by another account");
            }
            String oldEmail = student.getEmail();
            student.setEmail(target);
            studentRepo.save(student);
            newToken = jwtService.generateToken(student.getId(), student.getEmail(), student.getRole());
            auditLogService.recordAction("EMAIL_CHANGED", student.getEmail(), "Student#" + student.getId(),
                    "Email changed from " + oldEmail + " to " + target + " via OTP verification");
        } else {
            String oldPhone = student.getPhone();
            student.setPhone(target);
            studentRepo.save(student);
            auditLogService.recordAction("PHONE_CHANGED", student.getEmail(), "Student#" + student.getId(),
                    "Phone changed from " + oldPhone + " to " + target + " via OTP verification");
        }

        return new ContactChangeResponse(
                "VERIFIED",
                request.contactType(),
                maskContact(otp.getCurrentContact()),
                target,
                0,
                0,
                true,
                (request.contactType() == ContactType.EMAIL ? "Email" : "Mobile number") + " updated successfully.",
                newToken
        );
    }

    private String maskContact(String contact) {
        if (contact == null) return "***";
        if (contact.contains("@")) {
            int atIdx = contact.indexOf('@');
            String name = contact.substring(0, atIdx);
            String domain = contact.substring(atIdx);
            if (name.length() <= 2) return name.charAt(0) + "***" + domain;
            return name.charAt(0) + "***" + name.charAt(name.length() - 1) + domain;
        } else {
            if (contact.length() <= 4) return "****";
            return "****" + contact.substring(contact.length() - 4);
        }
    }
}

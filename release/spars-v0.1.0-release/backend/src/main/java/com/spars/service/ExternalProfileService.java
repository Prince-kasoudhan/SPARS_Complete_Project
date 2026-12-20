package com.spars.service;

import com.spars.dto.CreateExternalProfileRequest;
import com.spars.dto.ExternalProfileDto;
import com.spars.entity.*;
import com.spars.exception.ResourceNotFoundException;
import com.spars.exception.UnauthorizedException;
import com.spars.exception.ValidationException;
import com.spars.repository.ExternalProfileRepository;
import com.spars.repository.ExternalProfileVerificationAttemptRepository;
import com.spars.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ExternalProfileService {

    private static final Logger log = LoggerFactory.getLogger(ExternalProfileService.class);

    private final ExternalProfileRepository profileRepo;
    private final ExternalProfileVerificationAttemptRepository attemptRepo;
    private final StudentRepository studentRepo;
    private final UrlValidationService urlValidationService;
    private final ExternalProfileVerificationService verificationService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

    @org.springframework.beans.factory.annotation.Autowired
    public ExternalProfileService(
            ExternalProfileRepository profileRepo,
            ExternalProfileVerificationAttemptRepository attemptRepo,
            StudentRepository studentRepo,
            UrlValidationService urlValidationService,
            ExternalProfileVerificationService verificationService,
            AuditLogService auditLogService,
            PlatformTransactionManager transactionManager
    ) {
        this.profileRepo = profileRepo;
        this.attemptRepo = attemptRepo;
        this.studentRepo = studentRepo;
        this.urlValidationService = urlValidationService;
        this.verificationService = verificationService;
        this.auditLogService = auditLogService;
        this.transactionTemplate = transactionManager != null ? new TransactionTemplate(transactionManager) : new TransactionTemplate();
    }

    public ExternalProfileService(
            ExternalProfileRepository profileRepo,
            ExternalProfileVerificationAttemptRepository attemptRepo,
            StudentRepository studentRepo,
            UrlValidationService urlValidationService,
            ExternalProfileVerificationService verificationService,
            AuditLogService auditLogService
    ) {
        this(profileRepo, attemptRepo, studentRepo, urlValidationService, verificationService, auditLogService, null);
    }

    @Transactional(readOnly = true)
    public List<ExternalProfileDto> listByStudentId(Long studentId) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        return profileRepo.findByStudentId(studentId).stream()
                .map(p -> toDto(p, student.getPublicId()))
                .toList();
    }

    @Transactional
    public ExternalProfileDto create(Long studentId, CreateExternalProfileRequest request) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        // 1. Strict URL validation, HTTPS enforcement, allowlist check, and SSRF prevention
        UrlValidationService.ValidatedProfile validated = urlValidationService.validateAndNormalize(
                request.profileUrl(),
                request.platform()
        );

        // 2. Anti-Fraud Duplicate Check across ALL students:
        // A single verified platform account must not be claimed by multiple student accounts!
        List<ExternalProfile> existingClaims = profileRepo.findByPlatformAndPlatformUsernameIgnoreCase(
                validated.platform(),
                validated.platformUsername()
        );

        for (ExternalProfile existing : existingClaims) {
            if (!existing.getStudent().getId().equals(studentId)) {
                // Log anti-fraud audit record
                auditLogService.log(
                        "SUSPICIOUS_DUPLICATE_PROFILE_LINK",
                        student.getEmail(),
                        "ExternalProfile:" + validated.platform() + ":" + validated.platformUsername(),
                        "Student ID " + studentId + " attempted to claim external profile already claimed by student ID " + existing.getStudent().getId()
                );
                throw new ValidationException(String.format(
                        "Anti-Fraud Policy Violation: %s account '%s' is already linked to another SPARS student account.",
                        validated.platform(), validated.platformUsername()
                ));
            }
        }

        // 3. Find or create profile for this student & platform
        ExternalProfile profile = profileRepo.findByStudentIdAndPlatform(studentId, validated.platform())
                .orElseGet(() -> {
                    ExternalProfile p = new ExternalProfile();
                    p.setStudent(student);
                    p.setPlatform(validated.platform());
                    return p;
                });

        profile.setProfileUrl(validated.normalizedUrl());
        profile.setPlatformUsername(validated.platformUsername());
        profile.setSelfReportedQuestionCount(request.selfReportedQuestionCount() != null ? Math.max(0, request.selfReportedQuestionCount()) : 0);
        profile.setUpdatedAt(LocalDateTime.now());

        // Reset data status on URL change if it's new
        if (profile.getId() == null) {
            profile.setOwnershipStatus(OwnershipStatus.UNVERIFIED);
            profile.setDataStatus(DataStatus.UNVERIFIED);
            profile.setVerifiedQuestionCount(null);
        }

        ExternalProfile saved = profileRepo.save(profile);
        auditLogService.log("EXTERNAL_PROFILE_LINKED", student.getEmail(), "ExternalProfile:" + saved.getId(), "Linked " + saved.getPlatform() + " profile " + saved.getPlatformUsername());
        return toDto(saved, student.getPublicId());
    }

    private record ProfileVerificationTarget(
            ExternalPlatform platform,
            String platformUsername,
            String expectedChallengeToken,
            String studentEmail,
            String publicId
    ) {}

    /**
     * Non-blocking verification lifecycle:
     * 1. Read-only validation & extraction (short read transaction).
     * 2. External HTTP network call (NO TRANSACTION, NO DATABASE CONNECTION HELD).
     * 3. Transactional atomic update & audit logging (short write transaction).
     */
    public ExternalProfileDto verify(Long profileId, Long studentId) {
        // Step 1: Pre-verification lookup and permission validation (read transaction)
        ProfileVerificationTarget target = transactionTemplate.execute(status -> {
            ExternalProfile profile = profileRepo.findById(profileId)
                    .orElseThrow(() -> new ResourceNotFoundException("External profile not found: " + profileId));

            if (!profile.getStudent().getId().equals(studentId)) {
                throw new UnauthorizedException("You do not have permission to verify this profile");
            }

            Student student = profile.getStudent();
            return new ProfileVerificationTarget(
                    profile.getPlatform(),
                    profile.getPlatformUsername(),
                    "spars-verify-" + student.getPublicId(),
                    student.getEmail(),
                    student.getPublicId()
            );
        });

        if (target == null) {
            throw new ResourceNotFoundException("External profile not found: " + profileId);
        }

        // Step 2: Perform safe verification request completely outside any database transaction
        ExternalProfileVerificationService.VerificationOutcome outcome = verificationService.verifyPlatform(
                target.platform(),
                target.platformUsername(),
                target.expectedChallengeToken()
        );

        // Step 3: Transactional atomic update and audit log recording
        return transactionTemplate.execute(status -> {
            ExternalProfile profile = profileRepo.findById(profileId)
                    .orElseThrow(() -> new ResourceNotFoundException("External profile not found: " + profileId));

            profile.setSourceCheckedAt(LocalDateTime.now());

            VerificationResult attemptResult;
            if (outcome.successful()) {
                attemptResult = VerificationResult.SUCCESS;
                profile.setDataStatus(DataStatus.VERIFIED);
                profile.setVerifiedQuestionCount(outcome.verifiedCount());
                profile.setLastVerifiedAt(LocalDateTime.now());
                if (outcome.ownershipStatus() != null) {
                    profile.setOwnershipStatus(outcome.ownershipStatus());
                }
                if (outcome.verificationMethod() != null) {
                    profile.setVerificationMethod(outcome.verificationMethod());
                }
            } else {
                attemptResult = "SERVICE_TIMEOUT".equals(outcome.reasonCode()) || "RATE_LIMITED".equals(outcome.reasonCode())
                        ? VerificationResult.UNAVAILABLE
                        : VerificationResult.FAILED;

                // Preserve previous valid data if stale, otherwise set ERROR
                if (profile.getVerifiedQuestionCount() != null) {
                    profile.setDataStatus(DataStatus.STALE);
                } else {
                    profile.setDataStatus(DataStatus.ERROR);
                }
            }

            // Record verification attempt for audit trail
            ExternalProfileVerificationAttempt attempt = new ExternalProfileVerificationAttempt(
                    profile,
                    outcome.verificationMethod() != null ? outcome.verificationMethod().name() : "API",
                    attemptResult,
                    outcome.reasonCode()
            );
            attemptRepo.save(attempt);

            ExternalProfile updated = profileRepo.save(profile);
            auditLogService.log("EXTERNAL_PROFILE_VERIFICATION_ATTEMPT", target.studentEmail(), "ExternalProfile:" + profile.getId(), "Result: " + attemptResult + ", Reason: " + outcome.reasonCode());
            return toDto(updated, target.publicId());
        });
    }

    @Transactional
    public void delete(Long profileId, Long studentId) {
        ExternalProfile profile = profileRepo.findById(profileId)
                .orElseThrow(() -> new ResourceNotFoundException("External profile not found: " + profileId));

        if (!profile.getStudent().getId().equals(studentId)) {
            throw new UnauthorizedException("You do not have permission to delete this profile");
        }

        profileRepo.delete(profile);
        auditLogService.log("EXTERNAL_PROFILE_DELETED", profile.getStudent().getEmail(), "ExternalProfile:" + profileId, "Removed external profile link");
    }

    private ExternalProfileDto toDto(ExternalProfile p, String studentPublicId) {
        boolean discrepancy = false;
        String discrepancyMsg = null;

        if (p.getVerifiedQuestionCount() != null && p.getSelfReportedQuestionCount() != null) {
            // Statistical discrepancy detection rule
            if (p.getSelfReportedQuestionCount() > (p.getVerifiedQuestionCount() * 2 + 30)) {
                discrepancy = true;
                discrepancyMsg = String.format(
                        "Risk Warning: Self-reported count (%d) is significantly higher than verified platform count (%d).",
                        p.getSelfReportedQuestionCount(), p.getVerifiedQuestionCount()
                );
            }
        }

        return new ExternalProfileDto(
                p.getId(),
                p.getPlatform(),
                p.getProfileUrl(),
                p.getPlatformUsername(),
                p.getOwnershipStatus(),
                p.getDataStatus(),
                p.getVerifiedQuestionCount(),
                p.getSelfReportedQuestionCount(),
                p.getVerificationMethod(),
                p.getSourceCheckedAt(),
                p.getLastVerifiedAt(),
                discrepancy,
                discrepancyMsg,
                "spars-verify-" + studentPublicId
        );
    }
}

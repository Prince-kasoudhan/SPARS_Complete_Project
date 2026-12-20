package com.spars.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "external_profile_verification_attempts",
        indexes = {
                @Index(name = "idx_attempt_profile", columnList = "external_profile_id"),
                @Index(name = "idx_attempt_time", columnList = "attempted_at")
        }
)
public class ExternalProfileVerificationAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "external_profile_id", nullable = false)
    private ExternalProfile externalProfile;

    @Column(nullable = false, length = 30)
    private String verificationMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VerificationResult result;

    @Column(nullable = false, length = 50)
    private String reasonCode;

    @Column(nullable = false)
    private LocalDateTime attemptedAt = LocalDateTime.now();

    public ExternalProfileVerificationAttempt() {}

    public ExternalProfileVerificationAttempt(ExternalProfile externalProfile, String verificationMethod, VerificationResult result, String reasonCode) {
        this.externalProfile = externalProfile;
        this.verificationMethod = verificationMethod;
        this.result = result;
        this.reasonCode = reasonCode;
        this.attemptedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ExternalProfile getExternalProfile() { return externalProfile; }
    public void setExternalProfile(ExternalProfile externalProfile) { this.externalProfile = externalProfile; }

    public String getVerificationMethod() { return verificationMethod; }
    public void setVerificationMethod(String verificationMethod) { this.verificationMethod = verificationMethod; }

    public VerificationResult getResult() { return result; }
    public void setResult(VerificationResult result) { this.result = result; }

    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }

    public LocalDateTime getAttemptedAt() { return attemptedAt; }
    public void setAttemptedAt(LocalDateTime attemptedAt) { this.attemptedAt = attemptedAt; }
}

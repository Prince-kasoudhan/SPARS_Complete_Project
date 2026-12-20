package com.spars.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "external_profiles",
        indexes = {
                @Index(name = "idx_ext_profile_student", columnList = "student_id"),
                @Index(name = "idx_ext_profile_platform_user", columnList = "platform, platform_username")
        }
)
public class ExternalProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ExternalPlatform platform;

    @Column(nullable = false, length = 500)
    private String profileUrl;

    @Column(name = "platform_username", length = 150)
    private String platformUsername;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OwnershipStatus ownershipStatus = OwnershipStatus.UNVERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DataStatus dataStatus = DataStatus.UNVERIFIED;

    @Column
    private Integer verifiedQuestionCount;

    @Column
    private Integer selfReportedQuestionCount;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private VerificationMethod verificationMethod;

    @Column
    private LocalDateTime sourceCheckedAt;

    @Column
    private LocalDateTime lastVerifiedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column
    private LocalDateTime updatedAt = LocalDateTime.now();

    public ExternalProfile() {}

    public ExternalProfile(Student student, ExternalPlatform platform, String profileUrl, String platformUsername, Integer selfReportedQuestionCount) {
        this.student = student;
        this.platform = platform;
        this.profileUrl = profileUrl;
        this.platformUsername = platformUsername;
        this.selfReportedQuestionCount = selfReportedQuestionCount;
        this.ownershipStatus = OwnershipStatus.UNVERIFIED;
        this.dataStatus = DataStatus.UNVERIFIED;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public ExternalPlatform getPlatform() { return platform; }
    public void setPlatform(ExternalPlatform platform) { this.platform = platform; }

    public String getProfileUrl() { return profileUrl; }
    public void setProfileUrl(String profileUrl) { this.profileUrl = profileUrl; }

    public String getPlatformUsername() { return platformUsername; }
    public void setPlatformUsername(String platformUsername) { this.platformUsername = platformUsername; }

    public OwnershipStatus getOwnershipStatus() { return ownershipStatus; }
    public void setOwnershipStatus(OwnershipStatus ownershipStatus) { this.ownershipStatus = ownershipStatus; }

    public DataStatus getDataStatus() { return dataStatus; }
    public void setDataStatus(DataStatus dataStatus) { this.dataStatus = dataStatus; }

    public Integer getVerifiedQuestionCount() { return verifiedQuestionCount; }
    public void setVerifiedQuestionCount(Integer verifiedQuestionCount) { this.verifiedQuestionCount = verifiedQuestionCount; }

    public Integer getSelfReportedQuestionCount() { return selfReportedQuestionCount; }
    public void setSelfReportedQuestionCount(Integer selfReportedQuestionCount) { this.selfReportedQuestionCount = selfReportedQuestionCount; }

    public VerificationMethod getVerificationMethod() { return verificationMethod; }
    public void setVerificationMethod(VerificationMethod verificationMethod) { this.verificationMethod = verificationMethod; }

    public LocalDateTime getSourceCheckedAt() { return sourceCheckedAt; }
    public void setSourceCheckedAt(LocalDateTime sourceCheckedAt) { this.sourceCheckedAt = sourceCheckedAt; }

    public LocalDateTime getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(LocalDateTime lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

package com.spars.repository;

import com.spars.entity.DataStatus;
import com.spars.entity.ExternalPlatform;
import com.spars.entity.ExternalProfile;
import com.spars.entity.OwnershipStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExternalProfileRepository extends JpaRepository<ExternalProfile, Long> {
    List<ExternalProfile> findByStudentId(Long studentId);
    Optional<ExternalProfile> findByIdAndStudentId(Long id, Long studentId);
    Optional<ExternalProfile> findByStudentIdAndPlatform(Long studentId, ExternalPlatform platform);
    List<ExternalProfile> findByPlatformAndPlatformUsernameIgnoreCase(ExternalPlatform platform, String platformUsername);
    List<ExternalProfile> findByPlatformAndProfileUrlIgnoreCase(ExternalPlatform platform, String profileUrl);

    @Query("SELECT ep FROM ExternalProfile ep WHERE ep.ownershipStatus = :ownershipStatus OR ep.dataStatus = :dataStatus")
    Page<ExternalProfile> findByOwnershipStatusOrDataStatus(
            @Param("ownershipStatus") OwnershipStatus ownershipStatus,
            @Param("dataStatus") DataStatus dataStatus,
            Pageable pageable
    );

    @Query("SELECT ep FROM ExternalProfile ep WHERE ep.dataStatus = 'ERROR' OR ep.ownershipStatus = 'FAILED' OR (ep.verifiedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount > (ep.verifiedQuestionCount * 2 + 50))")
    Page<ExternalProfile> findVerificationIssues(Pageable pageable);

    @Query("SELECT COUNT(ep) FROM ExternalProfile ep WHERE ep.dataStatus = 'ERROR' OR ep.ownershipStatus = 'FAILED' OR (ep.verifiedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount > (ep.verifiedQuestionCount * 2 + 50))")
    long countVerificationIssues();
}

package com.spars.repository;

import com.spars.entity.ExternalProfileVerificationAttempt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExternalProfileVerificationAttemptRepository extends JpaRepository<ExternalProfileVerificationAttempt, Long> {
    List<ExternalProfileVerificationAttempt> findByExternalProfileIdOrderByAttemptedAtDesc(Long externalProfileId);
    Page<ExternalProfileVerificationAttempt> findAllByOrderByAttemptedAtDesc(Pageable pageable);
}

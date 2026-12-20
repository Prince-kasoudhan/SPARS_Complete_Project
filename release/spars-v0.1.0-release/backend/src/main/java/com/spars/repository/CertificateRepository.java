package com.spars.repository;

import com.spars.entity.Certificate;
import com.spars.entity.CertificateVerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    List<Certificate> findByStudentId(Long studentId);
    Optional<Certificate> findByInternshipId(Long internshipId);
    List<Certificate> findByVerificationStatus(CertificateVerificationStatus status);
}

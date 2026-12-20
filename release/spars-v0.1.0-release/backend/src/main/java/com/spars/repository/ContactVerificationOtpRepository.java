package com.spars.repository;

import com.spars.entity.ContactType;
import com.spars.entity.ContactVerificationOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContactVerificationOtpRepository extends JpaRepository<ContactVerificationOtp, Long> {

    Optional<ContactVerificationOtp> findTopByStudentIdAndContactTypeAndVerifiedFalseOrderByCreatedAtDesc(
            Long studentId,
            ContactType contactType
    );

    List<ContactVerificationOtp> findByStudentIdAndContactTypeAndVerifiedFalse(
            Long studentId,
            ContactType contactType
    );

    void deleteAllByStudentId(Long studentId);
}

package com.spars.repository;

import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

    boolean existsByEmail(String email);

    Optional<Student> findByEmail(String email);

    boolean existsByRole(UserRole role);

    long countByRole(UserRole role);

    long countByRoleAndStatus(UserRole role, AccountStatus status);

    Page<Student> findByRole(UserRole role, Pageable pageable);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND (s.profileCompleted = false OR s.profileCompleted IS NULL)")
    long countIncompleteProfiles(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND s.profileCompleted = true")
    long countCompleteProfiles(@Param("role") UserRole role);

    @Query("SELECT COUNT(DISTINCT sa.student.id) FROM SkillAssessment sa WHERE sa.student.role = :role")
    long countAssessedStudents(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND NOT EXISTS (SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id)")
    long countStudentsMissingAcademics(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND " +
            "NOT EXISTS (SELECT 1 FROM StudentSkill ss WHERE ss.student.id = s.id) AND " +
            "NOT EXISTS (SELECT 1 FROM SkillProfile sp WHERE sp.student.id = s.id AND sp.technicalSkills IS NOT NULL AND TRIM(sp.technicalSkills) != '')")
    long countStudentsMissingSkills(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND NOT EXISTS (SELECT 1 FROM StudentProject sp WHERE sp.student.id = s.id)")
    long countStudentsMissingProjects(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND NOT EXISTS (SELECT 1 FROM Internship i WHERE i.student.id = s.id)")
    long countStudentsMissingInternships(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND EXISTS (" +
            "SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id AND (" +
            "ar.lastAcademicYearCgpa < 0.0 OR ar.lastAcademicYearCgpa > 10.0 OR " +
            "ar.lastSemesterSgpa < 0.0 OR ar.lastSemesterSgpa > 10.0 OR " +
            "ar.attendancePercentage < 0.0 OR ar.attendancePercentage > 100.0 OR " +
            "ar.activeBacklogs < 0))")
    long countStudentsInvalidAcademics(@Param("role") UserRole role);

    @Query("SELECT COUNT(s) FROM Student s WHERE s.role = :role AND (" +
            "NOT EXISTS (SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id) OR (" +
            "NOT EXISTS (SELECT 1 FROM StudentSkill ss WHERE ss.student.id = s.id) AND " +
            "NOT EXISTS (SELECT 1 FROM SkillProfile sp WHERE sp.student.id = s.id AND sp.technicalSkills IS NOT NULL AND TRIM(sp.technicalSkills) != '')))")
    long countStudentsInsufficientAssessmentData(@Param("role") UserRole role);

    @Query("SELECT s FROM Student s WHERE s.role = :role AND (" +
            "LOWER(s.fullName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "CONCAT('', s.id) LIKE CONCAT('%', :query, '%'))")
    Page<Student> searchStudents(@Param("role") UserRole role, @Param("query") String query, Pageable pageable);

    @Query("SELECT s FROM Student s WHERE s.role = :role " +
            "AND (:query IS NULL OR :query = '' OR " +
            "     LOWER(s.fullName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "     LOWER(s.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "     CONCAT('', s.id) LIKE CONCAT('%', :query, '%')) " +
            "AND (:status IS NULL OR s.status = :status) " +
            "AND (:profileCompleted IS NULL OR " +
            "     (:profileCompleted = true AND s.profileCompleted = true) OR " +
            "     (:profileCompleted = false AND (s.profileCompleted = false OR s.profileCompleted IS NULL))) " +
            "AND (:assessmentFilter IS NULL OR :assessmentFilter = '' OR " +
            "     (:assessmentFilter = 'ASSESSED' AND EXISTS (SELECT 1 FROM SkillAssessment sa WHERE sa.student.id = s.id)) OR " +
            "     (:assessmentFilter = 'NOT_ASSESSED' AND NOT EXISTS (SELECT 1 FROM SkillAssessment sa WHERE sa.student.id = s.id))) " +
            "AND (:dataQualityFilter IS NULL OR :dataQualityFilter = '' OR " +
            "     (:dataQualityFilter = 'MISSING_ACADEMICS' AND NOT EXISTS (SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id)) OR " +
            "     (:dataQualityFilter = 'MISSING_SKILLS' AND NOT EXISTS (SELECT 1 FROM StudentSkill ss WHERE ss.student.id = s.id) AND NOT EXISTS (SELECT 1 FROM SkillProfile sp WHERE sp.student.id = s.id AND sp.technicalSkills IS NOT NULL AND TRIM(sp.technicalSkills) != '')) OR " +
            "     (:dataQualityFilter = 'MISSING_PROJECTS' AND NOT EXISTS (SELECT 1 FROM StudentProject sp WHERE sp.student.id = s.id)) OR " +
            "     (:dataQualityFilter = 'MISSING_INTERNSHIPS' AND NOT EXISTS (SELECT 1 FROM Internship i WHERE i.student.id = s.id)) OR " +
            "     (:dataQualityFilter = 'MISSING_EXPERIENCE' AND NOT EXISTS (SELECT 1 FROM StudentProject sp WHERE sp.student.id = s.id) AND NOT EXISTS (SELECT 1 FROM Internship i WHERE i.student.id = s.id)) OR " +
            "     (:dataQualityFilter = 'INVALID_ACADEMICS' AND EXISTS (SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id AND (ar.lastAcademicYearCgpa < 0.0 OR ar.lastAcademicYearCgpa > 10.0 OR ar.lastSemesterSgpa < 0.0 OR ar.lastSemesterSgpa > 10.0 OR ar.attendancePercentage < 0.0 OR ar.attendancePercentage > 100.0 OR ar.activeBacklogs < 0))) OR " +
            "     (:dataQualityFilter = 'INSUFFICIENT_DATA' AND (NOT EXISTS (SELECT 1 FROM AcademicRecord ar WHERE ar.student.id = s.id) OR (NOT EXISTS (SELECT 1 FROM StudentSkill ss WHERE ss.student.id = s.id) AND NOT EXISTS (SELECT 1 FROM SkillProfile sp WHERE sp.student.id = s.id AND sp.technicalSkills IS NOT NULL AND TRIM(sp.technicalSkills) != '')))) OR " +
            "     (:dataQualityFilter = 'VERIFICATION_DISCREPANCIES' AND EXISTS (SELECT 1 FROM ExternalProfile ep WHERE ep.student.id = s.id AND (ep.ownershipStatus != 'VERIFIED' OR (ep.verifiedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount IS NOT NULL AND ep.selfReportedQuestionCount > (ep.verifiedQuestionCount * 2 + 50))))) OR " +
            "     (:dataQualityFilter = 'READINESS_HIGH' AND EXISTS (SELECT 1 FROM PerformanceSnapshot ps WHERE ps.student.id = s.id AND ps.readinessScore >= 75.0)) OR " +
            "     (:dataQualityFilter = 'READINESS_MODERATE' AND EXISTS (SELECT 1 FROM PerformanceSnapshot ps WHERE ps.student.id = s.id AND ps.readinessScore >= 50.0 AND ps.readinessScore < 75.0)) OR " +
            "     (:dataQualityFilter = 'READINESS_DEVELOPING' AND EXISTS (SELECT 1 FROM PerformanceSnapshot ps WHERE ps.student.id = s.id AND ps.readinessScore > 0.0 AND ps.readinessScore < 50.0))) " +
            "AND (:domainFilter IS NULL OR :domainFilter = '' OR EXISTS (SELECT 1 FROM StudentRecommendation sr WHERE sr.student.id = s.id AND sr.careerDomain IS NOT NULL AND (LOWER(sr.careerDomain.domainName) = LOWER(:domainFilter) OR CONCAT('', sr.careerDomain.id) = :domainFilter)))")
    Page<Student> searchStudentsWithFilters(
            @Param("role") UserRole role,
            @Param("query") String query,
            @Param("status") AccountStatus status,
            @Param("profileCompleted") Boolean profileCompleted,
            @Param("assessmentFilter") String assessmentFilter,
            @Param("dataQualityFilter") String dataQualityFilter,
            @Param("domainFilter") String domainFilter,
            Pageable pageable
    );
}

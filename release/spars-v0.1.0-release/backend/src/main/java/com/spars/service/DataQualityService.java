package com.spars.service;

import com.spars.dto.*;
import com.spars.entity.AcademicRecord;
import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.repository.*;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class DataQualityService {

    private static final Logger log = LoggerFactory.getLogger(DataQualityService.class);

    private final StudentRepository studentRepo;
    private final AcademicRecordRepository academicRepo;
    private final StudentSkillRepository studentSkillRepo;
    private final SkillProfileRepository skillProfileRepo;
    private final ExternalProfileRepository externalProfileRepo;
    private final StudentRecommendationRepository recommendationRepo;
    private final PerformanceSnapshotRepository snapshotRepo;

    public DataQualityService(
            StudentRepository studentRepo,
            AcademicRecordRepository academicRepo,
            StudentSkillRepository studentSkillRepo,
            SkillProfileRepository skillProfileRepo,
            ExternalProfileRepository externalProfileRepo,
            StudentRecommendationRepository recommendationRepo,
            PerformanceSnapshotRepository snapshotRepo
    ) {
        this.studentRepo = studentRepo;
        this.academicRepo = academicRepo;
        this.studentSkillRepo = studentSkillRepo;
        this.skillProfileRepo = skillProfileRepo;
        this.externalProfileRepo = externalProfileRepo;
        this.recommendationRepo = recommendationRepo;
        this.snapshotRepo = snapshotRepo;
    }

    @PostConstruct
    @Transactional
    public void init() {
        try {
            syncAllStudentsProfileCompleteness();
        } catch (Exception e) {
            log.warn("Non-blocking notice: Could not auto-sync profile completeness during bootstrap: {}", e.getMessage());
        }
    }

    @Transactional
    public void syncAllStudentsProfileCompleteness() {
        List<Student> students = studentRepo.findAll();
        int updated = 0;
        for (Student s : students) {
            if (s.getRole() == UserRole.STUDENT) {
                boolean wasComplete = Boolean.TRUE.equals(s.getProfileCompleted());
                boolean isComplete = isProfileComplete(s);
                if (wasComplete != isComplete) {
                    s.setProfileCompleted(isComplete);
                    studentRepo.save(s);
                    updated++;
                }
            }
        }
        if (updated > 0) {
            log.info("Synchronized profile completeness for {} student records.", updated);
        }
    }

    @Transactional
    public boolean evaluateAndSyncStudentCompleteness(Long studentId) {
        Student student = studentRepo.findById(studentId).orElse(null);
        if (student == null || student.getRole() != UserRole.STUDENT) {
            return false;
        }
        boolean isComplete = isProfileComplete(student);
        if (!Objects.equals(student.getProfileCompleted(), isComplete)) {
            student.setProfileCompleted(isComplete);
            studentRepo.save(student);
        }
        return isComplete;
    }

    @Transactional
    public boolean syncProfileCompleteness(Long studentId) {
        return evaluateAndSyncStudentCompleteness(studentId);
    }

    public boolean isProfileComplete(Student student) {
        Long studentId = student.getId();

        // 1. Required Personal Contact Information
        boolean hasContact = student.getFullName() != null && !student.getFullName().isBlank() &&
                student.getEmail() != null && !student.getEmail().isBlank() &&
                student.getPhone() != null && !student.getPhone().isBlank();
        if (!hasContact) {
            return false;
        }

        // 2. Required Academic History with valid ranges
        Optional<AcademicRecord> acOpt = academicRepo.findByStudentId(studentId);
        if (acOpt.isEmpty()) {
            return false;
        }
        AcademicRecord ac = acOpt.get();
        boolean hasValidAcademics = ac.getLastAcademicYearCgpa() != null &&
                ac.getLastAcademicYearCgpa() >= 0.0 && ac.getLastAcademicYearCgpa() <= 10.0 &&
                ac.getLastSemesterSgpa() != null &&
                ac.getLastSemesterSgpa() >= 0.0 && ac.getLastSemesterSgpa() <= 10.0 &&
                ac.getAttendancePercentage() != null &&
                ac.getAttendancePercentage() >= 0.0 && ac.getAttendancePercentage() <= 100.0 &&
                (ac.getActiveBacklogs() == null || ac.getActiveBacklogs() >= 0);
        if (!hasValidAcademics) {
            return false;
        }

        // 3. Required Technical Competency (at least 1 technical skill on file)
        long skillCount = studentSkillRepo.countByStudentId(studentId);
        boolean hasLegacySkills = skillProfileRepo.findByStudentId(studentId)
                .map(sp -> sp.getTechnicalSkills() != null && !sp.getTechnicalSkills().isBlank())
                .orElse(false);

        return (skillCount > 0 || hasLegacySkills);
    }

    @Transactional(readOnly = true)
    public DataQualityReportDto generateReport() {
        long totalStudents = studentRepo.countByRole(UserRole.STUDENT);
        long completeProfiles = studentRepo.countCompleteProfiles(UserRole.STUDENT);
        long incompleteProfiles = studentRepo.countIncompleteProfiles(UserRole.STUDENT);
        long assessedStudents = studentRepo.countAssessedStudents(UserRole.STUDENT);
        long notAssessedStudents = Math.max(0, totalStudents - assessedStudents);

        double completenessRate = totalStudents > 0 ? (double) completeProfiles / totalStudents * 100.0 : 0.0;

        long missingAcademics = studentRepo.countStudentsMissingAcademics(UserRole.STUDENT);
        long missingSkills = studentRepo.countStudentsMissingSkills(UserRole.STUDENT);
        long missingProjects = studentRepo.countStudentsMissingProjects(UserRole.STUDENT);
        long missingInternships = studentRepo.countStudentsMissingInternships(UserRole.STUDENT);
        long invalidAcademics = studentRepo.countStudentsInvalidAcademics(UserRole.STUDENT);
        long insufficientAssessmentData = studentRepo.countStudentsInsufficientAssessmentData(UserRole.STUDENT);
        long verificationDiscrepancies = externalProfileRepo.countVerificationIssues();

        List<DataQualityIssueDto> issues = new ArrayList<>();

        // Issue 1: Incomplete Profile
        issues.add(new DataQualityIssueDto(
                "incomplete-profiles",
                "Completeness",
                "Incomplete Student Profiles",
                "Profiles missing core required components (Academic performance history, technical skills, or contact phone).",
                incompleteProfiles,
                incompleteProfiles > 0 ? "MEDIUM" : "LOW",
                false,
                "INCOMPLETE"
        ));

        // Issue 2: Missing Academic Records
        issues.add(new DataQualityIssueDto(
                "missing-academics",
                "Academic",
                "Missing Academic Records",
                "Students who have not entered semester CGPA, SGPA, attendance percentage, or backlog records.",
                missingAcademics,
                missingAcademics > 0 ? "HIGH" : "LOW",
                false,
                "MISSING_ACADEMICS"
        ));

        // Issue 3: Missing Technical Skills
        issues.add(new DataQualityIssueDto(
                "missing-skills",
                "Skills",
                "Missing Technical Skills",
                "Students who have not registered any technical competencies or programming skills.",
                missingSkills,
                missingSkills > 0 ? "HIGH" : "LOW",
                false,
                "MISSING_SKILLS"
        ));

        // Issue 4: Insufficient Assessment Evidence
        issues.add(new DataQualityIssueDto(
                "insufficient-data",
                "Readiness Assessment",
                "Profiles Lacking Sufficient Assessment Data",
                "Students with under 30% profile evidence coverage where placement readiness cannot be reliably computed.",
                insufficientAssessmentData,
                insufficientAssessmentData > 0 ? "MEDIUM" : "LOW",
                false,
                "INSUFFICIENT_DATA"
        ));

        // Issue 5: Missing Real-World Projects (Optional / Enrichment)
        issues.add(new DataQualityIssueDto(
                "missing-projects",
                "Experience & Portfolio",
                "Missing Software Projects",
                "Students with zero repository builds or portfolio projects recorded. (Optional enrichment for early semesters; recommended for placements).",
                missingProjects,
                "INFO",
                true,
                "MISSING_PROJECTS"
        ));

        // Issue 6: Missing Internships (Optional / Enrichment)
        issues.add(new DataQualityIssueDto(
                "missing-internships",
                "Experience & Portfolio",
                "Missing Practical Internships",
                "Students with zero industrial internships or practical credentials recorded. (Optional enrichment).",
                missingInternships,
                "INFO",
                true,
                "MISSING_INTERNSHIPS"
        ));

        // Issue 7: Invalid Academic Values
        issues.add(new DataQualityIssueDto(
                "invalid-academics",
                "Data Integrity",
                "Out-of-Bounds Academic Records",
                "Academic values outside permissible ranges (CGPA/SGPA < 0 or > 10, Attendance < 0 or > 100%, Backlogs < 0).",
                invalidAcademics,
                invalidAcademics > 0 ? "CRITICAL" : "LOW",
                false,
                "INVALID_ACADEMICS"
        ));

        // Issue 8: External Profile Discrepancies
        issues.add(new DataQualityIssueDto(
                "verification-issues",
                "Anti-Fraud",
                "Coding Platform Discrepancies",
                "External profiles flagged with unverified handles or claimed question count discrepancies exceeding threshold.",
                verificationDiscrepancies,
                verificationDiscrepancies > 0 ? "MEDIUM" : "LOW",
                false,
                "VERIFICATION_DISCREPANCIES"
        ));

        Map<String, Long> summaryCounts = new LinkedHashMap<>();
        summaryCounts.put("totalStudents", totalStudents);
        summaryCounts.put("completeProfiles", completeProfiles);
        summaryCounts.put("incompleteProfiles", incompleteProfiles);
        summaryCounts.put("missingAcademics", missingAcademics);
        summaryCounts.put("missingSkills", missingSkills);
        summaryCounts.put("missingProjects", missingProjects);
        summaryCounts.put("missingInternships", missingInternships);
        summaryCounts.put("invalidAcademics", invalidAcademics);
        summaryCounts.put("insufficientAssessmentData", insufficientAssessmentData);
        summaryCounts.put("verificationDiscrepancies", verificationDiscrepancies);

        return new DataQualityReportDto(
                totalStudents,
                completeProfiles,
                incompleteProfiles,
                Math.round(completenessRate * 10.0) / 10.0,
                assessedStudents,
                notAssessedStudents,
                issues,
                summaryCounts
        );
    }

    @Transactional(readOnly = true)
    public List<ReadinessScoreBandDto> getReadinessDistribution() {
        List<Object[]> rows = snapshotRepo.findLatestReadinessScoresForAssessedStudents(UserRole.STUDENT);
        long totalAssessed = rows.size();

        long highCount = 0;
        long moderateCount = 0;
        long developingCount = 0;

        for (Object[] r : rows) {
            if (r.length > 1 && r[1] instanceof Number num) {
                double score = num.doubleValue();
                if (score >= 75.0) {
                    highCount++;
                } else if (score >= 50.0) {
                    moderateCount++;
                } else {
                    developingCount++;
                }
            }
        }

        List<ReadinessScoreBandDto> list = new ArrayList<>();
        list.add(new ReadinessScoreBandDto(
                "HIGH",
                "High Readiness",
                "75.0 - 100.0%",
                highCount,
                totalAssessed > 0 ? Math.round((double) highCount / totalAssessed * 1000.0) / 10.0 : 0.0
        ));
        list.add(new ReadinessScoreBandDto(
                "MODERATE",
                "Moderate Readiness",
                "50.0 - 74.9%",
                moderateCount,
                totalAssessed > 0 ? Math.round((double) moderateCount / totalAssessed * 1000.0) / 10.0 : 0.0
        ));
        list.add(new ReadinessScoreBandDto(
                "DEVELOPING",
                "Developing Readiness",
                "1.0 - 49.9%",
                developingCount,
                totalAssessed > 0 ? Math.round((double) developingCount / totalAssessed * 1000.0) / 10.0 : 0.0
        ));

        return list;
    }

    @Transactional(readOnly = true)
    public List<CareerDomainDistributionDto> getCareerDomainDistribution() {
        List<Object[]> rows = recommendationRepo.countStudentsPerCareerDomain();
        long totalStudents = studentRepo.countByRole(UserRole.STUDENT);

        List<CareerDomainDistributionDto> list = new ArrayList<>();
        for (Object[] r : rows) {
            Long domainId = (Long) r[0];
            String domainName = (String) r[1];
            long count = ((Number) r[2]).longValue();
            double pct = totalStudents > 0 ? Math.round((double) count / totalStudents * 1000.0) / 10.0 : 0.0;
            list.add(new CareerDomainDistributionDto(domainId, domainName, count, pct));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<MissingDataCategoryDto> getMissingDataCategories() {
        List<MissingDataCategoryDto> list = new ArrayList<>();
        list.add(new MissingDataCategoryDto(
                "academic",
                "Missing Academic Record",
                studentRepo.countStudentsMissingAcademics(UserRole.STUDENT),
                true,
                "MISSING_ACADEMICS"
        ));
        list.add(new MissingDataCategoryDto(
                "skills",
                "Missing Technical Skills",
                studentRepo.countStudentsMissingSkills(UserRole.STUDENT),
                true,
                "MISSING_SKILLS"
        ));
        list.add(new MissingDataCategoryDto(
                "projects",
                "Missing Projects",
                studentRepo.countStudentsMissingProjects(UserRole.STUDENT),
                false,
                "MISSING_PROJECTS"
        ));
        list.add(new MissingDataCategoryDto(
                "internships",
                "Missing Internships",
                studentRepo.countStudentsMissingInternships(UserRole.STUDENT),
                false,
                "MISSING_INTERNSHIPS"
        ));
        return list;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getEnrichedAdminDashboard() {
        long totalStudents = studentRepo.countByRole(UserRole.STUDENT);
        long activeStudents = studentRepo.countByRoleAndStatus(UserRole.STUDENT, AccountStatus.ACTIVE);
        long suspendedStudents = studentRepo.countByRoleAndStatus(UserRole.STUDENT, AccountStatus.SUSPENDED);
        long completeProfiles = studentRepo.countCompleteProfiles(UserRole.STUDENT);
        long incompleteProfiles = studentRepo.countIncompleteProfiles(UserRole.STUDENT);
        long assessedStudents = studentRepo.countAssessedStudents(UserRole.STUDENT);
        long notAssessedStudents = Math.max(0, totalStudents - assessedStudents);
        long verificationIssuesCount = externalProfileRepo.countVerificationIssues();

        double completenessRate = totalStudents > 0 ? Math.round((double) completeProfiles / totalStudents * 1000.0) / 10.0 : 0.0;

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("totalStudents", totalStudents);
        map.put("activeStudents", activeStudents);
        map.put("suspendedStudents", suspendedStudents);
        map.put("completeProfiles", completeProfiles);
        map.put("incompleteProfiles", incompleteProfiles);
        map.put("completenessRatePercentage", completenessRate);
        map.put("assessedStudents", assessedStudents);
        map.put("notAssessedStudents", notAssessedStudents);
        map.put("verificationIssuesCount", verificationIssuesCount);

        map.put("readinessScoreDistribution", getReadinessDistribution());
        map.put("careerDomainDistribution", getCareerDomainDistribution());
        map.put("missingDataCategories", getMissingDataCategories());

        Map<String, Object> dataQualityOverview = new LinkedHashMap<>();
        dataQualityOverview.put("invalidAcademicRecords", studentRepo.countStudentsInvalidAcademics(UserRole.STUDENT));
        dataQualityOverview.put("insufficientDataProfiles", studentRepo.countStudentsInsufficientAssessmentData(UserRole.STUDENT));
        dataQualityOverview.put("missingAcademicsCount", studentRepo.countStudentsMissingAcademics(UserRole.STUDENT));
        dataQualityOverview.put("missingSkillsCount", studentRepo.countStudentsMissingSkills(UserRole.STUDENT));
        map.put("dataQualityOverview", dataQualityOverview);

        return map;
    }
}

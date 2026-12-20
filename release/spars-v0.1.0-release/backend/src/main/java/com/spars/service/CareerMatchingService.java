package com.spars.service;

import com.spars.dto.CareerDomainMatchDto;
import com.spars.dto.StudentRecommendationDto;
import com.spars.entity.*;
import com.spars.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CareerMatchingService {

    private static final Logger log = LoggerFactory.getLogger(CareerMatchingService.class);
    public static final String ENGINE_VERSION = "v2.0-evidence-based";

    private final CareerDomainRepository domainRepo;
    private final CareerDomainSkillRepository domainSkillRepo;
    private final StudentSkillRepository studentSkillRepo;
    private final AcademicRecordRepository academicRepo;
    private final ExternalProfileRepository profileRepo;
    private final StudentProjectRepository projectRepo;
    private final InternshipRepository internshipRepo;
    private final CertificateRepository certificateRepo;
    private final StudentRecommendationRepository recommendationRepo;
    private final PerformanceSnapshotRepository snapshotRepo;

    public CareerMatchingService(
            CareerDomainRepository domainRepo,
            CareerDomainSkillRepository domainSkillRepo,
            StudentSkillRepository studentSkillRepo,
            AcademicRecordRepository academicRepo,
            ExternalProfileRepository profileRepo,
            StudentProjectRepository projectRepo,
            InternshipRepository internshipRepo,
            CertificateRepository certificateRepo,
            StudentRecommendationRepository recommendationRepo,
            PerformanceSnapshotRepository snapshotRepo
    ) {
        this.domainRepo = domainRepo;
        this.domainSkillRepo = domainSkillRepo;
        this.studentSkillRepo = studentSkillRepo;
        this.academicRepo = academicRepo;
        this.profileRepo = profileRepo;
        this.projectRepo = projectRepo;
        this.internshipRepo = internshipRepo;
        this.certificateRepo = certificateRepo;
        this.recommendationRepo = recommendationRepo;
        this.snapshotRepo = snapshotRepo;
    }

    public record ReadinessEvaluation(
            double readinessScore,
            double academicScore,
            double codingScore,
            double skillsScore,
            double projectsScore,
            double internshipScore,
            double dataCoverage,
            String readinessBand,
            String dataCoverageSummary,
            List<CareerDomainMatchDto> careerMatches,
            List<StudentRecommendationDto> recommendations,
            boolean isAssessed,
            String assessmentStatus,
            String readinessExplanation,
            List<String> keyStrengths,
            List<String> confirmedWeaknesses,
            List<String> missingInformation
    ) {
        public ReadinessEvaluation(
                double readinessScore,
                double academicScore,
                double codingScore,
                double skillsScore,
                double projectsScore,
                double internshipScore,
                double dataCoverage,
                String readinessBand,
                String dataCoverageSummary,
                List<CareerDomainMatchDto> careerMatches,
                List<StudentRecommendationDto> recommendations
        ) {
            this(readinessScore, academicScore, codingScore, skillsScore, projectsScore, internshipScore,
                    dataCoverage, readinessBand, dataCoverageSummary, careerMatches, recommendations,
                    readinessScore > 0.0, readinessScore > 0.0 ? "ASSESSED" : "NOT_ASSESSED",
                    "", List.of(), List.of(), List.of());
        }
    }

    @Transactional
    public ReadinessEvaluation evaluateStudent(Student student) {
        Long studentId = student.getId();

        // 1. Collect Data Sources
        Optional<AcademicRecord> academicOpt = academicRepo.findByStudentId(studentId);
        List<StudentSkill> studentSkills = studentSkillRepo.findByStudentIdWithSkillDetails(studentId);
        List<ExternalProfile> externalProfiles = profileRepo.findByStudentId(studentId);
        List<StudentProject> projects = projectRepo.findByStudentId(studentId);
        List<Internship> internships = internshipRepo.findByStudentId(studentId);

        // 2. Data Coverage Calculation (0 - 100%)
        double coverage = 0.0;
        if (academicOpt.isPresent()) coverage += 25.0;
        if (!studentSkills.isEmpty()) coverage += 25.0;
        if (!externalProfiles.isEmpty()) coverage += 20.0;
        if (!projects.isEmpty()) coverage += 15.0;
        if (!internships.isEmpty()) coverage += 15.0;
        coverage = Math.min(100.0, coverage);

        // 3. Subscore: Academic (0 - 100)
        double academicScore = 0.0;
        if (academicOpt.isPresent()) {
            AcademicRecord ac = academicOpt.get();
            double cgpa = ac.getLastAcademicYearCgpa() != null ? ac.getLastAcademicYearCgpa() : 0.0;
            double sgpa = ac.getLastSemesterSgpa() != null ? ac.getLastSemesterSgpa() : cgpa;
            double baseAcademic = ((cgpa * 0.6) + (sgpa * 0.4)) * 10.0; // scale 0-10 to 0-100

            int backlogs = ac.getActiveBacklogs() != null ? ac.getActiveBacklogs() : 0;
            double backlogPenalty = backlogs * 15.0;

            double attendance = ac.getAttendancePercentage() != null ? ac.getAttendancePercentage() : 85.0;
            double attendanceModifier = attendance < 75.0 ? -10.0 : 0.0;

            academicScore = Math.max(0.0, Math.min(100.0, baseAcademic - backlogPenalty + attendanceModifier));
        }

        // 4. Subscore: Coding Activity (0 - 100)
        double codingScore = 0.0;
        boolean hasDiscrepancy = false;
        int maxVerifiedSolved = 0;
        int maxSelfReported = 0;

        for (ExternalProfile p : externalProfiles) {
            if (p.getVerifiedQuestionCount() != null) {
                maxVerifiedSolved = Math.max(maxVerifiedSolved, p.getVerifiedQuestionCount());
            }
            if (p.getSelfReportedQuestionCount() != null) {
                maxSelfReported = Math.max(maxSelfReported, p.getSelfReportedQuestionCount());
            }
            if (p.getVerifiedQuestionCount() != null && p.getSelfReportedQuestionCount() != null) {
                if (p.getSelfReportedQuestionCount() > (p.getVerifiedQuestionCount() * 2 + 30)) {
                    hasDiscrepancy = true;
                }
            }
        }

        if (maxVerifiedSolved > 0) {
            // Verified points: 150+ questions = 100%
            codingScore = Math.min(100.0, (maxVerifiedSolved / 150.0) * 100.0);
        } else if (maxSelfReported > 0) {
            // Unverified self-reported discounted by 50%
            codingScore = Math.min(50.0, (maxSelfReported / 200.0) * 50.0);
        }

        if (hasDiscrepancy) {
            codingScore = Math.max(0.0, codingScore - 20.0); // Discrepancy penalty
        }

        // 5. Subscore: Technical Skills (0 - 100)
        double skillsScore = 0.0;
        if (!studentSkills.isEmpty()) {
            double totalSkillPts = 0.0;
            for (StudentSkill ss : studentSkills) {
                if (ss.getAssessmentStatus() == AssessmentStatus.ASSESSED && ss.getAssessmentScore() != null) {
                    totalSkillPts += ss.getAssessmentScore(); // Full weight for independently assessed
                } else {
                    double selfVal = switch (ss.getSelfReportedLevel() != null ? ss.getSelfReportedLevel() : SkillLevel.BEGINNER) {
                        case ADVANCED -> 65.0;
                        case INTERMEDIATE -> 50.0;
                        case BEGINNER -> 30.0;
                    };
                    totalSkillPts += selfVal;
                }
            }
            skillsScore = Math.min(100.0, totalSkillPts / Math.max(1, studentSkills.size()));
        }

        // 6. Subscore: Projects (0 - 100)
        double projectsScore = 0.0;
        if (!projects.isEmpty()) {
            double baseProj = Math.min(80.0, projects.size() * 30.0);
            long withUrls = projects.stream().filter(p -> p.getProjectUrl() != null && p.getProjectUrl().startsWith("https://")).count();
            double urlBonus = Math.min(20.0, withUrls * 10.0);
            projectsScore = Math.min(100.0, baseProj + urlBonus);
        }

        // 7. Subscore: Internships & Certificates (0 - 100)
        double internshipScore = 0.0;
        if (!internships.isEmpty()) {
            double baseInt = Math.min(70.0, internships.size() * 40.0);
            long withCerts = internships.stream().filter(i -> i.getCertificateStorageKey() != null && !i.getCertificateStorageKey().isBlank()).count();
            double certBonus = Math.min(30.0, withCerts * 15.0);
            internshipScore = Math.min(100.0, baseInt + certBonus);
        }

        // 8. Assessment Status & Placement-Readiness Indicator (0 - 100)
        boolean isAssessed = studentSkills.stream().anyMatch(ss -> ss.getAssessmentStatus() == AssessmentStatus.ASSESSED && ss.getAssessmentScore() != null);
        String assessmentStatus = isAssessed ? "ASSESSED" : "NOT_ASSESSED";

        double readinessScore = 0.0;
        String readinessBand;
        String readinessExplanation;

        if (!academicOpt.isPresent() || coverage < 25.0) {
            readinessBand = "NOT_ASSESSED";
            readinessExplanation = "Not Assessed — Academic records and technical evaluation are required to calculate a placement readiness score.";
        } else if (!isAssessed) {
            readinessBand = "NOT_ASSESSED";
            readinessExplanation = "Not Assessed — Complete at least one standardized skill assessment quiz in the Skilling & Coding tab to unlock your verified placement readiness score.";
        } else {
            readinessScore = (academicScore * 0.25)
                    + (codingScore * 0.25)
                    + (skillsScore * 0.25)
                    + (projectsScore * 0.15)
                    + (internshipScore * 0.10);
            readinessScore = Math.round(readinessScore * 10.0) / 10.0;

            if (readinessScore >= 75.0) {
                readinessBand = "HIGH_READINESS";
            } else if (readinessScore >= 50.0) {
                readinessBand = "MODERATE_READINESS";
            } else {
                readinessBand = "DEVELOPING_READINESS";
            }

            readinessExplanation = "Transparent multi-factor placement readiness indicator calculated from verified academic records (25%), technical assessments (25%), problem-solving activity (25%), engineering projects (15%), and industry internships (10%). Note: This is an indicator of placement preparation and skill alignment, not a guaranteed job offer or placement probability.";
        }

        String coverageSummary = String.format("Data Evidence Coverage: %.0f%% (Profile completeness).", coverage);

        // 9. Career Domain Matching
        CareerDomainMatchResult matchResult = matchCareerDomains(studentSkills);
        List<CareerDomainMatchDto> careerMatches = matchResult.matches();

        // 10. Key Strengths, Confirmed Weaknesses, and Missing Information
        List<String> keyStrengths = new ArrayList<>();
        for (StudentSkill ss : studentSkills) {
            if (ss.getAssessmentStatus() == AssessmentStatus.ASSESSED && ss.getAssessmentScore() != null && ss.getAssessmentScore() >= 70.0) {
                keyStrengths.add(ss.getSkill().getSkillName() + " (Assessed: " + Math.round(ss.getAssessmentScore()) + "%)");
            } else if (ss.getSelfReportedLevel() == SkillLevel.ADVANCED && ss.getAssessmentStatus() != AssessmentStatus.ASSESSED) {
                keyStrengths.add(ss.getSkill().getSkillName() + " (Self-Reported Advanced)");
            }
        }
        if (academicOpt.isPresent()) {
            Double cgpa = academicOpt.get().getLastAcademicYearCgpa();
            if (cgpa != null && cgpa >= 8.0) {
                keyStrengths.add("Strong Academic Standing: CGPA " + String.format("%.2f", cgpa) + " / 10.0");
            }
        }
        if (maxVerifiedSolved >= 50) {
            keyStrengths.add("Verified Coding Activity: " + maxVerifiedSolved + "+ Problems Solved");
        }
        if (!projects.isEmpty()) {
            keyStrengths.add("Engineering Builds: " + projects.size() + " Practical Project(s)");
        }
        if (!internships.isEmpty()) {
            keyStrengths.add("Industry Experience: " + internships.size() + " Verified Internship(s)");
        }

        List<String> confirmedWeaknesses = new ArrayList<>();
        for (StudentSkill ss : studentSkills) {
            if (ss.getAssessmentStatus() == AssessmentStatus.ASSESSED && ss.getAssessmentScore() != null && ss.getAssessmentScore() < 50.0) {
                confirmedWeaknesses.add(ss.getSkill().getSkillName() + " (Assessed: " + Math.round(ss.getAssessmentScore()) + "% — Below 50% Benchmark)");
            }
        }
        if (academicOpt.isPresent()) {
            Integer backlogs = academicOpt.get().getActiveBacklogs();
            if (backlogs != null && backlogs > 0) {
                confirmedWeaknesses.add("Active Academic Backlogs: " + backlogs + " subject(s) pending clearance");
            }
            Double att = academicOpt.get().getAttendancePercentage();
            if (att != null && att < 75.0) {
                confirmedWeaknesses.add("Attendance Debarment Risk: " + String.format("%.1f", att) + "% (Below mandatory 75% requirement)");
            }
        }

        List<String> missingInformation = new ArrayList<>();
        if (academicOpt.isEmpty()) {
            missingInformation.add("Academic Performance Record Not Submitted");
        }
        if (studentSkills.isEmpty()) {
            missingInformation.add("Technical Skills Not Registered in Profile");
        } else {
            long unassessedCount = studentSkills.stream().filter(ss -> ss.getAssessmentStatus() == AssessmentStatus.NOT_ASSESSED).count();
            if (unassessedCount > 0) {
                missingInformation.add(unassessedCount + " registered skill(s) pending standardized assessment");
            }
        }
        if (externalProfiles.isEmpty()) {
            missingInformation.add("No External Coding Profiles Linked (LeetCode / GitHub)");
        }
        if (projects.isEmpty()) {
            missingInformation.add("No Software Engineering Projects (Optional enrichment)");
        }
        if (internships.isEmpty()) {
            missingInformation.add("No Practical Industry Internships (Optional enrichment)");
        }

        // 11. Generate Actionable, Deduplicated Recommendations (Using in-memory domain cache to avoid redundant queries)
        List<StudentRecommendationDto> recommendations = generateRecommendations(
                student, academicOpt, studentSkills, externalProfiles, careerMatches, matchResult.domainMap(), hasDiscrepancy);

        // 12. Save Performance Snapshot
        PerformanceSnapshot snapshot = new PerformanceSnapshot();
        snapshot.setStudent(student);
        snapshot.setReadinessScore(readinessScore);
        snapshot.setAcademicScore(academicScore);
        snapshot.setCodingScore(codingScore);
        snapshot.setSkillsScore(skillsScore);
        snapshot.setProjectsScore(projectsScore);
        snapshot.setInternshipScore(internshipScore);
        snapshot.setDataCoverage(coverage);
        snapshot.setCalculationVersion(ENGINE_VERSION);
        snapshot.setCalculatedAt(LocalDateTime.now());
        snapshotRepo.save(snapshot);

        return new ReadinessEvaluation(
                readinessScore,
                academicScore,
                codingScore,
                skillsScore,
                projectsScore,
                internshipScore,
                coverage,
                readinessBand,
                coverageSummary,
                careerMatches,
                recommendations,
                isAssessed,
                assessmentStatus,
                readinessExplanation,
                keyStrengths,
                confirmedWeaknesses,
                missingInformation
        );
    }

    private record CareerDomainMatchResult(List<CareerDomainMatchDto> matches, Map<Long, CareerDomain> domainMap) {}

    private CareerDomainMatchResult matchCareerDomains(List<StudentSkill> studentSkills) {
        // Bulk fetch all active career domains and skills in a single round-trip (eliminates 1+N queries)
        List<CareerDomainSkill> allDomainSkills = domainSkillRepo.findAllActiveWithSkill();
        Map<Long, List<CareerDomainSkill>> skillsByDomainId = new LinkedHashMap<>();
        Map<Long, CareerDomain> domainMap = new LinkedHashMap<>();

        for (CareerDomainSkill cds : allDomainSkills) {
            CareerDomain cd = cds.getCareerDomain();
            if (cd != null && Boolean.TRUE.equals(cd.getActive())) {
                domainMap.putIfAbsent(cd.getId(), cd);
                skillsByDomainId.computeIfAbsent(cd.getId(), k -> new ArrayList<>()).add(cds);
            }
        }

        // Fallback if no skills are mapped yet: preserve active domain listing
        if (domainMap.isEmpty()) {
            List<CareerDomain> activeDomains = domainRepo.findByActiveTrue();
            for (CareerDomain d : activeDomains) {
                domainMap.put(d.getId(), d);
            }
        }

        List<CareerDomainMatchDto> matches = new ArrayList<>();
        Map<Long, StudentSkill> skillMap = new HashMap<>();
        for (StudentSkill ss : studentSkills) {
            skillMap.put(ss.getSkill().getId(), ss);
        }

        for (CareerDomain domain : domainMap.values()) {
            List<CareerDomainSkill> domainSkills = skillsByDomainId.getOrDefault(domain.getId(), Collections.emptyList());
            if (domainSkills.isEmpty()) continue;

            double totalWeight = 0.0;
            double earnedWeight = 0.0;
            List<String> strengths = new ArrayList<>();
            List<String> missingCore = new ArrayList<>();
            List<String> weakAreas = new ArrayList<>();

            for (CareerDomainSkill req : domainSkills) {
                double weight = req.getImportanceWeight();
                totalWeight += weight;

                StudentSkill studentHas = skillMap.get(req.getSkill().getId());
                if (studentHas == null) {
                    if (Boolean.TRUE.equals(req.getIsCoreSkill())) {
                        missingCore.add(req.getSkill().getSkillName());
                    }
                    continue;
                }

                if (studentHas.getAssessmentStatus() == AssessmentStatus.ASSESSED && studentHas.getAssessmentScore() != null) {
                    double score = studentHas.getAssessmentScore();
                    if (score >= 70.0) {
                        earnedWeight += weight;
                        strengths.add(req.getSkill().getSkillName() + " (Assessed " + Math.round(score) + "%)");
                    } else if (score >= 50.0) {
                        earnedWeight += weight * 0.7;
                    } else {
                        earnedWeight += weight * 0.3;
                        weakAreas.add(req.getSkill().getSkillName() + " (Assessed " + Math.round(score) + "%)");
                        if (Boolean.TRUE.equals(req.getIsCoreSkill())) {
                            missingCore.add(req.getSkill().getSkillName());
                        }
                    }
                } else {
                    // Self reported
                    double selfMultiplier = switch (studentHas.getSelfReportedLevel() != null ? studentHas.getSelfReportedLevel() : SkillLevel.BEGINNER) {
                        case ADVANCED -> 0.75;
                        case INTERMEDIATE -> 0.55;
                        case BEGINNER -> 0.30;
                    };
                    earnedWeight += weight * selfMultiplier;
                    if (studentHas.getSelfReportedLevel() == SkillLevel.ADVANCED) {
                        strengths.add(req.getSkill().getSkillName() + " (Self-Reported ADVANCED)");
                    }
                }
            }

            double matchPct = totalWeight > 0 ? Math.round((earnedWeight / totalWeight * 100.0) * 10.0) / 10.0 : 0.0;
            String matchReason;
            if (matchPct >= 70.0) {
                matchReason = "Strong alignment: Verified proficiency demonstrated in " + (!strengths.isEmpty() ? String.join(", ", strengths) : "domain requirements") + ".";
            } else if (matchPct >= 40.0) {
                matchReason = "Moderate alignment: " + (!strengths.isEmpty() ? "Strengths in " + String.join(", ", strengths) + ". " : "") +
                        (!missingCore.isEmpty() ? "Prerequisites needed: " + String.join(", ", missingCore) + "." : "");
            } else {
                matchReason = "Developing alignment: Missing core technical requirements (" + (!missingCore.isEmpty() ? String.join(", ", missingCore) : "foundational skills") + ").";
            }

            matches.add(new CareerDomainMatchDto(
                    domain.getId(),
                    domain.getDomainName(),
                    domain.getDescription(),
                    matchPct,
                    strengths,
                    missingCore,
                    weakAreas,
                    matchReason
            ));
        }

        matches.sort((a, b) -> Double.compare(b.matchPercentage(), a.matchPercentage()));
        return new CareerDomainMatchResult(matches, domainMap);
    }

    private List<StudentRecommendationDto> generateRecommendations(
            Student student,
            Optional<AcademicRecord> academicOpt,
            List<StudentSkill> studentSkills,
            List<ExternalProfile> externalProfiles,
            List<CareerDomainMatchDto> careerMatches,
            Map<Long, CareerDomain> domainMap,
            boolean hasDiscrepancy
    ) {
        // Clear active recommendations for this student and replace with newly calculated active recommendations
        recommendationRepo.deleteByStudentId(student.getId());

        List<StudentRecommendation> newRecs = new ArrayList<>();

        // 1. Anti-Fraud Discrepancy warning
        if (hasDiscrepancy) {
            newRecs.add(new StudentRecommendation(
                    student,
                    null,
                    RecommendationType.ACTION,
                    "Re-verify Coding Statistics",
                    "A notable statistical discrepancy was detected between your self-reported question count and independently verified external counts. Update your profiles or re-verify to restore full placement readiness weighting.",
                    RecommendationPriority.HIGH,
                    ENGINE_VERSION
            ));
        }

        // 2. Career Match Recommendation
        if (!careerMatches.isEmpty()) {
            CareerDomainMatchDto top = careerMatches.get(0);
            if (top.matchPercentage() >= 60.0) {
                CareerDomain domain = domainMap.getOrDefault(top.domainId(), domainRepo.findById(top.domainId()).orElse(null));
                newRecs.add(new StudentRecommendation(
                        student,
                        domain,
                        RecommendationType.CAREER_MATCH,
                        "Top Career Alignment: " + top.domainName() + " (" + top.matchPercentage() + "% Match)",
                        "Your verified skills and academic profile strongly align with role expectations for " + top.domainName() + ".",
                        RecommendationPriority.HIGH,
                        ENGINE_VERSION
                ));
            }
        }

        // 3. Core Missing Skill Gaps
        for (CareerDomainMatchDto m : careerMatches) {
            if (!m.missingCoreSkills().isEmpty()) {
                CareerDomain domain = domainMap.getOrDefault(m.domainId(), domainRepo.findById(m.domainId()).orElse(null));
                String missingList = String.join(", ", m.missingCoreSkills());
                newRecs.add(new StudentRecommendation(
                        student,
                        domain,
                        RecommendationType.SKILL_GAP,
                        "Core Skill Gap in " + m.domainName() + ": " + missingList,
                        "To qualify for " + m.domainName() + " roles, you must demonstrate proficiency in: " + missingList + ". Take the SPARS skill assessment to verify your level.",
                        RecommendationPriority.HIGH,
                        ENGINE_VERSION
                ));
                break; // One top domain gap is sufficient for focused roadmap
            }
        }

        // 4. Assessment recommendation for unassessed self-reported skills
        for (StudentSkill ss : studentSkills) {
            if (ss.getAssessmentStatus() == AssessmentStatus.NOT_ASSESSED) {
                newRecs.add(new StudentRecommendation(
                        student,
                        null,
                        RecommendationType.ACTION,
                        "Verify Self-Reported Skill: " + ss.getSkill().getSkillName(),
                        "You self-reported proficiency in " + ss.getSkill().getSkillName() + " as " + ss.getSelfReportedLevel() + ". Take the built-in assessment to transform this into an independently verified credential.",
                        RecommendationPriority.MEDIUM,
                        ENGINE_VERSION
                ));
                break; // One at a time
            }
        }

        // 5. External Profile verification recommendation
        boolean hasUnverifiedProfile = externalProfiles.stream().anyMatch(p -> p.getOwnershipStatus() == OwnershipStatus.UNVERIFIED);
        if (hasUnverifiedProfile) {
            newRecs.add(new StudentRecommendation(
                    student,
                    null,
                    RecommendationType.ACTION,
                    "Verify External Profile Ownership",
                    "Add your SPARS challenge token (spars-verify-" + student.getPublicId() + ") to your public GitHub or LeetCode bio, then click 'Verify' to establish full ownership.",
                    RecommendationPriority.MEDIUM,
                    ENGINE_VERSION
            ));
        }

        // 6. Academic Alert
        if (academicOpt.isPresent() && academicOpt.get().getActiveBacklogs() != null && academicOpt.get().getActiveBacklogs() > 0) {
            newRecs.add(new StudentRecommendation(
                    student,
                    null,
                    RecommendationType.ACTION,
                    "Resolve Active Backlogs (" + academicOpt.get().getActiveBacklogs() + " Pending)",
                    "Academic backlogs heavily lower corporate recruitment eligibility filters. Prioritize clearing pending subjects.",
                    RecommendationPriority.HIGH,
                    ENGINE_VERSION
            ));
        }

        List<StudentRecommendation> saved = recommendationRepo.saveAll(newRecs);
        return saved.stream()
                .map(r -> new StudentRecommendationDto(
                        r.getId(),
                        r.getCareerDomain() != null ? r.getCareerDomain().getId() : null,
                        r.getCareerDomain() != null ? r.getCareerDomain().getDomainName() : "General",
                        r.getRecommendationType(),
                        r.getTitle(),
                        r.getReason(),
                        r.getPriority(),
                        r.getStatus(),
                        r.getCreatedAt()
                ))
                .toList();
    }
}

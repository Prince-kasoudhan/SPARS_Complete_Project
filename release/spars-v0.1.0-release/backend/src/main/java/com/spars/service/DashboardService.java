package com.spars.service;

import com.spars.dto.*;
import com.spars.entity.Student;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class DashboardService {

    private final StudentService studentService;
    private final AcademicRecordService academicRecordService;
    private final SkillProfileService skillProfileService;
    private final StudentProjectService studentProjectService;
    private final InternshipService internshipService;
    private final MlServiceClient mlServiceClient;
    private final CareerMatchingService careerMatchingService;
    private final StudentSkillService studentSkillService;
    private final ExternalProfileService externalProfileService;

    public DashboardService(
            StudentService studentService,
            AcademicRecordService academicRecordService,
            SkillProfileService skillProfileService,
            StudentProjectService studentProjectService,
            InternshipService internshipService,
            MlServiceClient mlServiceClient,
            CareerMatchingService careerMatchingService,
            StudentSkillService studentSkillService,
            ExternalProfileService externalProfileService
    ) {
        this.studentService = studentService;
        this.academicRecordService = academicRecordService;
        this.skillProfileService = skillProfileService;
        this.studentProjectService = studentProjectService;
        this.internshipService = internshipService;
        this.mlServiceClient = mlServiceClient;
        this.careerMatchingService = careerMatchingService;
        this.studentSkillService = studentSkillService;
        this.externalProfileService = externalProfileService;
    }

    public DashboardResponse getDashboard(Long studentId) {
        Student student = studentService.findById(studentId);
        AcademicRecordDto academic = academicRecordService.getByStudentId(studentId);
        SkillProfileDto skills = skillProfileService.getByStudentId(studentId);
        List<StudentProjectDto> projects = studentProjectService.listByStudentId(studentId);
        List<InternshipDto> internships = internshipService.listByStudentId(studentId);

        // Fetch evidence-based skills & external profiles
        List<StudentSkillDto> skillsList = studentSkillService.listStudentSkills(studentId);
        List<ExternalProfileDto> externalProfiles = externalProfileService.listByStudentId(studentId);

        // Run Rule-Based Placement Readiness & Career Matching Engine
        CareerMatchingService.ReadinessEvaluation evaluation = careerMatchingService.evaluateStudent(student);

        // Run ML service client fallback/analysis
        MlAnalysisRequest analysisRequest = buildAnalysisRequest(academic, skills, projects, internships);
        MlAnalysisResponse analysis = mlServiceClient.analyzeStudent(analysisRequest);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("cgpa", academic.lastAcademicYearCgpa() != null ? academic.lastAcademicYearCgpa() : 0.0);
        metrics.put("sgpa", academic.lastSemesterSgpa() != null ? academic.lastSemesterSgpa() : 0.0);
        metrics.put("attendancePercentage", academic.attendancePercentage() != null ? academic.attendancePercentage() : 85.0);
        metrics.put("collegeEmail", academic.collegeEmail() != null ? academic.collegeEmail() : student.getEmail());
        metrics.put("isLateralStudent", Boolean.TRUE.equals(academic.isLateralStudent()));
        metrics.put("diplomaBranch", academic.diplomaBranch() != null ? academic.diplomaBranch() : "");
        metrics.put("activeBacklogs", academic.activeBacklogs() != null ? academic.activeBacklogs() : 0);
        metrics.put("leetcodeSolved", skills.leetCodeQuestionsSolved() != null ? skills.leetCodeQuestionsSolved() : 0);
        metrics.put("skillLevel", skills.skillLevel() != null ? skills.skillLevel().name() : "BEGINNER");
        metrics.put("projectCount", projects.size());
        metrics.put("internshipCount", internships.size());

        // Placement-Readiness & Anti-Fraud Indicators
        metrics.put("isAssessed", evaluation.isAssessed());
        metrics.put("assessmentStatus", evaluation.assessmentStatus());
        metrics.put("readinessScore", evaluation.readinessScore());
        metrics.put("readinessBand", evaluation.readinessBand());
        metrics.put("readinessExplanation", evaluation.readinessExplanation());
        metrics.put("dataCoverage", evaluation.dataCoverage());
        metrics.put("dataCoverageSummary", evaluation.dataCoverageSummary());
        metrics.put("academicScore", evaluation.academicScore());
        metrics.put("codingScore", evaluation.codingScore());
        metrics.put("skillsScore", evaluation.skillsScore());
        metrics.put("projectsScore", evaluation.projectsScore());
        metrics.put("internshipScore", evaluation.internshipScore());
        metrics.put("keyStrengths", evaluation.keyStrengths());
        metrics.put("confirmedWeaknesses", evaluation.confirmedWeaknesses());
        metrics.put("missingInformation", evaluation.missingInformation());

        boolean hasDiscrepancy = externalProfiles.stream().anyMatch(ExternalProfileDto::hasDiscrepancy);
        metrics.put("hasDiscrepancy", hasDiscrepancy);

        Map<String, Object> readinessDetails = new LinkedHashMap<>();
        readinessDetails.put("isAssessed", evaluation.isAssessed());
        readinessDetails.put("assessmentStatus", evaluation.assessmentStatus());
        readinessDetails.put("readinessScore", evaluation.readinessScore());
        readinessDetails.put("readinessBand", evaluation.readinessBand());
        readinessDetails.put("readinessExplanation", evaluation.readinessExplanation());
        readinessDetails.put("dataCoverage", evaluation.dataCoverage());
        readinessDetails.put("dataCoverageSummary", evaluation.dataCoverageSummary());
        readinessDetails.put("academicScore", evaluation.academicScore());
        readinessDetails.put("codingScore", evaluation.codingScore());
        readinessDetails.put("skillsScore", evaluation.skillsScore());
        readinessDetails.put("projectsScore", evaluation.projectsScore());
        readinessDetails.put("internshipScore", evaluation.internshipScore());
        readinessDetails.put("keyStrengths", evaluation.keyStrengths());
        readinessDetails.put("confirmedWeaknesses", evaluation.confirmedWeaknesses());
        readinessDetails.put("missingInformation", evaluation.missingInformation());
        readinessDetails.put("engineVersion", CareerMatchingService.ENGINE_VERSION);

        return new DashboardResponse(
                student,
                academic,
                skills,
                projects,
                internships,
                metrics,
                analysis,
                skillsList,
                externalProfiles,
                evaluation.careerMatches(),
                evaluation.recommendations(),
                readinessDetails
        );
    }

    public MlAnalysisResponse runAnalysis(Long studentId) {
        studentService.findById(studentId); // ensure student exists
        AcademicRecordDto academic = academicRecordService.getByStudentId(studentId);
        SkillProfileDto skills = skillProfileService.getByStudentId(studentId);
        List<StudentProjectDto> projects = studentProjectService.listByStudentId(studentId);
        List<InternshipDto> internships = internshipService.listByStudentId(studentId);

        MlAnalysisRequest request = buildAnalysisRequest(academic, skills, projects, internships);
        return mlServiceClient.analyzeStudent(request);
    }

    public List<String> getRecommendations(Long studentId) {
        Student student = studentService.findById(studentId);
        CareerMatchingService.ReadinessEvaluation eval = careerMatchingService.evaluateStudent(student);
        List<String> list = new ArrayList<>();
        for (StudentRecommendationDto rec : eval.recommendations()) {
            list.add(rec.title() + ": " + rec.reason());
        }
        if (list.isEmpty()) {
            list = runAnalysis(studentId).recommendations();
        }
        return list;
    }

    private MlAnalysisRequest buildAnalysisRequest(
            AcademicRecordDto academic,
            SkillProfileDto skills,
            List<StudentProjectDto> projects,
            List<InternshipDto> internships
    ) {
        List<String> skillList = new ArrayList<>();
        if (skills.technicalSkills() != null && !skills.technicalSkills().isBlank()) {
            for (String s : skills.technicalSkills().split("[,;]")) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    skillList.add(trimmed);
                }
            }
        }

        return new MlAnalysisRequest(
                academic.lastSemesterSgpa(),
                academic.lastAcademicYearCgpa(),
                academic.attendancePercentage() != null ? academic.attendancePercentage() : 85.0,
                academic.activeBacklogs(),
                skills.leetCodeQuestionsSolved(),
                skillList,
                projects.size(),
                internships.size()
        );
    }
}

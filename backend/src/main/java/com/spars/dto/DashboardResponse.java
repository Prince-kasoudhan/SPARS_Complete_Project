package com.spars.dto;

import com.spars.entity.Student;
import java.util.List;
import java.util.Map;

public record DashboardResponse(
        Student student,
        AcademicRecordDto academicRecord,
        SkillProfileDto skillProfile,
        List<StudentProjectDto> projects,
        List<InternshipDto> internships,
        Map<String, Object> metrics,
        MlAnalysisResponse analysis,
        List<StudentSkillDto> skillsList,
        List<ExternalProfileDto> externalProfiles,
        List<CareerDomainMatchDto> careerMatches,
        List<StudentRecommendationDto> actionableRoadmap,
        Map<String, Object> readinessDetails
) {
    public DashboardResponse(
            Student student,
            AcademicRecordDto academicRecord,
            SkillProfileDto skillProfile,
            List<StudentProjectDto> projects,
            List<InternshipDto> internships,
            Map<String, Object> metrics,
            MlAnalysisResponse analysis
    ) {
        this(student, academicRecord, skillProfile, projects, internships, metrics, analysis,
                List.of(), List.of(), List.of(), List.of(), Map.of());
    }
}

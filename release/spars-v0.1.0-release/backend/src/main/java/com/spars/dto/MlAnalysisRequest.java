package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record MlAnalysisRequest(
        @JsonProperty("last_semester_sgpa")
        Double lastSemesterSgpa,

        @JsonProperty("last_academic_year_cgpa")
        Double lastAcademicYearCgpa,

        @JsonProperty("attendance_percentage")
        Double attendancePercentage,

        @JsonProperty("active_backlogs")
        Integer activeBacklogs,

        @JsonProperty("leetcode_questions_solved")
        Integer leetcodeQuestionsSolved,

        @JsonProperty("technical_skills")
        List<String> technicalSkills,

        @JsonProperty("project_count")
        Integer projectCount,

        @JsonProperty("internship_count")
        Integer internshipCount
) {
    @JsonCreator
    public MlAnalysisRequest(
            @JsonProperty("last_semester_sgpa") Double lastSemesterSgpa,
            @JsonProperty("last_academic_year_cgpa") Double lastAcademicYearCgpa,
            @JsonProperty("attendance_percentage") Double attendancePercentage,
            @JsonProperty("active_backlogs") Integer activeBacklogs,
            @JsonProperty("leetcode_questions_solved") Integer leetcodeQuestionsSolved,
            @JsonProperty("technical_skills") List<String> technicalSkills,
            @JsonProperty("project_count") Integer projectCount,
            @JsonProperty("internship_count") Integer internshipCount
    ) {
        this.lastSemesterSgpa = lastSemesterSgpa;
        this.lastAcademicYearCgpa = lastAcademicYearCgpa;
        this.attendancePercentage = attendancePercentage != null ? attendancePercentage : 85.0;
        this.activeBacklogs = activeBacklogs;
        this.leetcodeQuestionsSolved = leetcodeQuestionsSolved;
        this.technicalSkills = technicalSkills;
        this.projectCount = projectCount;
        this.internshipCount = internshipCount;
    }

    public MlAnalysisRequest(
            Double lastSemesterSgpa,
            Double lastAcademicYearCgpa,
            Integer activeBacklogs,
            Integer leetcodeQuestionsSolved,
            List<String> technicalSkills,
            Integer projectCount,
            Integer internshipCount
    ) {
        this(lastSemesterSgpa, lastAcademicYearCgpa, 85.0, activeBacklogs, leetcodeQuestionsSolved, technicalSkills, projectCount, internshipCount);
    }
}

package com.spars.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record AcademicRecordDto(
        Long id,

        @Email(message = "College email must be a valid email format")
        @Size(max = 190, message = "College email must not exceed 190 characters")
        String collegeEmail,

        Boolean isLateralStudent,

        Boolean class12Completed,

        @DecimalMin(value = "0.0", message = "Class 12 percentage cannot be negative")
        @DecimalMax(value = "100.0", message = "Class 12 percentage cannot exceed 100")
        Double class12Percentage,

        @Size(max = 50, message = "Class 12 stream must not exceed 50 characters")
        String class12Stream,

        Boolean diplomaCompleted,

        @Size(max = 120, message = "Diploma course must not exceed 120 characters")
        String diplomaCourse,

        @Size(max = 120, message = "Diploma branch must not exceed 120 characters")
        String diplomaBranch,

        @DecimalMin(value = "0.0", message = "SGPA cannot be negative")
        @DecimalMax(value = "10.0", message = "SGPA cannot exceed 10.0")
        Double lastSemesterSgpa,

        @DecimalMin(value = "0.0", message = "CGPA cannot be negative")
        @DecimalMax(value = "10.0", message = "CGPA cannot exceed 10.0")
        Double lastAcademicYearCgpa,

        @DecimalMin(value = "0.0", message = "Attendance percentage cannot be negative")
        @DecimalMax(value = "100.0", message = "Attendance percentage cannot exceed 100")
        Double attendancePercentage,

        @Min(value = 0, message = "Active backlogs cannot be negative")
        Integer activeBacklogs
) {

    @JsonCreator
    public AcademicRecordDto(
            @JsonProperty("id") Long id,
            @JsonProperty("collegeEmail") String collegeEmail,
            @JsonProperty("isLateralStudent") Boolean isLateralStudent,
            @JsonProperty("class12Completed") Boolean class12Completed,
            @JsonProperty("class12Percentage") Double class12Percentage,
            @JsonProperty("class12Stream") String class12Stream,
            @JsonProperty("diplomaCompleted") Boolean diplomaCompleted,
            @JsonProperty("diplomaCourse") String diplomaCourse,
            @JsonProperty("diplomaBranch") String diplomaBranch,
            @JsonProperty("lastSemesterSgpa") Double lastSemesterSgpa,
            @JsonProperty("lastAcademicYearCgpa") Double lastAcademicYearCgpa,
            @JsonProperty("attendancePercentage") Double attendancePercentage,
            @JsonProperty("activeBacklogs") Integer activeBacklogs,
            // Flexible aliases accepted from UI / APIs
            @JsonProperty("sgpa") Double sgpa,
            @JsonProperty("cgpa") Double cgpa,
            @JsonProperty("attendance") Double attendance
    ) {
        this(
                id,
                collegeEmail,
                isLateralStudent != null ? isLateralStudent : Boolean.TRUE.equals(diplomaCompleted),
                class12Completed != null ? class12Completed : true,
                class12Percentage != null ? class12Percentage : 0.0,
                class12Stream,
                diplomaCompleted != null ? diplomaCompleted : (isLateralStudent != null && isLateralStudent),
                diplomaCourse != null ? diplomaCourse : diplomaBranch,
                diplomaBranch != null ? diplomaBranch : diplomaCourse,
                lastSemesterSgpa != null ? lastSemesterSgpa : (sgpa != null ? sgpa : 0.0),
                lastAcademicYearCgpa != null ? lastAcademicYearCgpa : (cgpa != null ? cgpa : 0.0),
                attendancePercentage != null ? attendancePercentage : (attendance != null ? attendance : 85.0),
                activeBacklogs != null ? activeBacklogs : 0
        );
    }

    // Overloaded 9-arg constructor for existing test backward compatibility
    public AcademicRecordDto(
            Long id,
            Boolean class12Completed,
            Double class12Percentage,
            String class12Stream,
            Boolean diplomaCompleted,
            String diplomaCourse,
            Double lastSemesterSgpa,
            Double lastAcademicYearCgpa,
            Integer activeBacklogs
    ) {
        this(
                id,
                null,
                Boolean.TRUE.equals(diplomaCompleted),
                class12Completed,
                class12Percentage,
                class12Stream,
                diplomaCompleted,
                diplomaCourse,
                diplomaCourse,
                lastSemesterSgpa,
                lastAcademicYearCgpa,
                85.0,
                activeBacklogs
        );
    }

    // Convenience property getters
    public Double getSgpa() { return lastSemesterSgpa; }
    public Double getCgpa() { return lastAcademicYearCgpa; }
    public Double getAttendance() { return attendancePercentage; }
}

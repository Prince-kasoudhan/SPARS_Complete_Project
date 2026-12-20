package com.spars.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "performance_snapshots",
        indexes = {
                @Index(name = "idx_snapshot_student", columnList = "student_id"),
                @Index(name = "idx_snapshot_time", columnList = "calculated_at"),
                @Index(name = "idx_snapshot_student_score", columnList = "student_id, readiness_score"),
                @Index(name = "idx_snapshot_student_time", columnList = "student_id, calculated_at")
        }
)
public class PerformanceSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private Student student;

    @Column(name = "readiness_score", columnDefinition = "DECIMAL(5,2)")
    private Double readinessScore;

    @Column(name = "academic_score", columnDefinition = "DECIMAL(5,2)")
    private Double academicScore;

    @Column(name = "coding_score", columnDefinition = "DECIMAL(5,2)")
    private Double codingScore;

    @Column(name = "skills_score", columnDefinition = "DECIMAL(5,2)")
    private Double skillsScore;

    @Column(name = "projects_score", columnDefinition = "DECIMAL(5,2)")
    private Double projectsScore;

    @Column(name = "internship_score", columnDefinition = "DECIMAL(5,2)")
    private Double internshipScore;

    @Column(name = "data_coverage", nullable = false, columnDefinition = "DECIMAL(5,2)")
    private Double dataCoverage;

    @Column(nullable = false, length = 30)
    private String calculationVersion = "v2.0-evidence-based";

    @Column(nullable = false)
    private LocalDateTime calculatedAt = LocalDateTime.now();

    public PerformanceSnapshot() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public Double getReadinessScore() { return readinessScore; }
    public void setReadinessScore(Double readinessScore) { this.readinessScore = readinessScore; }

    public Double getAcademicScore() { return academicScore; }
    public void setAcademicScore(Double academicScore) { this.academicScore = academicScore; }

    public Double getCodingScore() { return codingScore; }
    public void setCodingScore(Double codingScore) { this.codingScore = codingScore; }

    public Double getSkillsScore() { return skillsScore; }
    public void setSkillsScore(Double skillsScore) { this.skillsScore = skillsScore; }

    public Double getProjectsScore() { return projectsScore; }
    public void setProjectsScore(Double projectsScore) { this.projectsScore = projectsScore; }

    public Double getInternshipScore() { return internshipScore; }
    public void setInternshipScore(Double internshipScore) { this.internshipScore = internshipScore; }

    public Double getDataCoverage() { return dataCoverage; }
    public void setDataCoverage(Double dataCoverage) { this.dataCoverage = dataCoverage; }

    public String getCalculationVersion() { return calculationVersion; }
    public void setCalculationVersion(String calculationVersion) { this.calculationVersion = calculationVersion; }

    public LocalDateTime getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(LocalDateTime calculatedAt) { this.calculatedAt = calculatedAt; }
}

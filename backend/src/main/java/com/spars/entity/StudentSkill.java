package com.spars.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "student_skills",
        uniqueConstraints = @UniqueConstraint(name = "uk_student_skill", columnNames = {"student_id", "skill_id"})
)
public class StudentSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private Student student;

    @ManyToOne(optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SkillLevel selfReportedLevel = SkillLevel.BEGINNER;

    @Column(name = "assessment_score", columnDefinition = "DECIMAL(5,2)")
    private Double assessmentScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AssessmentStatus assessmentStatus = AssessmentStatus.NOT_ASSESSED;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column
    private LocalDateTime updatedAt = LocalDateTime.now();

    public StudentSkill() {}

    public StudentSkill(Student student, Skill skill, SkillLevel selfReportedLevel) {
        this.student = student;
        this.skill = skill;
        this.selfReportedLevel = selfReportedLevel;
        this.assessmentStatus = AssessmentStatus.NOT_ASSESSED;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public SkillLevel getSelfReportedLevel() { return selfReportedLevel; }
    public void setSelfReportedLevel(SkillLevel selfReportedLevel) { this.selfReportedLevel = selfReportedLevel; }

    public Double getAssessmentScore() { return assessmentScore; }
    public void setAssessmentScore(Double assessmentScore) { this.assessmentScore = assessmentScore; }

    public AssessmentStatus getAssessmentStatus() { return assessmentStatus; }
    public void setAssessmentStatus(AssessmentStatus assessmentStatus) { this.assessmentStatus = assessmentStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

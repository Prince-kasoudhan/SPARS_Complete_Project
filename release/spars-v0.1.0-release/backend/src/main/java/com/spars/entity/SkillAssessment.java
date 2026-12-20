package com.spars.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "skill_assessments", indexes = {
        @Index(name = "idx_assessment_student", columnList = "student_id"),
        @Index(name = "idx_assessment_skill", columnList = "skill_id"),
        @Index(name = "idx_assessment_student_time", columnList = "student_id, assessed_at")
})
public class SkillAssessment {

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
    @Column(nullable = false, length = 30)
    private AssessmentType assessmentType = AssessmentType.QUIZ;

    @Column(nullable = false, columnDefinition = "DECIMAL(5,2)")
    private Double score;

    @Column(nullable = false, columnDefinition = "DECIMAL(5,2)")
    private Double maxScore;

    @Column(nullable = false)
    private LocalDateTime assessedAt = LocalDateTime.now();

    @Column(length = 30)
    private String assessmentVersion = "v1.0";

    public SkillAssessment() {}

    public SkillAssessment(Student student, Skill skill, AssessmentType assessmentType, Double score, Double maxScore, String assessmentVersion) {
        this.student = student;
        this.skill = skill;
        this.assessmentType = assessmentType;
        this.score = score;
        this.maxScore = maxScore;
        this.assessedAt = LocalDateTime.now();
        this.assessmentVersion = assessmentVersion;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public AssessmentType getAssessmentType() { return assessmentType; }
    public void setAssessmentType(AssessmentType assessmentType) { this.assessmentType = assessmentType; }

    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }

    public Double getMaxScore() { return maxScore; }
    public void setMaxScore(Double maxScore) { this.maxScore = maxScore; }

    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }

    public String getAssessmentVersion() { return assessmentVersion; }
    public void setAssessmentVersion(String assessmentVersion) { this.assessmentVersion = assessmentVersion; }
}

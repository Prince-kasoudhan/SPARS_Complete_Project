package com.spars.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "career_domain_skills",
        uniqueConstraints = @UniqueConstraint(name = "uk_domain_skill", columnNames = {"career_domain_id", "skill_id"}),
        indexes = @Index(name = "idx_cds_skill", columnList = "skill_id")
)
public class CareerDomainSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "career_domain_id", nullable = false)
    private CareerDomain careerDomain;

    @ManyToOne(optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SkillLevel requiredLevel = SkillLevel.INTERMEDIATE;

    @Column(name = "importance_weight", nullable = false, columnDefinition = "DECIMAL(4,2)")
    private Double importanceWeight = 1.0;

    @Column(nullable = false)
    private Boolean isCoreSkill = true;

    public CareerDomainSkill() {}

    public CareerDomainSkill(CareerDomain careerDomain, Skill skill, SkillLevel requiredLevel, Double importanceWeight, Boolean isCoreSkill) {
        this.careerDomain = careerDomain;
        this.skill = skill;
        this.requiredLevel = requiredLevel;
        this.importanceWeight = importanceWeight;
        this.isCoreSkill = isCoreSkill;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CareerDomain getCareerDomain() { return careerDomain; }
    public void setCareerDomain(CareerDomain careerDomain) { this.careerDomain = careerDomain; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }

    public SkillLevel getRequiredLevel() { return requiredLevel; }
    public void setRequiredLevel(SkillLevel requiredLevel) { this.requiredLevel = requiredLevel; }

    public Double getImportanceWeight() { return importanceWeight; }
    public void setImportanceWeight(Double importanceWeight) { this.importanceWeight = importanceWeight; }

    public Boolean getIsCoreSkill() { return isCoreSkill; }
    public void setIsCoreSkill(Boolean isCoreSkill) { this.isCoreSkill = isCoreSkill; }
}

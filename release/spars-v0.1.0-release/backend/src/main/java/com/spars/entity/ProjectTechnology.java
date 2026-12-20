package com.spars.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "project_technologies",
        uniqueConstraints = @UniqueConstraint(name = "uk_project_technology", columnNames = {"project_id", "skill_id"})
)
public class ProjectTechnology {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private StudentProject project;

    @ManyToOne(optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    public ProjectTechnology() {}

    public ProjectTechnology(StudentProject project, Skill skill) {
        this.project = project;
        this.skill = skill;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public StudentProject getProject() { return project; }
    public void setProject(StudentProject project) { this.project = project; }

    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }
}

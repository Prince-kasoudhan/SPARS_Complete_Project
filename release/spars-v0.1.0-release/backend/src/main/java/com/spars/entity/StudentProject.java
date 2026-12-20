package com.spars.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "student_projects", indexes = {
        @Index(name = "idx_project_student", columnList = "student_id")
})
public class StudentProject {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(optional=false) @JoinColumn(name="student_id",nullable=false) @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE) private Student student;
  @Column(name="project_name",nullable=false,length=150) private String projectName;
  @Column(name="technologies_used",nullable=false,length=500) private String technologiesUsed;
  @Column(length=2000) private String description; @Column(name="project_url",length=500) private String projectUrl;
  @Column(name="created_at",nullable=false, updatable=false) private java.time.LocalDateTime createdAt = java.time.LocalDateTime.now();
  @Column(name="updated_at") private java.time.LocalDateTime updatedAt = java.time.LocalDateTime.now();
  public Long getId(){return id;} public Student getStudent(){return student;} public void setStudent(Student v){student=v;}
  public String getProjectName(){return projectName;} public void setProjectName(String v){projectName=v;}
  public String getTechnologiesUsed(){return technologiesUsed;} public void setTechnologiesUsed(String v){technologiesUsed=v;}
  public String getDescription(){return description;} public void setDescription(String v){description=v;}
  public String getProjectUrl(){return projectUrl;} public void setProjectUrl(String v){projectUrl=v;}
  public java.time.LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(java.time.LocalDateTime v){createdAt=v;}
  public java.time.LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(java.time.LocalDateTime v){updatedAt=v;}
}

package com.spars.entity;
import jakarta.persistence.*;
@Entity
@Table(name = "internships", indexes = {
        @Index(name = "idx_internship_student", columnList = "student_id")
})
public class Internship {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(optional=false) @JoinColumn(name="student_id",nullable=false) @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE) private Student student;
  @Column(name="internship_name",nullable=false,length=120) private String internshipName;
  @Column(name="organization_name",length=150) private String organizationName;
  @Enumerated(EnumType.STRING) @Column(name="internship_type",nullable=false) private InternshipType internshipType = InternshipType.VIRTUAL;
  @Column(name="start_date") private java.time.LocalDate startDate;
  @Column(name="end_date") private java.time.LocalDate endDate;
  @Column(name="certificate_storage_key",length=500) private String certificateStorageKey;
  @Column(name="created_at",nullable=false, updatable=false) private java.time.LocalDateTime createdAt = java.time.LocalDateTime.now();
  @Column(name="updated_at") private java.time.LocalDateTime updatedAt = java.time.LocalDateTime.now();
  public enum InternshipType { VIRTUAL, PHYSICAL }
  public Long getId(){return id;} public Student getStudent(){return student;} public void setStudent(Student v){student=v;}
  public String getInternshipName(){return internshipName;} public void setInternshipName(String v){internshipName=v;}
  public String getOrganizationName(){return organizationName != null ? organizationName : internshipName;} public void setOrganizationName(String v){organizationName=v;}
  public java.time.LocalDate getStartDate(){return startDate;} public void setStartDate(java.time.LocalDate v){startDate=v;}
  public java.time.LocalDate getEndDate(){return endDate;} public void setEndDate(java.time.LocalDate v){endDate=v;}
  public InternshipType getInternshipType(){return internshipType;} public void setInternshipType(InternshipType v){internshipType=v;}
  public String getCertificateStorageKey(){return certificateStorageKey;} public void setCertificateStorageKey(String v){certificateStorageKey=v;}
  public java.time.LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(java.time.LocalDateTime v){createdAt=v;}
  public java.time.LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(java.time.LocalDateTime v){updatedAt=v;}
}

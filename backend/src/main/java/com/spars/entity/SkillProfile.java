package com.spars.entity;
import jakarta.persistence.*;
@Entity @Table(name="skill_profiles")
public class SkillProfile {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @com.fasterxml.jackson.annotation.JsonIgnore @OneToOne(optional=false) @JoinColumn(name="student_id",nullable=false,unique=true) @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE) private Student student;
  @Column(name="leet_code_profile") private Boolean leetCodeProfile;
  @Column(name="leet_code_url",length=500) private String leetCodeUrl;
  @Column(name="leet_code_questions_solved") private Integer leetCodeQuestionsSolved;
  @Column(name="technical_skills",length=1000) private String technicalSkills;
  @Enumerated(EnumType.STRING) @Column(name="skill_level") private SkillLevel skillLevel;
  public enum SkillLevel { BEGINNER, INTERMEDIATE, ADVANCED }
  public Long getId(){return id;} public Student getStudent(){return student;} public void setStudent(Student v){student=v;}
  public Boolean getLeetCodeProfile(){return leetCodeProfile;} public void setLeetCodeProfile(Boolean v){leetCodeProfile=v;}
  public String getLeetCodeUrl(){return leetCodeUrl;} public void setLeetCodeUrl(String v){leetCodeUrl=v;}
  public Integer getLeetCodeQuestionsSolved(){return leetCodeQuestionsSolved;} public void setLeetCodeQuestionsSolved(Integer v){leetCodeQuestionsSolved=v;}
  public String getTechnicalSkills(){return technicalSkills;} public void setTechnicalSkills(String v){technicalSkills=v;}
  public SkillLevel getSkillLevel(){return skillLevel;} public void setSkillLevel(SkillLevel v){skillLevel=v;}
}

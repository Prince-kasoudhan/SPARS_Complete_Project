package com.spars.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "academic_records")
public class AcademicRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @OneToOne(optional = false)
    @JoinColumn(name = "student_id", nullable = false, unique = true)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private Student student;

    @Column(name = "college_email", length = 190)
    private String collegeEmail;

    @Column(name = "is_lateral_student")
    private Boolean isLateralStudent;

    @Column(name = "class12_completed")
    private Boolean class12Completed;

    @Column(name = "class12_percentage", columnDefinition = "DECIMAL(5,2)")
    private Double class12Percentage;

    @Column(name = "class12_stream", length = 50)
    private String class12Stream;

    @Column(name = "diploma_completed")
    private Boolean diplomaCompleted;

    @Column(name = "diploma_course", length = 120)
    private String diplomaCourse;

    @Column(name = "diploma_branch", length = 120)
    private String diplomaBranch;

    @Column(name = "last_semester_sgpa", columnDefinition = "DECIMAL(4,2)")
    private Double lastSemesterSgpa;

    @Column(name = "last_academic_year_cgpa", columnDefinition = "DECIMAL(4,2)")
    private Double lastAcademicYearCgpa;

    @Column(name = "attendance_percentage", columnDefinition = "DECIMAL(5,2)")
    private Double attendancePercentage;

    @Column(name = "active_backlogs")
    private Integer activeBacklogs;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public String getCollegeEmail() { return collegeEmail; }
    public void setCollegeEmail(String collegeEmail) { this.collegeEmail = collegeEmail; }

    public Boolean getIsLateralStudent() { return isLateralStudent; }
    public void setIsLateralStudent(Boolean isLateralStudent) { this.isLateralStudent = isLateralStudent; }

    public Boolean getClass12Completed() { return class12Completed; }
    public void setClass12Completed(Boolean class12Completed) { this.class12Completed = class12Completed; }

    public Double getClass12Percentage() { return class12Percentage; }
    public void setClass12Percentage(Double class12Percentage) { this.class12Percentage = class12Percentage; }

    public String getClass12Stream() { return class12Stream; }
    public void setClass12Stream(String class12Stream) { this.class12Stream = class12Stream; }

    public Boolean getDiplomaCompleted() { return diplomaCompleted; }
    public void setDiplomaCompleted(Boolean diplomaCompleted) { this.diplomaCompleted = diplomaCompleted; }

    public String getDiplomaCourse() { return diplomaCourse != null ? diplomaCourse : diplomaBranch; }
    public void setDiplomaCourse(String diplomaCourse) {
        this.diplomaCourse = diplomaCourse;
        if (this.diplomaBranch == null) this.diplomaBranch = diplomaCourse;
    }

    public String getDiplomaBranch() { return diplomaBranch != null ? diplomaBranch : diplomaCourse; }
    public void setDiplomaBranch(String diplomaBranch) {
        this.diplomaBranch = diplomaBranch;
        if (this.diplomaCourse == null) this.diplomaCourse = diplomaBranch;
    }

    public Double getLastSemesterSgpa() { return lastSemesterSgpa; }
    public void setLastSemesterSgpa(Double lastSemesterSgpa) { this.lastSemesterSgpa = lastSemesterSgpa; }

    public Double getLastAcademicYearCgpa() { return lastAcademicYearCgpa; }
    public void setLastAcademicYearCgpa(Double lastAcademicYearCgpa) { this.lastAcademicYearCgpa = lastAcademicYearCgpa; }

    public Double getAttendancePercentage() { return attendancePercentage; }
    public void setAttendancePercentage(Double attendancePercentage) { this.attendancePercentage = attendancePercentage; }

    public Integer getActiveBacklogs() { return activeBacklogs; }
    public void setActiveBacklogs(Integer activeBacklogs) { this.activeBacklogs = activeBacklogs; }
}


package com.spars.service;

import com.spars.dto.AcademicRecordDto;
import com.spars.entity.AcademicRecord;
import com.spars.entity.Student;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.AcademicRecordRepository;
import com.spars.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcademicRecordService {

    private final AcademicRecordRepository academicRepo;
    private final StudentRepository studentRepo;
    private final DataQualityService dataQualityService;

    public AcademicRecordService(
            AcademicRecordRepository academicRepo,
            StudentRepository studentRepo,
            DataQualityService dataQualityService
    ) {
        this.academicRepo = academicRepo;
        this.studentRepo = studentRepo;
        this.dataQualityService = dataQualityService;
    }

    @Transactional(readOnly = true)
    public AcademicRecordDto getByStudentId(Long studentId) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        return academicRepo.findByStudentId(studentId)
                .map(this::toDto)
                .orElse(new AcademicRecordDto(
                        null,
                        student.getEmail(),
                        false,
                        true,
                        0.0,
                        "",
                        false,
                        "",
                        "",
                        0.0,
                        0.0,
                        85.0,
                        0
                ));
    }

    @Transactional
    public AcademicRecordDto upsert(Long studentId, AcademicRecordDto dto) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        AcademicRecord record = academicRepo.findByStudentId(studentId)
                .orElseGet(() -> {
                    AcademicRecord newRec = new AcademicRecord();
                    newRec.setStudent(student);
                    return newRec;
                });

        if (dto.collegeEmail() != null && !dto.collegeEmail().isBlank()) {
            record.setCollegeEmail(dto.collegeEmail().trim());
        } else if (record.getCollegeEmail() == null) {
            record.setCollegeEmail(student.getEmail());
        }

        boolean isLateral = Boolean.TRUE.equals(dto.isLateralStudent()) || Boolean.TRUE.equals(dto.diplomaCompleted());
        record.setIsLateralStudent(isLateral);

        if (isLateral) {
            record.setClass12Completed(dto.class12Completed() != null && dto.class12Completed());
            record.setClass12Percentage(dto.class12Percentage() != null ? dto.class12Percentage() : 0.0);
            record.setClass12Stream(dto.class12Stream());
            record.setDiplomaCompleted(true);
            String branch = dto.diplomaBranch() != null ? dto.diplomaBranch() : dto.diplomaCourse();
            record.setDiplomaBranch(branch);
            record.setDiplomaCourse(branch);
        } else {
            record.setClass12Completed(dto.class12Completed() != null ? dto.class12Completed() : true);
            record.setClass12Percentage(dto.class12Percentage() != null ? dto.class12Percentage() : 0.0);
            record.setClass12Stream(dto.class12Stream());
            record.setDiplomaCompleted(dto.diplomaCompleted() != null && dto.diplomaCompleted());
            String branch = dto.diplomaBranch() != null ? dto.diplomaBranch() : dto.diplomaCourse();
            record.setDiplomaBranch(branch);
            record.setDiplomaCourse(branch);
        }

        record.setLastSemesterSgpa(dto.lastSemesterSgpa() != null ? dto.lastSemesterSgpa() : 0.0);
        record.setLastAcademicYearCgpa(dto.lastAcademicYearCgpa() != null ? dto.lastAcademicYearCgpa() : 0.0);
        record.setAttendancePercentage(dto.attendancePercentage() != null ? dto.attendancePercentage() : 85.0);
        record.setActiveBacklogs(dto.activeBacklogs() != null ? dto.activeBacklogs() : 0);

        AcademicRecord saved = academicRepo.save(record);
        dataQualityService.evaluateAndSyncStudentCompleteness(studentId);
        return toDto(saved);
    }

    private AcademicRecordDto toDto(AcademicRecord r) {
        return new AcademicRecordDto(
                r.getId(),
                r.getCollegeEmail(),
                r.getIsLateralStudent(),
                r.getClass12Completed(),
                r.getClass12Percentage(),
                r.getClass12Stream(),
                r.getDiplomaCompleted(),
                r.getDiplomaCourse(),
                r.getDiplomaBranch(),
                r.getLastSemesterSgpa(),
                r.getLastAcademicYearCgpa(),
                r.getAttendancePercentage(),
                r.getActiveBacklogs()
        );
    }
}

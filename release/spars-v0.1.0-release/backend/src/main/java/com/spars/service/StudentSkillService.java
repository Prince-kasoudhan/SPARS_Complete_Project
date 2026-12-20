package com.spars.service;

import com.spars.dto.StudentSkillDto;
import com.spars.dto.UpsertStudentSkillRequest;
import com.spars.entity.AssessmentStatus;
import com.spars.entity.Skill;
import com.spars.entity.Student;
import com.spars.entity.StudentSkill;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.SkillRepository;
import com.spars.repository.StudentRepository;
import com.spars.repository.StudentSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class StudentSkillService {

    private final StudentSkillRepository studentSkillRepo;
    private final SkillRepository skillRepo;
    private final StudentRepository studentRepo;
    private final AuditLogService auditLogService;
    private final DataQualityService dataQualityService;

    public StudentSkillService(
            StudentSkillRepository studentSkillRepo,
            SkillRepository skillRepo,
            StudentRepository studentRepo,
            AuditLogService auditLogService,
            DataQualityService dataQualityService
    ) {
        this.studentSkillRepo = studentSkillRepo;
        this.skillRepo = skillRepo;
        this.studentRepo = studentRepo;
        this.auditLogService = auditLogService;
        this.dataQualityService = dataQualityService;
    }

    @Transactional(readOnly = true)
    public List<StudentSkillDto> listStudentSkills(Long studentId) {
        if (!studentRepo.existsById(studentId)) {
            throw new ResourceNotFoundException("Student not found: " + studentId);
        }

        return studentSkillRepo.findByStudentIdWithSkillDetails(studentId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Skill> listAllSkills() {
        return skillRepo.findByActiveTrue();
    }

    @Transactional
    public List<StudentSkillDto> upsertSkills(Long studentId, List<UpsertStudentSkillRequest> requests) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        if (requests == null || requests.isEmpty()) {
            return listStudentSkills(studentId);
        }

        for (UpsertStudentSkillRequest req : requests) {
            Skill skill = null;
            if (req.skillId() != null) {
                skill = skillRepo.findById(req.skillId()).orElse(null);
            }
            if (skill == null && req.skillName() != null && !req.skillName().isBlank()) {
                skill = skillRepo.findBySkillNameIgnoreCase(req.skillName().trim()).orElse(null);
            }

            if (skill == null) {
                continue;
            }

            final Skill targetSkill = skill;
            StudentSkill studentSkill = studentSkillRepo.findByStudentIdAndSkillId(studentId, targetSkill.getId())
                    .orElseGet(() -> {
                        StudentSkill ss = new StudentSkill();
                        ss.setStudent(student);
                        ss.setSkill(targetSkill);
                        ss.setAssessmentStatus(AssessmentStatus.NOT_ASSESSED);
                        return ss;
                    });

            studentSkill.setSelfReportedLevel(req.selfReportedLevel());
            studentSkill.setUpdatedAt(LocalDateTime.now());
            studentSkillRepo.save(studentSkill);
        }

        auditLogService.log("STUDENT_SKILLS_UPDATED", student.getEmail(), "StudentSkills:" + studentId, "Updated " + requests.size() + " technical skills");
        dataQualityService.evaluateAndSyncStudentCompleteness(studentId);
        return listStudentSkills(studentId);
    }

    private StudentSkillDto toDto(StudentSkill ss) {
        String badge = ss.getAssessmentStatus() == AssessmentStatus.ASSESSED
                ? String.format("ASSESSED (Score: %.1f%%)", ss.getAssessmentScore() != null ? ss.getAssessmentScore() : 0.0)
                : "SELF_REPORTED (" + ss.getSelfReportedLevel() + ")";

        return new StudentSkillDto(
                ss.getId(),
                ss.getSkill().getId(),
                ss.getSkill().getSkillName(),
                ss.getSkill().getCategory().getCategoryName(),
                ss.getSelfReportedLevel(),
                ss.getAssessmentScore(),
                ss.getAssessmentStatus(),
                badge
        );
    }
}

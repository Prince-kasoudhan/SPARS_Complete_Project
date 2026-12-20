package com.spars.service;

import com.spars.dto.SkillProfileDto;
import com.spars.entity.Skill;
import com.spars.entity.SkillLevel;
import com.spars.entity.SkillProfile;
import com.spars.entity.Student;
import com.spars.entity.StudentSkill;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.SkillProfileRepository;
import com.spars.repository.SkillRepository;
import com.spars.repository.StudentRepository;
import com.spars.repository.StudentSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SkillProfileService {

    private final SkillProfileRepository skillRepo;
    private final StudentRepository studentRepo;
    private final SkillRepository skillCatalogRepo;
    private final StudentSkillRepository studentSkillRepo;
    private final DataQualityService dataQualityService;

    public SkillProfileService(
            SkillProfileRepository skillRepo,
            StudentRepository studentRepo,
            SkillRepository skillCatalogRepo,
            StudentSkillRepository studentSkillRepo,
            DataQualityService dataQualityService
    ) {
        this.skillRepo = skillRepo;
        this.studentRepo = studentRepo;
        this.skillCatalogRepo = skillCatalogRepo;
        this.studentSkillRepo = studentSkillRepo;
        this.dataQualityService = dataQualityService;
    }

    @Transactional(readOnly = true)
    public SkillProfileDto getByStudentId(Long studentId) {
        if (!studentRepo.existsById(studentId)) {
            throw new ResourceNotFoundException("Student not found: " + studentId);
        }
        return skillRepo.findByStudentId(studentId)
                .map(this::toDto)
                .orElse(new SkillProfileDto(null, false, "", 0, "", SkillProfile.SkillLevel.BEGINNER));
    }

    @Transactional
    public SkillProfileDto upsert(Long studentId, SkillProfileDto dto) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        SkillProfile profile = skillRepo.findByStudentId(studentId)
                .orElseGet(() -> {
                    SkillProfile newProf = new SkillProfile();
                    newProf.setStudent(student);
                    return newProf;
                });

        profile.setLeetCodeProfile(dto.leetCodeProfile());
        profile.setLeetCodeUrl(dto.leetCodeUrl());
        profile.setLeetCodeQuestionsSolved(dto.leetCodeQuestionsSolved());
        profile.setTechnicalSkills(dto.technicalSkills());
        profile.setSkillLevel(dto.skillLevel() != null ? dto.skillLevel() : SkillProfile.SkillLevel.BEGINNER);

        SkillProfile saved = skillRepo.save(profile);

        // Normalize skills into student_skills table
        if (dto.technicalSkills() != null && !dto.technicalSkills().isBlank()) {
            for (String item : dto.technicalSkills().split("[,;]")) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) {
                    skillCatalogRepo.findBySkillNameIgnoreCase(trimmed).ifPresent(skill -> {
                        if (!studentSkillRepo.existsByStudentIdAndSkillId(studentId, skill.getId())) {
                            StudentSkill ss = new StudentSkill();
                            ss.setStudent(student);
                            ss.setSkill(skill);
                            ss.setSelfReportedLevel(SkillLevel.valueOf(profile.getSkillLevel().name()));
                            studentSkillRepo.save(ss);
                        }
                    });
                }
            }
        }

        dataQualityService.evaluateAndSyncStudentCompleteness(studentId);
        return toDto(saved);
    }

    private SkillProfileDto toDto(SkillProfile s) {
        return new SkillProfileDto(
                s.getId(),
                s.getLeetCodeProfile(),
                s.getLeetCodeUrl(),
                s.getLeetCodeQuestionsSolved(),
                s.getTechnicalSkills(),
                s.getSkillLevel()
        );
    }
}

package com.spars.service;

import com.spars.dto.StudentProjectDto;
import com.spars.entity.Student;
import com.spars.entity.StudentProject;
import com.spars.exception.ResourceNotFoundException;
import com.spars.repository.StudentProjectRepository;
import com.spars.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentProjectService {

    private final StudentProjectRepository projectRepo;
    private final StudentRepository studentRepo;
    private final UrlValidationService urlValidationService;

    public StudentProjectService(StudentProjectRepository projectRepo, StudentRepository studentRepo, UrlValidationService urlValidationService) {
        this.projectRepo = projectRepo;
        this.studentRepo = studentRepo;
        this.urlValidationService = urlValidationService;
    }

    @Transactional(readOnly = true)
    public List<StudentProjectDto> listByStudentId(Long studentId) {
        if (!studentRepo.existsById(studentId)) {
            throw new ResourceNotFoundException("Student not found: " + studentId);
        }
        return projectRepo.findByStudentId(studentId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public StudentProjectDto create(Long studentId, StudentProjectDto dto) {
        Student student = studentRepo.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        String validatedUrl = dto.projectUrl() != null && !dto.projectUrl().isBlank()
                ? urlValidationService.validateProjectUrl(dto.projectUrl())
                : null;

        StudentProject project = new StudentProject();
        project.setStudent(student);
        project.setProjectName(dto.projectName().trim());
        project.setTechnologiesUsed(dto.technologiesUsed().trim());
        project.setDescription(dto.description() != null ? dto.description().trim() : null);
        project.setProjectUrl(validatedUrl);

        StudentProject saved = projectRepo.save(project);
        return toDto(saved);
    }

    @Transactional
    public StudentProjectDto update(Long projectId, Long studentId, StudentProjectDto dto) {
        StudentProject project = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        if (studentId != null && !project.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Project not found for student: " + projectId);
        }

        String validatedUrl = dto.projectUrl() != null && !dto.projectUrl().isBlank()
                ? urlValidationService.validateProjectUrl(dto.projectUrl())
                : null;

        project.setProjectName(dto.projectName().trim());
        project.setTechnologiesUsed(dto.technologiesUsed().trim());
        project.setDescription(dto.description() != null ? dto.description().trim() : null);
        project.setProjectUrl(validatedUrl);

        StudentProject updated = projectRepo.save(project);
        return toDto(updated);
    }

    @Transactional
    public void delete(Long projectId, Long studentId) {
        StudentProject project = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        if (studentId != null && !project.getStudent().getId().equals(studentId)) {
            throw new ResourceNotFoundException("Project not found for student: " + projectId);
        }

        projectRepo.delete(project);
    }

    private StudentProjectDto toDto(StudentProject p) {
        return new StudentProjectDto(
                p.getId(),
                p.getProjectName(),
                p.getTechnologiesUsed(),
                p.getDescription(),
                p.getProjectUrl()
        );
    }
}

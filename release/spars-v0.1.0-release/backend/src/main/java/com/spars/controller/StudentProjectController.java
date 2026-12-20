package com.spars.controller;

import com.spars.dto.StudentProjectDto;
import com.spars.entity.UserRole;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.StudentProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class StudentProjectController {

    private final StudentProjectService projectService;
    private final AccessControlHelper accessControlHelper;

    public StudentProjectController(StudentProjectService projectService, AccessControlHelper accessControlHelper) {
        this.projectService = projectService;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping("/students/{studentId}/projects")
    public List<StudentProjectDto> listProjects(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return projectService.listByStudentId(studentId);
    }

    @PostMapping("/students/{studentId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentProjectDto createProject(
            @PathVariable Long studentId,
            @Valid @RequestBody StudentProjectDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return projectService.create(studentId, dto);
    }

    @PutMapping("/projects/{projectId}")
    public StudentProjectDto updateProject(
            @PathVariable Long projectId,
            @Valid @RequestBody StudentProjectDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        return projectService.update(projectId, enforceStudentId, dto);
    }

    @DeleteMapping("/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(
            @PathVariable Long projectId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        projectService.delete(projectId, enforceStudentId);
    }
}

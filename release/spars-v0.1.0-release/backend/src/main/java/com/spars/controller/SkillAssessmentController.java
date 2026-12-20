package com.spars.controller;

import com.spars.dto.AssessmentQuestionDto;
import com.spars.dto.AssessmentResultDto;
import com.spars.dto.AssessmentSubmissionRequest;
import com.spars.dto.SkillAssessmentDto;
import com.spars.entity.UserRole;
import com.spars.exception.UnauthorizedException;
import com.spars.security.UserPrincipal;
import com.spars.service.SkillAssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/assessments")
public class SkillAssessmentController {

    private final SkillAssessmentService assessmentService;

    public SkillAssessmentController(SkillAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    private Long getStudentId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        return principal.getId();
    }

    @GetMapping("/catalog")
    public List<Map<String, Object>> getAvailableQuizzes() {
        return assessmentService.getAvailableQuizzes();
    }

    @GetMapping("/questions/{skillId}")
    public List<AssessmentQuestionDto> getQuizQuestions(@PathVariable Long skillId) {
        return assessmentService.getQuizQuestions(skillId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentResultDto submitAssessment(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AssessmentSubmissionRequest request
    ) {
        return assessmentService.submitAssessment(getStudentId(principal), request);
    }

    @GetMapping("/{assessmentId}")
    public SkillAssessmentDto getAssessmentById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long assessmentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        Long enforceStudentId = (principal.getRole() == UserRole.ADMIN) ? null : principal.getId();
        return assessmentService.getAssessmentById(assessmentId, enforceStudentId);
    }
}

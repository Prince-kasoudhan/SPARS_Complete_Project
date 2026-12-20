package com.spars.controller;

import com.spars.dto.SkillProfileDto;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.SkillProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/students/{studentId}/skills")
public class SkillProfileController {

    private final SkillProfileService skillService;
    private final AccessControlHelper accessControlHelper;

    public SkillProfileController(SkillProfileService skillService, AccessControlHelper accessControlHelper) {
        this.skillService = skillService;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping
    public SkillProfileDto getSkillProfile(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return skillService.getByStudentId(studentId);
    }

    @PutMapping
    public SkillProfileDto updateSkillProfile(
            @PathVariable Long studentId,
            @Valid @RequestBody SkillProfileDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return skillService.upsert(studentId, dto);
    }
}

package com.spars.controller;

import com.spars.dto.AcademicRecordDto;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.AcademicRecordService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/students/{studentId}/academic")
public class AcademicRecordController {

    private final AcademicRecordService academicService;
    private final AccessControlHelper accessControlHelper;

    public AcademicRecordController(AcademicRecordService academicService, AccessControlHelper accessControlHelper) {
        this.academicService = academicService;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping
    public AcademicRecordDto getAcademicRecord(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return academicService.getByStudentId(studentId);
    }

    @PutMapping
    public AcademicRecordDto updateAcademicRecord(
            @PathVariable Long studentId,
            @Valid @RequestBody AcademicRecordDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return academicService.upsert(studentId, dto);
    }
}

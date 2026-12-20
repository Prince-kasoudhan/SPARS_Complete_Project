package com.spars.controller;

import com.spars.dto.DashboardResponse;
import com.spars.dto.StatusUpdateRequest;
import com.spars.dto.StudentUpdateRequest;
import com.spars.entity.AuditLog;
import com.spars.entity.ExternalProfile;
import com.spars.entity.Student;
import com.spars.repository.ExternalProfileRepository;
import com.spars.security.UserPrincipal;
import com.spars.service.AuditLogService;
import com.spars.service.DashboardService;
import com.spars.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final StudentService studentService;
    private final DashboardService dashboardService;
    private final AuditLogService auditLogService;
    private final ExternalProfileRepository externalProfileRepo;
    private final com.spars.service.DataQualityService dataQualityService;

    public AdminController(
            StudentService studentService,
            DashboardService dashboardService,
            AuditLogService auditLogService,
            ExternalProfileRepository externalProfileRepo,
            com.spars.service.DataQualityService dataQualityService
    ) {
        this.studentService = studentService;
        this.dashboardService = dashboardService;
        this.auditLogService = auditLogService;
        this.externalProfileRepo = externalProfileRepo;
        this.dataQualityService = dataQualityService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> getDashboard() {
        return dataQualityService.getEnrichedAdminDashboard();
    }

    @GetMapping("/data-quality")
    public com.spars.dto.DataQualityReportDto getDataQualityReport() {
        return dataQualityService.generateReport();
    }

    @GetMapping("/students")
    public Page<Student> listStudents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) com.spars.entity.AccountStatus status,
            @RequestParam(required = false) Boolean profileCompleted,
            @RequestParam(required = false) String assessmentStatus,
            @RequestParam(required = false) String dataQualityFilter,
            @RequestParam(required = false) String domainFilter
    ) {
        int safePage = Math.max(0, page);
        int safeSize = (size <= 0) ? 10 : Math.min(100, size);
        return studentService.searchStudents(
                q,
                status,
                profileCompleted,
                assessmentStatus,
                dataQualityFilter,
                domainFilter,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id"))
        );
    }

    @GetMapping("/students/{studentId}")
    public DashboardResponse getStudentDetails(@PathVariable Long studentId) {
        return dashboardService.getDashboard(studentId);
    }

    @PutMapping("/students/{studentId}")
    public Student updateStudentProfile(
            @PathVariable Long studentId,
            @Valid @RequestBody StudentUpdateRequest request
    ) {
        return studentService.updateProfile(studentId, request.fullName(), request.phone(), request.bio(), true);
    }

    @PatchMapping("/students/{studentId}/status")
    public Student updateStudentStatus(
            @PathVariable Long studentId,
            @Valid @RequestBody StatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String adminEmail = principal != null ? principal.getEmail() : "admin@system";
        return studentService.updateStatusByAdmin(studentId, request.status(), adminEmail);
    }

    @GetMapping("/verification-issues")
    public Page<Map<String, Object>> getVerificationIssues(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = (size <= 0) ? 15 : Math.min(100, size);
        Page<ExternalProfile> issues = externalProfileRepo.findVerificationIssues(PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return issues.map(p -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", p.getId());
            map.put("studentId", p.getStudent().getId());
            map.put("studentName", p.getStudent().getFullName());
            map.put("studentEmail", p.getStudent().getEmail());
            map.put("platform", p.getPlatform());
            map.put("profileUrl", p.getProfileUrl());
            map.put("platformUsername", p.getPlatformUsername());
            map.put("ownershipStatus", p.getOwnershipStatus());
            map.put("dataStatus", p.getDataStatus());
            map.put("verifiedQuestionCount", p.getVerifiedQuestionCount());
            map.put("selfReportedQuestionCount", p.getSelfReportedQuestionCount());
            boolean discrepancy = p.getVerifiedQuestionCount() != null && p.getSelfReportedQuestionCount() != null
                    && p.getSelfReportedQuestionCount() > (p.getVerifiedQuestionCount() * 2 + 50);
            map.put("hasDiscrepancy", discrepancy);
            map.put("lastVerifiedAt", p.getLastVerifiedAt());
            return map;
        });
    }

    @GetMapping("/audit-logs")
    public Page<AuditLog> listAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = (size <= 0) ? 20 : Math.min(100, size);
        return auditLogService.getAuditLogs(PageRequest.of(safePage, safeSize));
    }
}

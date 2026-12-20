package com.spars.controller;

import com.spars.dto.DashboardResponse;
import com.spars.dto.MlAnalysisResponse;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/students/{studentId}")
public class DashboardController {

    private final DashboardService dashboardService;
    private final AccessControlHelper accessControlHelper;

    public DashboardController(DashboardService dashboardService, AccessControlHelper accessControlHelper) {
        this.dashboardService = dashboardService;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping("/dashboard")
    public DashboardResponse getDashboard(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return dashboardService.getDashboard(studentId);
    }

    @PostMapping("/analyze")
    public MlAnalysisResponse runAnalysis(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return dashboardService.runAnalysis(studentId);
    }

    @GetMapping("/recommendations")
    public List<String> getRecommendations(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return dashboardService.getRecommendations(studentId);
    }
}

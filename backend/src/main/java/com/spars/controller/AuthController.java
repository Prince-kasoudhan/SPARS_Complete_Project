package com.spars.controller;

import com.spars.dto.AuthResponse;
import com.spars.dto.LoginRequest;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.Student;
import com.spars.exception.UnauthorizedException;
import com.spars.security.TokenBlacklistService;
import com.spars.security.UserPrincipal;
import com.spars.service.AuditLogService;
import com.spars.service.StudentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final StudentService studentService;
    private final AuditLogService auditLogService;
    private final TokenBlacklistService tokenBlacklistService;

    public AuthController(
            StudentService studentService,
            AuditLogService auditLogService,
            TokenBlacklistService tokenBlacklistService
    ) {
        this.studentService = studentService;
        this.auditLogService = auditLogService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody StudentRegisterRequest request) {
        return studentService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return studentService.login(request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request
    ) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            tokenBlacklistService.blacklistToken(authHeader.substring(7));
        }

        String userIdentifier = principal != null ? principal.getEmail() : "anonymous_session";
        String targetEntity = principal != null ? "User#" + principal.getId() : "Session";
        auditLogService.recordAction("USER_LOGOUT", userIdentifier, targetEntity, "User session terminated and token blacklisted");

        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        Student student = studentService.findById(principal.getId());
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", student.getId());
        response.put("fullName", student.getFullName());
        response.put("email", student.getEmail());
        response.put("phone", student.getPhone());
        response.put("bio", student.getBio());
        response.put("role", student.getRole());
        response.put("status", student.getStatus());
        response.put("avatarUrl", student.getAvatarUrl());
        response.put("authProvider", student.getAuthProvider());
        response.put("createdAt", student.getCreatedAt());
        return response;
    }
}

package com.spars.controller;

import com.spars.dto.*;
import com.spars.entity.Skill;
import com.spars.entity.Student;
import com.spars.exception.UnauthorizedException;
import com.spars.security.UserPrincipal;
import com.spars.service.*;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/students/me")
public class StudentSelfServiceController {

    private final StudentService studentService;
    private final AcademicRecordService academicRecordService;
    private final SkillProfileService skillProfileService;
    private final StudentSkillService studentSkillService;
    private final ExternalProfileService externalProfileService;
    private final SkillAssessmentService skillAssessmentService;
    private final StudentProjectService studentProjectService;
    private final InternshipService internshipService;
    private final DashboardService dashboardService;
    private final AvatarService avatarService;
    private final ContactVerificationService contactVerificationService;

    public StudentSelfServiceController(
            StudentService studentService,
            AcademicRecordService academicRecordService,
            SkillProfileService skillProfileService,
            StudentSkillService studentSkillService,
            ExternalProfileService externalProfileService,
            SkillAssessmentService skillAssessmentService,
            StudentProjectService studentProjectService,
            InternshipService internshipService,
            DashboardService dashboardService,
            AvatarService avatarService,
            ContactVerificationService contactVerificationService
    ) {
        this.studentService = studentService;
        this.academicRecordService = academicRecordService;
        this.skillProfileService = skillProfileService;
        this.studentSkillService = studentSkillService;
        this.externalProfileService = externalProfileService;
        this.skillAssessmentService = skillAssessmentService;
        this.studentProjectService = studentProjectService;
        this.internshipService = internshipService;
        this.dashboardService = dashboardService;
        this.avatarService = avatarService;
        this.contactVerificationService = contactVerificationService;
    }

    private Long getStudentId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("User is not authenticated");
        }
        return principal.getId();
    }

    @GetMapping
    public Map<String, Object> getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        Student s = studentService.findById(getStudentId(principal));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", s.getId());
        response.put("publicId", s.getPublicId());
        response.put("fullName", s.getFullName());
        response.put("email", s.getEmail());
        response.put("phone", s.getPhone());
        response.put("bio", s.getBio());
        response.put("role", s.getRole());
        response.put("status", s.getStatus());
        response.put("profileCompleted", s.getProfileCompleted());
        response.put("avatarUrl", s.getAvatarUrl());
        response.put("authProvider", s.getAuthProvider());
        response.put("createdAt", s.getCreatedAt());
        response.put("updatedAt", s.getUpdatedAt());
        response.put("lastNameChangeAt", s.getLastNameChangeAt());
        return response;
    }

    @PutMapping
    public Map<String, Object> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody StudentUpdateRequest request
    ) {
        Student s = studentService.updateProfile(getStudentId(principal), request.fullName(), request.phone(), request.bio());
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", s.getId());
        response.put("publicId", s.getPublicId());
        response.put("fullName", s.getFullName());
        response.put("email", s.getEmail());
        response.put("phone", s.getPhone());
        response.put("bio", s.getBio());
        response.put("role", s.getRole());
        response.put("status", s.getStatus());
        response.put("avatarUrl", s.getAvatarUrl());
        response.put("authProvider", s.getAuthProvider());
        response.put("updatedAt", s.getUpdatedAt());
        response.put("lastNameChangeAt", s.getLastNameChangeAt());
        return response;
    }

    @PostMapping("/avatar")
    public Map<String, Object> uploadMyAvatar(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file
    ) {
        Long studentId = getStudentId(principal);
        Student s = avatarService.uploadAvatar(studentId, file);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", s.getId());
        response.put("fullName", s.getFullName());
        response.put("email", s.getEmail());
        response.put("avatarUrl", s.getAvatarUrl());
        response.put("message", "Profile picture uploaded successfully");
        return response;
    }

    @DeleteMapping("/avatar")
    public Map<String, Object> deleteMyAvatar(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long studentId = getStudentId(principal);
        Student s = avatarService.deleteAvatar(studentId);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", s.getId());
        response.put("fullName", s.getFullName());
        response.put("email", s.getEmail());
        response.put("avatarUrl", null);
        response.put("message", "Profile picture removed successfully");
        return response;
    }

    @GetMapping("/avatar")
    public ResponseEntity<Resource> getMyAvatar(
            @AuthenticationPrincipal UserPrincipal principal
    ) throws IOException {
        Long studentId = getStudentId(principal);
        Resource resource = avatarService.getStudentAvatarResource(studentId);
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null) {
            String name = resource.getFilename() != null ? resource.getFilename().toLowerCase() : "";
            if (name.endsWith(".png")) contentType = "image/png";
            else if (name.endsWith(".webp")) contentType = "image/webp";
            else contentType = "image/jpeg";
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400, must-revalidate")
                .body(resource);
    }

    @GetMapping("/academic")
    public AcademicRecordDto getMyAcademicRecord(@AuthenticationPrincipal UserPrincipal principal) {
        return academicRecordService.getByStudentId(getStudentId(principal));
    }

    @PutMapping("/academic")
    public AcademicRecordDto updateMyAcademicRecord(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AcademicRecordDto dto
    ) {
        return academicRecordService.upsert(getStudentId(principal), dto);
    }

    // Skills APIs
    @GetMapping("/skills")
    public SkillProfileDto getMySkills(@AuthenticationPrincipal UserPrincipal principal) {
        return skillProfileService.getByStudentId(getStudentId(principal));
    }

    @PutMapping("/skills")
    public SkillProfileDto updateMySkills(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SkillProfileDto dto
    ) {
        return skillProfileService.upsert(getStudentId(principal), dto);
    }

    @GetMapping("/skills/items")
    public List<StudentSkillDto> getMySkillItems(@AuthenticationPrincipal UserPrincipal principal) {
        return studentSkillService.listStudentSkills(getStudentId(principal));
    }

    @PutMapping("/skills/items")
    public List<StudentSkillDto> updateMySkillItems(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody List<UpsertStudentSkillRequest> requests
    ) {
        return studentSkillService.upsertSkills(getStudentId(principal), requests);
    }

    @GetMapping("/skills/catalog")
    public List<Skill> getSkillCatalog() {
        return studentSkillService.listAllSkills();
    }

    // External Profiles APIs
    @GetMapping("/external-profiles")
    public List<ExternalProfileDto> getMyExternalProfiles(@AuthenticationPrincipal UserPrincipal principal) {
        return externalProfileService.listByStudentId(getStudentId(principal));
    }

    @PostMapping("/external-profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public ExternalProfileDto createMyExternalProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateExternalProfileRequest request
    ) {
        return externalProfileService.create(getStudentId(principal), request);
    }

    @PostMapping("/external-profiles/{profileId}/verify")
    public ExternalProfileDto verifyMyExternalProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long profileId
    ) {
        return externalProfileService.verify(profileId, getStudentId(principal));
    }

    @DeleteMapping("/external-profiles/{profileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyExternalProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long profileId
    ) {
        externalProfileService.delete(profileId, getStudentId(principal));
    }

    // Assessments
    @GetMapping("/assessments")
    public List<SkillAssessmentDto> getMyAssessments(@AuthenticationPrincipal UserPrincipal principal) {
        return skillAssessmentService.getStudentAssessments(getStudentId(principal));
    }

    // Projects APIs
    @GetMapping("/projects")
    public List<StudentProjectDto> listMyProjects(@AuthenticationPrincipal UserPrincipal principal) {
        return studentProjectService.listByStudentId(getStudentId(principal));
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentProjectDto createMyProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody StudentProjectDto dto
    ) {
        return studentProjectService.create(getStudentId(principal), dto);
    }

    @PutMapping("/projects/{projectId}")
    public StudentProjectDto updateMyProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long projectId,
            @Valid @RequestBody StudentProjectDto dto
    ) {
        return studentProjectService.update(projectId, getStudentId(principal), dto);
    }

    @DeleteMapping("/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyProject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long projectId
    ) {
        studentProjectService.delete(projectId, getStudentId(principal));
    }

    // Internships APIs
    @GetMapping("/internships")
    public List<InternshipDto> listMyInternships(@AuthenticationPrincipal UserPrincipal principal) {
        return internshipService.listByStudentId(getStudentId(principal));
    }

    @PostMapping("/internships")
    @ResponseStatus(HttpStatus.CREATED)
    public InternshipDto createMyInternship(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody InternshipDto dto
    ) {
        return internshipService.create(getStudentId(principal), dto);
    }

    @PutMapping("/internships/{internshipId}")
    public InternshipDto updateMyInternship(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long internshipId,
            @Valid @RequestBody InternshipDto dto
    ) {
        return internshipService.update(internshipId, getStudentId(principal), dto);
    }

    @DeleteMapping("/internships/{internshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyInternship(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long internshipId
    ) {
        internshipService.delete(internshipId, getStudentId(principal));
    }

    @PostMapping("/internships/{internshipId}/certificate")
    public InternshipDto uploadMyCertificate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long internshipId,
            @RequestParam("file") MultipartFile file
    ) {
        return internshipService.uploadCertificate(internshipId, getStudentId(principal), file);
    }

    @GetMapping("/internships/{internshipId}/certificate")
    public ResponseEntity<Resource> getMyCertificate(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long internshipId
    ) throws IOException {
        Resource resource = internshipService.getCertificateResource(internshipId, getStudentId(principal));
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }

    @GetMapping("/dashboard")
    public DashboardResponse getMyDashboard(@AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.getDashboard(getStudentId(principal));
    }

    @GetMapping("/recommendations")
    public List<String> getMyRecommendations(@AuthenticationPrincipal UserPrincipal principal) {
        return dashboardService.getRecommendations(getStudentId(principal));
    }

    @PostMapping("/contact-change/request-otp")
    public ContactChangeResponse requestContactChangeOtp(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ContactChangeRequest request
    ) {
        return contactVerificationService.requestContactChange(getStudentId(principal), request);
    }

    @PostMapping("/contact-change/verify-otp")
    public ContactChangeResponse verifyContactChangeOtp(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ContactVerifyRequest request
    ) {
        return contactVerificationService.verifyContactChange(getStudentId(principal), request);
    }
}

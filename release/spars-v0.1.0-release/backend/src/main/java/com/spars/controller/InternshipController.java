package com.spars.controller;

import com.spars.dto.InternshipDto;
import com.spars.entity.UserRole;
import com.spars.security.AccessControlHelper;
import com.spars.security.UserPrincipal;
import com.spars.service.InternshipService;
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
import java.util.List;

@RestController
@RequestMapping("/api")
public class InternshipController {

    private final InternshipService internshipService;
    private final AccessControlHelper accessControlHelper;

    public InternshipController(InternshipService internshipService, AccessControlHelper accessControlHelper) {
        this.internshipService = internshipService;
        this.accessControlHelper = accessControlHelper;
    }

    @GetMapping("/students/{studentId}/internships")
    public List<InternshipDto> listInternships(
            @PathVariable Long studentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return internshipService.listByStudentId(studentId);
    }

    @PostMapping("/students/{studentId}/internships")
    @ResponseStatus(HttpStatus.CREATED)
    public InternshipDto createInternship(
            @PathVariable Long studentId,
            @Valid @RequestBody InternshipDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        accessControlHelper.verifyStudentAccess(studentId, principal);
        return internshipService.create(studentId, dto);
    }

    @PutMapping("/internships/{internshipId}")
    public InternshipDto updateInternship(
            @PathVariable Long internshipId,
            @Valid @RequestBody InternshipDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        return internshipService.update(internshipId, enforceStudentId, dto);
    }

    @DeleteMapping("/internships/{internshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInternship(
            @PathVariable Long internshipId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        internshipService.delete(internshipId, enforceStudentId);
    }

    @PostMapping("/internships/{internshipId}/certificate")
    public InternshipDto uploadCertificate(
            @PathVariable Long internshipId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        return internshipService.uploadCertificate(internshipId, enforceStudentId, file);
    }

    @GetMapping("/internships/{internshipId}/certificate")
    public ResponseEntity<Resource> getCertificate(
            @PathVariable Long internshipId,
            @AuthenticationPrincipal UserPrincipal principal
    ) throws IOException {
        Long enforceStudentId = accessControlHelper.getEnforceStudentId(principal);
        Resource resource = internshipService.getCertificateResource(internshipId, enforceStudentId);
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
}

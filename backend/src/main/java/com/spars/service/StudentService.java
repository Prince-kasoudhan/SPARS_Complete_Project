package com.spars.service;

import com.spars.dto.AuthResponse;
import com.spars.dto.LoginRequest;
import com.spars.dto.StudentCreateRequest;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.exception.BadRequestException;
import com.spars.exception.ConflictException;
import com.spars.exception.ResourceNotFoundException;
import com.spars.exception.UnauthorizedException;
import com.spars.repository.StudentRepository;
import com.spars.event.StudentRegisteredEvent;
import com.spars.security.JwtService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class StudentService {

    private final StudentRepository repo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;

    public StudentService(
            StudentRepository repo,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<Student> findAll() {
        return repo.findAll();
    }

    @Transactional(readOnly = true)
    public Student findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Student not found: " + id));
    }

    @Transactional(readOnly = true)
    public Student findByEmail(String email) {
        return repo.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with email: " + email));
    }

    @Transactional
    public Student create(StudentCreateRequest r) {
        String normalizedEmail = r.email().trim().toLowerCase();
        if (repo.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email is already registered: " + normalizedEmail);
        }
        Student s = new Student();
        s.setFullName(r.fullName().trim());
        s.setEmail(normalizedEmail);
        s.setPhone(r.phone() != null ? r.phone().trim() : null);
        s.setRole(UserRole.STUDENT);
        s.setStatus(AccountStatus.ACTIVE);
        s.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        return repo.save(s);
    }

    @Transactional
    public AuthResponse register(StudentRegisterRequest r) {
        if (r.confirmPassword() != null && !r.password().equals(r.confirmPassword())) {
            throw new BadRequestException("Password and confirmation password do not match");
        }

        String normalizedEmail = r.email().trim().toLowerCase();
        if (repo.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email is already registered: " + normalizedEmail);
        }

        Student s = new Student();
        s.setFullName(r.fullName().trim());
        s.setEmail(normalizedEmail);
        s.setPhone(r.phone() != null ? r.phone().trim() : null);
        s.setRole(UserRole.STUDENT); // Public registration strictly assigns STUDENT role
        s.setStatus(AccountStatus.ACTIVE);
        s.setPasswordHash(passwordEncoder.encode(r.password()));
        Student saved = repo.save(s);

        auditLogService.recordAction("STUDENT_REGISTERED", normalizedEmail, "Student#" + saved.getId(), "Student account registered");

        eventPublisher.publishEvent(new StudentRegisteredEvent(saved.getId(), saved.getFullName(), saved.getEmail()));

        String token = jwtService.generateToken(saved.getId(), saved.getEmail(), saved.getRole());
        return new AuthResponse(token, saved.getId(), saved.getFullName(), saved.getEmail(), saved.getPhone(), saved.getRole(), saved.getStatus());
    }

    public AuthResponse login(LoginRequest r) {
        String normalizedEmail = r.email().trim().toLowerCase();
        Student student = repo.findByEmail(normalizedEmail).orElse(null);

        if (student == null || !passwordEncoder.matches(r.password(), student.getPasswordHash())) {
            auditLogService.recordAction("LOGIN_FAILED", normalizedEmail, "Auth", "Failed login attempt: invalid credentials");
            throw new UnauthorizedException("Invalid email or password");
        }

        if (student.getStatus() == AccountStatus.SUSPENDED) {
            auditLogService.recordAction("LOGIN_BLOCKED", normalizedEmail, "Student#" + student.getId(), "Blocked login attempt: account is suspended");
            throw new UnauthorizedException("Account is suspended. Please contact system administrator.");
        }

        if (student.getRole() == UserRole.ADMIN) {
            auditLogService.recordAction("ADMIN_LOGIN", normalizedEmail, "Admin#" + student.getId(), "Administrator login successful");
        } else {
            auditLogService.recordAction("STUDENT_LOGIN", normalizedEmail, "Student#" + student.getId(), "Student login successful");
        }

        String token = jwtService.generateToken(student.getId(), student.getEmail(), student.getRole());
        return new AuthResponse(token, student.getId(), student.getFullName(), student.getEmail(), student.getPhone(), student.getRole(), student.getStatus());
    }

    @Transactional
    public Student updateProfile(Long id, String fullName, String phone) {
        return updateProfile(id, fullName, phone, null, false);
    }

    @Transactional
    public Student updateProfile(Long id, String fullName, String phone, String bio) {
        return updateProfile(id, fullName, phone, bio, false);
    }

    @Transactional
    public Student updateProfile(Long id, String fullName, String phone, String bio, boolean isAdminOverride) {
        Student s = findById(id);
        if (fullName != null && !fullName.isBlank()) {
            String trimmedName = fullName.trim();
            if (!trimmedName.equalsIgnoreCase(s.getFullName())) {
                if (!isAdminOverride && s.getLastNameChangeAt() != null) {
                    java.time.LocalDateTime allowedAfter = s.getLastNameChangeAt().plusHours(24);
                    if (allowedAfter.isAfter(java.time.LocalDateTime.now())) {
                        long hoursRemaining = java.time.Duration.between(java.time.LocalDateTime.now(), allowedAfter).toHours();
                        long minutesRemaining = java.time.Duration.between(java.time.LocalDateTime.now(), allowedAfter).toMinutes() % 60;
                        String timeMsg = hoursRemaining > 0
                                ? hoursRemaining + " hour(s) and " + minutesRemaining + " minute(s)"
                                : Math.max(1, minutesRemaining) + " minute(s)";
                        throw new BadRequestException("Full name can only be changed once per rolling 24 hours. Please wait " + timeMsg + " before updating again.");
                    }
                }
                s.setFullName(trimmedName);
                if (!isAdminOverride) {
                    s.setLastNameChangeAt(java.time.LocalDateTime.now());
                }
            }
        }
        if (phone != null) {
            String trimmedPhone = phone.trim();
            if (!isAdminOverride && s.getPhone() != null && !s.getPhone().isBlank() && !s.getPhone().equals(trimmedPhone)) {
                throw new BadRequestException("Changing registered contact phone number requires OTP verification. Please use the contact verification flow.");
            }
            s.setPhone(trimmedPhone);
        }
        if (bio != null) {
            s.setBio(bio.trim());
        }
        return repo.save(s);
    }

    @Transactional(readOnly = true)
    public Page<Student> searchStudents(String query, Pageable pageable) {
        return searchStudents(query, null, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Student> searchStudents(
            String query,
            AccountStatus status,
            Boolean profileCompleted,
            String assessmentFilter,
            Pageable pageable
    ) {
        return searchStudents(query, status, profileCompleted, assessmentFilter, null, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Student> searchStudents(
            String query,
            AccountStatus status,
            Boolean profileCompleted,
            String assessmentFilter,
            String dataQualityFilter,
            String domainFilter,
            Pageable pageable
    ) {
        String trimmedQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        String trimmedAssessment = (assessmentFilter != null && !assessmentFilter.isBlank()) ? assessmentFilter.trim().toUpperCase() : null;
        String trimmedQuality = (dataQualityFilter != null && !dataQualityFilter.isBlank()) ? dataQualityFilter.trim().toUpperCase() : null;
        String trimmedDomain = (domainFilter != null && !domainFilter.isBlank()) ? domainFilter.trim() : null;
        return repo.searchStudentsWithFilters(UserRole.STUDENT, trimmedQuery, status, profileCompleted, trimmedAssessment, trimmedQuality, trimmedDomain, pageable);
    }

    @Transactional
    public Student updateStatusByAdmin(Long studentId, AccountStatus newStatus, String adminEmail) {
        Student s = findById(studentId);
        AccountStatus oldStatus = s.getStatus();
        s.setStatus(newStatus);
        Student updated = repo.save(s);
        auditLogService.recordAction(
                "STUDENT_STATUS_CHANGED",
                adminEmail,
                "Student#" + studentId,
                "Status transitioned from " + oldStatus + " to " + newStatus
        );
        return updated;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        long totalStudents = repo.countByRole(UserRole.STUDENT);
        long activeStudents = repo.countByRoleAndStatus(UserRole.STUDENT, AccountStatus.ACTIVE);
        long suspendedStudents = repo.countByRoleAndStatus(UserRole.STUDENT, AccountStatus.SUSPENDED);
        long incompleteProfiles = repo.countIncompleteProfiles(UserRole.STUDENT);
        long completeProfiles = repo.countCompleteProfiles(UserRole.STUDENT);
        long assessedStudents = repo.countAssessedStudents(UserRole.STUDENT);
        long notAssessedStudents = Math.max(0, totalStudents - assessedStudents);

        summary.put("totalStudents", totalStudents);
        summary.put("activeStudents", activeStudents);
        summary.put("suspendedStudents", suspendedStudents);
        summary.put("incompleteProfiles", incompleteProfiles);
        summary.put("completeProfiles", completeProfiles);
        summary.put("assessedStudents", assessedStudents);
        summary.put("notAssessedStudents", notAssessedStudents);
        return summary;
    }
}

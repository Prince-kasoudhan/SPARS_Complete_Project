package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.*;
import com.spars.entity.AccountStatus;
import com.spars.entity.Internship;
import com.spars.entity.SkillProfile;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.entity.ContactType;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.Map;
import com.spars.entity.Skill;
import com.spars.repository.SkillRepository;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AdminAndSelfServiceApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private com.spars.repository.AcademicRecordRepository academicRepo;

    @Autowired
    private com.spars.repository.SkillProfileRepository skillRepo;

    @Autowired
    private com.spars.repository.StudentProjectRepository projectRepo;

    @Autowired
    private com.spars.repository.InternshipRepository internshipRepo;

    @Autowired
    private com.spars.repository.AuditLogRepository auditLogRepo;

    @Autowired
    private com.spars.repository.ContactVerificationOtpRepository otpRepo;

    @Autowired
    private com.spars.service.OtpDeliveryService otpDeliveryService;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private String studentToken;
    private Long studentId;
    private String adminToken;

    @BeforeEach
    void setup() throws Exception {
        otpRepo.deleteAll();
        auditLogRepo.deleteAll();
        academicRepo.deleteAll();
        skillRepo.deleteAll();
        projectRepo.deleteAll();
        internshipRepo.deleteAll();
        studentRepo.deleteAll();

        // 1. Create student
        StudentRegisterRequest reg = new StudentRegisterRequest("Jane Student", "jane@example.com", "StudentPass123!", "1234567890");
        String res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        this.studentToken = objectMapper.readTree(res).get("token").asText();
        this.studentId = objectMapper.readTree(res).get("id").asLong();

        // 2. Create admin
        Student admin = new Student();
        admin.setFullName("Super Admin");
        admin.setEmail("admin-api@spars.edu");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        studentRepo.save(admin);

        LoginRequest adminLogin = new LoginRequest("admin-api@spars.edu", "AdminPass123!");
        String adminRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminLogin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        this.adminToken = objectMapper.readTree(adminRes).get("token").asText();
    }

    @Test
    void testStudentSelfServiceProfileAndRecords() throws Exception {
        // 1. GET /api/students/me
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(studentId))
                .andExpect(jsonPath("$.email").value("jane@example.com"));

        // 2. PUT /api/students/me with bio
        StudentUpdateRequest updateReq = new StudentUpdateRequest("Jane Updated", "1234567890", "Passionate software engineer and open-source contributor.");
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Jane Updated"))
                .andExpect(jsonPath("$.phone").value("1234567890"))
                .andExpect(jsonPath("$.bio").value("Passionate software engineer and open-source contributor."));

        // 2b. GET /api/students/me confirms bio persistence
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Passionate software engineer and open-source contributor."));

        // 3. Academic upsert via /api/students/me/academic
        AcademicRecordDto academicDto = new AcademicRecordDto(
                null, "jane.college@spars.edu", false, true, 88.5, "Science",
                false, null, null, 8.5, 8.7, 92.0, 0
        );
        mockMvc.perform(put("/api/students/me/academic")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(academicDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeEmail").value("jane.college@spars.edu"))
                .andExpect(jsonPath("$.lastAcademicYearCgpa").value(8.7));

        // 4. Skills upsert via /api/students/me/skills
        SkillProfileDto skillDto = new SkillProfileDto(
                null, true, "https://leetcode.com/u/jane_dev", 120, "Java, Spring, Python", SkillProfile.SkillLevel.INTERMEDIATE
        );
        mockMvc.perform(put("/api/students/me/skills")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(skillDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leetCodeQuestionsSolved").value(120))
                .andExpect(jsonPath("$.skillLevel").value("INTERMEDIATE"));

        // 5. Project create via /api/students/me/projects
        StudentProjectDto projectDto = new StudentProjectDto(
                null, "SPARS Portal", "React, Spring, Docker", "Student analysis engine", "https://github.com/test/spars"
        );
        mockMvc.perform(post("/api/students/me/projects")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(projectDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectName").value("SPARS Portal"));

        // 6. Logout
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));
    }

    @Test
    void testAdminManagementAndStatusSuspension() throws Exception {
        // 1. Admin dashboard summary
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andExpect(jsonPath("$.activeStudents").value(1))
                .andExpect(jsonPath("$.suspendedStudents").value(0))
                .andExpect(jsonPath("$.incompleteProfiles").isNumber())
                .andExpect(jsonPath("$.completeProfiles").isNumber())
                .andExpect(jsonPath("$.assessedStudents").isNumber())
                .andExpect(jsonPath("$.notAssessedStudents").isNumber());

        // 2. Search students by query
        mockMvc.perform(get("/api/admin/students?q=Jane")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].email").value("jane@example.com"));

        // 2a. Search for non-existent student returns empty list (no mock records)
        mockMvc.perform(get("/api/admin/students?q=NonExistentStudent12345")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));

        // 2b. Filter by status ACTIVE
        mockMvc.perform(get("/api/admin/students?status=ACTIVE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        // 2c. Filter by status SUSPENDED returns 0 initially
        mockMvc.perform(get("/api/admin/students?status=SUSPENDED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        // 3. Admin transitions student to SUSPENDED
        StatusUpdateRequest suspendReq = new StatusUpdateRequest(AccountStatus.SUSPENDED);
        mockMvc.perform(patch("/api/admin/students/" + studentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(suspendReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"));

        // 4. Suspended student is rejected from logging in
        LoginRequest studentLogin = new LoginRequest("jane@example.com", "StudentPass123!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(studentLogin)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is suspended. Please contact system administrator."));

        // 5. Audit logs verify actions were tracked
        mockMvc.perform(get("/api/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").isNumber());
    }

    @Test
    void testBioValidationAndOwnership() throws Exception {
        // Bio exceeding 500 characters should be rejected with 400 Bad Request
        String excessiveBio = "A".repeat(501);
        StudentUpdateRequest invalidReq = new StudentUpdateRequest("Jane Valid", "9988776655", excessiveBio);
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest());

        // Unauthenticated update rejected with 401
        StudentUpdateRequest validReq = new StudentUpdateRequest("Jane Valid", "9988776655", "Short bio");
        mockMvc.perform(put("/api/students/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testAvatarUploadServingPersistenceAndRemovalFlow() throws Exception {
        // 1. Unauthorized upload attempt
        byte[] validJpegBytes = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 0x4A, 0x46, 0x49, 0x46, 0, 1 };
        org.springframework.mock.web.MockMultipartFile unauthFile = new org.springframework.mock.web.MockMultipartFile(
                "file", "avatar.jpg", "image/jpeg", validJpegBytes
        );
        mockMvc.perform(multipart("/api/students/me/avatar").file(unauthFile))
                .andExpect(status().isUnauthorized());

        // 2. Reject disallowed file type (.pdf)
        org.springframework.mock.web.MockMultipartFile pdfFile = new org.springframework.mock.web.MockMultipartFile(
                "file", "doc.pdf", "application/pdf", new byte[] { '%', 'P', 'D', 'F', '-', '1', '.', '4', 0, 0, 0, 0 }
        );
        mockMvc.perform(multipart("/api/students/me/avatar")
                        .file(pdfFile)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest());

        // 3. Reject executable disguised as image (.exe magic bytes with .png extension)
        byte[] exeDisguisedBytes = new byte[] { 0x4D, 0x5A, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00 };
        org.springframework.mock.web.MockMultipartFile malwareFile = new org.springframework.mock.web.MockMultipartFile(
                "file", "exploit.png", "image/png", exeDisguisedBytes
        );
        mockMvc.perform(multipart("/api/students/me/avatar")
                        .file(malwareFile)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest());

        // 4. Reject oversized image (> 10 MB)
        byte[] oversizedBytes = new byte[10 * 1024 * 1024 + 100];
        oversizedBytes[0] = (byte) 0xFF;
        oversizedBytes[1] = (byte) 0xD8;
        oversizedBytes[2] = (byte) 0xFF;
        org.springframework.mock.web.MockMultipartFile hugeFile = new org.springframework.mock.web.MockMultipartFile(
                "file", "huge.jpg", "image/jpeg", oversizedBytes
        );
        mockMvc.perform(multipart("/api/students/me/avatar")
                        .file(hugeFile)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isBadRequest());

        // 5. Valid JPEG upload
        String uploadRes = mockMvc.perform(multipart("/api/students/me/avatar")
                        .file(unauthFile)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").isString())
                .andReturn().getResponse().getContentAsString();

        String jpegAvatarUrl = objectMapper.readTree(uploadRes).get("avatarUrl").asText();

        // 6. Persistence check via GET /api/students/me
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(jpegAvatarUrl));

        // 7. Secure public serving of avatar image
        mockMvc.perform(get(jpegAvatarUrl))
                .andExpect(status().isOk())
                .andExpect(status().isOk());

        // 8. Replace avatar with valid PNG
        byte[] validPngBytes = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13 };
        org.springframework.mock.web.MockMultipartFile pngFile = new org.springframework.mock.web.MockMultipartFile(
                "file", "avatar.png", "image/png", validPngBytes
        );
        String replaceRes = mockMvc.perform(multipart("/api/students/me/avatar")
                        .file(pngFile)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").isString())
                .andReturn().getResponse().getContentAsString();

        String pngAvatarUrl = objectMapper.readTree(replaceRes).get("avatarUrl").asText();

        // Old JPEG file should now be cleaned up and return 404
        mockMvc.perform(get(jpegAvatarUrl))
                .andExpect(status().isNotFound());

        // New PNG file is served successfully
        mockMvc.perform(get(pngAvatarUrl))
                .andExpect(status().isOk());

        // 9. Unauthorized deletion attempt
        mockMvc.perform(delete("/api/students/me/avatar"))
                .andExpect(status().isUnauthorized());

        // 10. Authenticated deletion
        mockMvc.perform(delete("/api/students/me/avatar")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Profile picture removed successfully"));

        // Deleted PNG file is cleaned up and returns 404
        mockMvc.perform(get(pngAvatarUrl))
                .andExpect(status().isNotFound());

        // Persistence verified: avatarUrl is now null
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").isEmpty());
    }

    @Test
    void testPhase3DataQualityAndDashboardAnalytics() throws Exception {
        // 1. Unauthorized admin API access should fail
        mockMvc.perform(get("/api/admin/data-quality"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/data-quality")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // 2. Authorized Admin GET /api/admin/data-quality
        mockMvc.perform(get("/api/admin/data-quality")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andExpect(jsonPath("$.incompleteProfiles").value(1))
                .andExpect(jsonPath("$.completeProfiles").value(0))
                .andExpect(jsonPath("$.completenessRatePercentage").value(0.0))
                .andExpect(jsonPath("$.issues").isArray())
                .andExpect(jsonPath("$.summaryCounts.missingAcademics").value(1))
                .andExpect(jsonPath("$.summaryCounts.missingSkills").value(1))
                .andExpect(jsonPath("$.summaryCounts.invalidAcademics").value(0));

        // 3. Authorized Admin GET /api/admin/dashboard enriched analytics
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andExpect(jsonPath("$.readinessScoreDistribution").isArray())
                .andExpect(jsonPath("$.careerDomainDistribution").isArray())
                .andExpect(jsonPath("$.missingDataCategories").isArray())
                .andExpect(jsonPath("$.dataQualityOverview.invalidAcademicRecords").value(0))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.credentials").doesNotExist());

        // 4. Test directory filtering by dataQualityFilter
        // Jane Student has missing academics -> should be returned
        mockMvc.perform(get("/api/admin/students")
                        .param("dataQualityFilter", "MISSING_ACADEMICS")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("jane@example.com"))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());

        // Invalid academics filter -> should return 0 records cleanly
        mockMvc.perform(get("/api/admin/students")
                        .param("dataQualityFilter", "INVALID_ACADEMICS")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content").isEmpty());

        // 5. Test completeness synchronization when student enters full data
        AcademicRecordDto academicDto = new AcademicRecordDto(
                null, "jane.college@spars.edu", false, true, 88.0, "Science",
                false, null, null, 8.5, 8.7, 90.0, 0
        );
        mockMvc.perform(put("/api/students/me/academic")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(academicDto)))
                .andExpect(status().isOk());

        SkillProfileDto skillDto = new SkillProfileDto(
                null, true, "https://leetcode.com/janestudent", 45, "Java, Spring Boot", SkillProfile.SkillLevel.INTERMEDIATE
        );
        mockMvc.perform(put("/api/students/me/skills")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(skillDto)))
                .andExpect(status().isOk());

        // Jane Student now has Personal + Academic + Skills -> profileCompleted must be TRUE!
        mockMvc.perform(get("/api/admin/data-quality")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andExpect(jsonPath("$.completeProfiles").value(1))
                .andExpect(jsonPath("$.incompleteProfiles").value(0))
                .andExpect(jsonPath("$.completenessRatePercentage").value(100.0))
                .andExpect(jsonPath("$.summaryCounts.missingAcademics").value(0));
    }

    @Test
    void testPhase4StudentDashboardAndDataIsolation() throws Exception {
        // 1. Verify authenticated student can access their own dashboard via /api/students/me/dashboard
        mockMvc.perform(get("/api/students/me/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.email").value("jane@example.com"))
                .andExpect(jsonPath("$.metrics").exists())
                .andExpect(jsonPath("$.readinessDetails").exists())
                .andExpect(jsonPath("$.readinessDetails.isAssessed").value(false))
                .andExpect(jsonPath("$.readinessDetails.readinessBand").value("NOT_ASSESSED"))
                .andExpect(jsonPath("$.readinessDetails.readinessExplanation").isNotEmpty());

        // 2. Register Student 2
        StudentRegisterRequest student2Req = new StudentRegisterRequest("Bob Student", "bob@spars.edu", "BobPassword123!", "9876543211");
        String reg2Resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(student2Req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String student2Token = objectMapper.readTree(reg2Resp).get("token").asText();

        // 3. Student 2 attempts to access Student 1's dashboard via /api/students/{id}/dashboard -> MUST return 403 Forbidden
        mockMvc.perform(get("/api/students/" + studentId + "/dashboard")
                        .header("Authorization", "Bearer " + student2Token))
                .andExpect(status().isForbidden());

        // 4. Student 1 accesses /api/students/{id}/dashboard (their own ID) -> 200 OK
        mockMvc.perform(get("/api/students/" + studentId + "/dashboard")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.id").value(studentId));

        // 5. Complete an assessment quiz for Java
        List<Skill> javaSkills = skillRepository.findAll();
        Skill javaSkill = javaSkills.stream()
                .filter(s -> "Java".equalsIgnoreCase(s.getSkillName()))
                .findFirst().orElse(null);

        if (javaSkill != null) {
            Map<Integer, Integer> answers = Map.of(0, 1, 1, 1, 2, 2, 3, 1, 4, 2); // all correct (100%)
            AssessmentSubmissionRequest quizSub = new AssessmentSubmissionRequest(javaSkill.getId(), answers);

            mockMvc.perform(post("/api/assessments")
                            .header("Authorization", "Bearer " + studentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(quizSub)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.percentage").value(100.0))
                    .andExpect(jsonPath("$.passed").value(true));

            // 6. After assessment, /api/students/me/dashboard reflects assessed state
            mockMvc.perform(get("/api/students/me/dashboard")
                            .header("Authorization", "Bearer " + studentToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.readinessDetails.isAssessed").value(true))
                    .andExpect(jsonPath("$.readinessDetails.readinessScore").isNumber())
                    .andExpect(jsonPath("$.readinessDetails.keyStrengths").isArray());
        }
    }

    @Test
    void testDisplayNameChangeRollingCooldownRateLimit() throws Exception {
        // 1. Initial state: lastNameChangeAt should be null
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Jane Student"))
                .andExpect(jsonPath("$.lastNameChangeAt").doesNotExist());

        // 2. First name change: "Jane Student" -> "Jane Cooper" -> Should succeed (200 OK)
        StudentUpdateRequest update1 = new StudentUpdateRequest("Jane Cooper", "1234567890", "First bio update");
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Jane Cooper"))
                .andExpect(jsonPath("$.lastNameChangeAt").isNotEmpty());

        // 3. Second immediate name change: "Jane Cooper" -> "Jane Doe" -> Must be rejected (400 Bad Request)
        StudentUpdateRequest update2 = new StudentUpdateRequest("Jane Doe", "1234567890", "Trying to change name again");
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Full name can only be changed once per rolling 24 hours")));

        // 4. Update bio while keeping the same name and registered phone -> Must succeed (200 OK)
        StudentUpdateRequest updateBioOnly = new StudentUpdateRequest("Jane Cooper", "1234567890", "Bio changed without changing name");
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateBioOnly)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Jane Cooper"))
                .andExpect(jsonPath("$.phone").value("1234567890"))
                .andExpect(jsonPath("$.bio").value("Bio changed without changing name"));

        // 5. Admin updates student's name to "Jane Admin-Set" -> Must succeed due to admin override (200 OK)
        StudentUpdateRequest adminOverrideUpdate = new StudentUpdateRequest("Jane Admin-Set", "9998887777", "Admin corrected name");
        mockMvc.perform(put("/api/admin/students/" + studentId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminOverrideUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Jane Admin-Set"));
    }

    @Test
    void testDirectPhoneChangeWithoutOtpIsBlocked() throws Exception {
        StudentUpdateRequest directChange = new StudentUpdateRequest("Jane Student", "9998887777", "Attempting direct phone change");
        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(directChange)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("requires OTP verification")));
    }

    @Test
    void testEmailVerificationOtpFlow() throws Exception {
        // 1. Request OTP for changing email to "jane.new@spars.edu"
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "jane.new@spars.edu");
        mockMvc.perform(post("/api/students/me/contact-change/request-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactType").value("EMAIL"))
                .andExpect(jsonPath("$.newContact").value("jane.new@spars.edu"))
                .andExpect(jsonPath("$.currentContactMasked").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(300))
                .andExpect(jsonPath("$.providerConfigured").isBoolean());

        // 2. Requesting immediately again should trigger 60s resend cooldown
        mockMvc.perform(post("/api/students/me/contact-change/request-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("seconds before requesting another verification code")));

        // 3. Submit wrong OTP -> 400 Bad Request
        ContactVerifyRequest badVerify = new ContactVerifyRequest(ContactType.EMAIL, "jane.new@spars.edu", "000000");
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badVerify)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("2 attempt(s) remaining")));

        // 4. Retrieve the actual dispatched OTP code
        String actualCode = otpDeliveryService.getLastDeliveredCodeForTesting("jane@example.com");
        org.junit.jupiter.api.Assertions.assertNotNull(actualCode);

        // 5. Submit correct OTP code -> 200 OK, returns newToken and success
        ContactVerifyRequest goodVerify = new ContactVerifyRequest(ContactType.EMAIL, "jane.new@spars.edu", actualCode);
        String verifyRes = mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goodVerify)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.newContact").value("jane.new@spars.edu"))
                .andExpect(jsonPath("$.newToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String newToken = objectMapper.readTree(verifyRes).get("newToken").asText();

        // 6. Confirm GET /api/students/me reflects updated email with the new active token
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jane.new@spars.edu"));
    }

    @Test
    void testPhoneVerificationOtpFlow() throws Exception {
        // 1. Request OTP for changing phone to "+1 555-0199"
        ContactChangeRequest req = new ContactChangeRequest(ContactType.PHONE, "+1 555-0199");
        mockMvc.perform(post("/api/students/me/contact-change/request-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactType").value("PHONE"))
                .andExpect(jsonPath("$.newContact").value("+1 555-0199"));

        // 2. Fetch code
        String actualCode = otpDeliveryService.getLastDeliveredCodeForTesting("1234567890");
        org.junit.jupiter.api.Assertions.assertNotNull(actualCode);

        // 3. Verify OTP
        ContactVerifyRequest goodVerify = new ContactVerifyRequest(ContactType.PHONE, "+1 555-0199", actualCode);
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goodVerify)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.newContact").value("+1 555-0199"));

        // 4. Confirm GET /api/students/me reflects updated phone
        mockMvc.perform(get("/api/students/me")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+1 555-0199"));
    }

    @Test
    void testOtpAttemptLimitExceeded() throws Exception {
        ContactChangeRequest req = new ContactChangeRequest(ContactType.EMAIL, "jane.attempts@spars.edu");
        mockMvc.perform(post("/api/students/me/contact-change/request-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        // Attempt 1: wrong code
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContactVerifyRequest(ContactType.EMAIL, "jane.attempts@spars.edu", "111111"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("2 attempt(s) remaining")));

        // Attempt 2: wrong code
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContactVerifyRequest(ContactType.EMAIL, "jane.attempts@spars.edu", "222222"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("1 attempt(s) remaining")));

        // Attempt 3: wrong code -> exhausts attempts
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContactVerifyRequest(ContactType.EMAIL, "jane.attempts@spars.edu", "333333"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Maximum attempts reached")));

        // Attempt 4: even with valid code, blocked because attempts are exhausted
        String actualCode = otpDeliveryService.getLastDeliveredCodeForTesting("jane@example.com");
        mockMvc.perform(post("/api/students/me/contact-change/verify-otp")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContactVerifyRequest(ContactType.EMAIL, "jane.attempts@spars.edu", actualCode))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Maximum verification attempts exceeded")));
    }
}

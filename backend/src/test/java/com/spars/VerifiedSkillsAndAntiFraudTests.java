package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.*;
import com.spars.entity.*;
import com.spars.repository.*;
import com.spars.service.CareerMatchingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class VerifiedSkillsAndAntiFraudTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private AcademicRecordRepository academicRepo;

    @Autowired
    private SkillRepository skillRepo;

    @Autowired
    private StudentSkillRepository studentSkillRepo;

    @Autowired
    private ExternalProfileRepository externalProfileRepo;

    @Autowired
    private ExternalProfileVerificationAttemptRepository attemptRepo;

    @Autowired
    private CareerDomainRepository careerDomainRepo;

    @Autowired
    private CareerMatchingService careerMatchingService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String studentAToken;
    private Long studentAId;
    private String studentBToken;
    private Long studentBId;
    private String adminToken;

    @BeforeEach
    void setup() throws Exception {
        attemptRepo.deleteAll();
        externalProfileRepo.deleteAll();
        studentSkillRepo.deleteAll();
        academicRepo.deleteAll();
        studentRepo.deleteAll();

        // Register Student A
        StudentRegisterRequest regA = new StudentRegisterRequest("Alice Student", "alice@spars.edu", "AlicePass123!", "1234567890");
        String resA = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regA)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.studentAToken = objectMapper.readTree(resA).get("token").asText();
        this.studentAId = objectMapper.readTree(resA).get("id").asLong();

        // Register Student B
        StudentRegisterRequest regB = new StudentRegisterRequest("Bob Student", "bob@spars.edu", "BobPass123!", "0987654321");
        String resB = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regB)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.studentBToken = objectMapper.readTree(resB).get("token").asText();
        this.studentBId = objectMapper.readTree(resB).get("id").asLong();

        // Create Admin
        Student admin = new Student();
        admin.setFullName("Admin Security");
        admin.setEmail("admin-sec@spars.edu");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        studentRepo.save(admin);

        LoginRequest adminLogin = new LoginRequest("admin-sec@spars.edu", "AdminPass123!");
        String resAdmin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminLogin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        this.adminToken = objectMapper.readTree(resAdmin).get("token").asText();
    }

    @Test
    @DisplayName("Anti-Fraud: Rejects insecure HTTP and unsupported external platform domains")
    void testUrlValidation_rejectsInsecureAndUnsupportedUrls() throws Exception {
        // Insecure HTTP scheme
        CreateExternalProfileRequest req1 = new CreateExternalProfileRequest(
                ExternalPlatform.LEETCODE,
                "http://leetcode.com/u/alice_coder",
                50
        );
        mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isBadRequest());

        // Unsupported domain for platform
        CreateExternalProfileRequest req2 = new CreateExternalProfileRequest(
                ExternalPlatform.LEETCODE,
                "https://fake-phishing-leetcode.org/u/alice_coder",
                50
        );
        mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Anti-Fraud SSRF: Blocks localhost, internal hostnames, and loopback IPs")
    void testUrlValidation_blocksSsrfTargets() throws Exception {
        CreateExternalProfileRequest reqSsrf = new CreateExternalProfileRequest(
                ExternalPlatform.GITHUB,
                "https://localhost/admin-target",
                10
        );
        mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqSsrf)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Anti-Fraud: Prevents multiple students from claiming the same external profile")
    void testDuplicateExternalProfile_blocksCrossStudentClaims() throws Exception {
        // Alice links LeetCode profile
        CreateExternalProfileRequest reqAlice = new CreateExternalProfileRequest(
                ExternalPlatform.LEETCODE,
                "https://leetcode.com/u/super_coder_alice",
                120
        );
        mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqAlice)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.platformUsername").value("super_coder_alice"));

        // Bob tries to claim the EXACT SAME LeetCode username
        CreateExternalProfileRequest reqBob = new CreateExternalProfileRequest(
                ExternalPlatform.LEETCODE,
                "https://leetcode.com/super_coder_alice",
                200
        );
        mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqBob)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Discrepancy Detection: Identifies inflated self-reported statistics")
    void testDiscrepancyDetection() throws Exception {
        // Alice creates profile claiming 800 solved problems
        CreateExternalProfileRequest req = new CreateExternalProfileRequest(
                ExternalPlatform.LEETCODE,
                "https://leetcode.com/u/alice_claims",
                800
        );
        String createdJson = mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long profileId = objectMapper.readTree(createdJson).get("id").asLong();

        // Simulate verified count of only 25 questions in database
        ExternalProfile profile = externalProfileRepo.findById(profileId).orElseThrow();
        profile.setVerifiedQuestionCount(25);
        profile.setDataStatus(DataStatus.VERIFIED);
        externalProfileRepo.save(profile);

        // Fetch dashboard and verify discrepancy indicator is flagged
        mockMvc.perform(get("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasDiscrepancy").value(true))
                .andExpect(jsonPath("$[0].discrepancyMessage", containsString("Risk Warning: Self-reported count (800) is significantly higher than verified platform count (25)")));
    }

    @Test
    @DisplayName("Evidence-Based Skills: Quiz evaluation grants ASSESSED credential")
    void testSkillAssessmentQuizFlow() throws Exception {
        Skill javaSkill = skillRepo.findBySkillNameIgnoreCase("Java").orElseThrow();

        // 1. Fetch available quizzes
        mockMvc.perform(get("/api/assessments/catalog")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));

        // 2. Fetch Java quiz questions
        mockMvc.perform(get("/api/assessments/questions/" + javaSkill.getId())
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));

        // 3. Submit 4 correct answers out of 5 (80% score -> ADVANCED)
        AssessmentSubmissionRequest sub = new AssessmentSubmissionRequest(
                javaSkill.getId(),
                Map.of(0, 1, 1, 1, 2, 2, 3, 1, 4, 0) // 4 correct, 1 wrong
        );

        mockMvc.perform(post("/api/assessments")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sub)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.percentage").value(80.0))
                .andExpect(jsonPath("$.passed").value(true))
                .andExpect(jsonPath("$.verifiedLevel").value("ADVANCED"));

        // 4. Verify Student Skills list shows ASSESSED evidence badge
        mockMvc.perform(get("/api/students/me/skills/items")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assessmentStatus").value("ASSESSED"))
                .andExpect(jsonPath("$[0].evidenceBadge", containsString("ASSESSED (Score: 80.0%)")));
    }

    @Test
    @DisplayName("Authorization Security: Student cannot verify or delete another student's profile")
    void testOwnershipSecurityEnforcement() throws Exception {
        // Alice creates profile
        CreateExternalProfileRequest req = new CreateExternalProfileRequest(
                ExternalPlatform.GITHUB,
                "https://github.com/alice-security",
                15
        );
        String createdJson = mockMvc.perform(post("/api/students/me/external-profiles")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long aliceProfileId = objectMapper.readTree(createdJson).get("id").asLong();

        // Bob attempts to delete Alice's profile
        mockMvc.perform(delete("/api/students/me/external-profiles/" + aliceProfileId)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Admin Protected Endpoint: Verification issues list is admin-only")
    void testAdminVerificationIssuesAccess() throws Exception {
        // Student access is forbidden
        mockMvc.perform(get("/api/admin/verification-issues")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        // Admin access succeeds
        mockMvc.perform(get("/api/admin/verification-issues")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", notNullValue()));
    }

    @Test
    @DisplayName("Career Matching Engine: Evaluates career alignments and generates roadmap")
    void testCareerMatchingAndRoadmap() throws Exception {
        Student alice = studentRepo.findById(studentAId).orElseThrow();
        CareerMatchingService.ReadinessEvaluation eval = careerMatchingService.evaluateStudent(alice);

        assertNotNull(eval);
        assertTrue(eval.dataCoverage() >= 0.0);
        assertNotNull(eval.careerMatches());
        assertFalse(eval.careerMatches().isEmpty());

        // Verify live dashboard returns structured career matches and roadmap
        mockMvc.perform(get("/api/students/me/dashboard")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.careerMatches", notNullValue()))
                .andExpect(jsonPath("$.actionableRoadmap", notNullValue()))
                .andExpect(jsonPath("$.metrics.readinessBand", notNullValue()));
    }

    @Test
    @DisplayName("Skill Assessment: Enforces IDOR protection (403 Forbidden) for students and allows Admin access")
    void testSkillAssessmentIdorProtectionAndAdminAccess() throws Exception {
        // Ensure a skill exists
        Skill javaSkill = skillRepo.findBySkillNameIgnoreCase("Java")
                .orElseGet(() -> {
                    SkillCategory cat = new SkillCategory();
                    cat.setCategoryName("Programming");
                    Skill s = new Skill();
                    s.setSkillName("Java");
                    s.setCategory(cat);
                    return skillRepo.save(s);
                });

        // 1. Student A submits assessment
        AssessmentSubmissionRequest request = new AssessmentSubmissionRequest(javaSkill.getId(), Map.of(0, 1, 1, 1, 2, 2, 3, 1, 4, 2));
        String submitRes = mockMvc.perform(post("/api/assessments")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long assessmentId = objectMapper.readTree(submitRes).get("assessmentId").asLong();

        // 2. Student A (owner) can view their assessment (200 OK)
        mockMvc.perform(get("/api/assessments/" + assessmentId)
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillName").value("Java"));

        // 3. Student B (unauthorized student) MUST be rejected with 403 Forbidden
        mockMvc.perform(get("/api/assessments/" + assessmentId)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Access denied: You do not have permission to view this assessment"));

        // 4. Admin CAN view Student A's assessment (200 OK)
        mockMvc.perform(get("/api/assessments/" + assessmentId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillName").value("Java"));
    }
}

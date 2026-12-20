package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.*;
import com.spars.entity.AccountStatus;
import com.spars.entity.Internship;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.repository.AuditLogRepository;
import com.spars.repository.InternshipRepository;
import com.spars.repository.StudentProjectRepository;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class SecurityAndContractHardeningTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private StudentProjectRepository projectRepo;

    @Autowired
    private InternshipRepository internshipRepo;

    @Autowired
    private AuditLogRepository auditLogRepo;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String studentAToken;
    private Long studentAId;
    private String studentBToken;
    private Long studentBId;

    @BeforeEach
    void setUp() throws Exception {
        auditLogRepo.deleteAll();
        projectRepo.deleteAll();
        internshipRepo.deleteAll();
        studentRepo.deleteAll();

        // 1. Create Admin
        Student admin = new Student();
        admin.setFullName("Admin User");
        admin.setEmail("admin@spars.edu");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        studentRepo.save(admin);

        String adminLoginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@spars.edu", "AdminPass123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        this.adminToken = objectMapper.readTree(adminLoginRes).get("token").asText();

        // 2. Register Student A
        StudentRegisterRequest regA = new StudentRegisterRequest("Alice Student", "alice@spars.edu", "Password123!", "9876543210");
        String resA = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regA)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.studentAToken = objectMapper.readTree(resA).get("token").asText();
        this.studentAId = objectMapper.readTree(resA).get("id").asLong();

        // 3. Register Student B
        StudentRegisterRequest regB = new StudentRegisterRequest("Bob Student", "bob@spars.edu", "Password123!", "9876543211");
        String resB = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regB)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        this.studentBToken = objectMapper.readTree(resB).get("token").asText();
        this.studentBId = objectMapper.readTree(resB).get("id").asLong();
    }

    @Test
    @DisplayName("Admin pagination clamps negative and excessive values safely")
    void testAdminPaginationSafeClamping() throws Exception {
        // Negative page and size should be clamped to 0 and 10
        mockMvc.perform(get("/api/admin/students?page=-5&size=-10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(10));

        // Excessively large size clamped to maximum 100
        mockMvc.perform(get("/api/admin/students?page=0&size=999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(100));

        // Verification issues endpoint safe clamping
        mockMvc.perform(get("/api/admin/verification-issues?page=-1&size=500")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(100));

        // Audit logs endpoint safe clamping
        mockMvc.perform(get("/api/admin/audit-logs?page=-2&size=-5")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    @DisplayName("Security headers are properly set (X-Frame-Options, X-Content-Type-Options, Referrer-Policy)")
    void testSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }

    @Test
    @DisplayName("MethodArgumentTypeMismatch returns HTTP 400 instead of 500")
    void testTypeMismatchReturns400() throws Exception {
        mockMvc.perform(get("/api/students/not-a-number")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid parameter value for 'id'")));
    }

    @Test
    @DisplayName("Sensitive fields passwordHash and googleSubject are ignored during serialization")
    void testSensitiveFieldsNeverExposedInResponses() throws Exception {
        // Set a mock googleSubject on student A
        Student sA = studentRepo.findById(studentAId).orElseThrow();
        sA.setGoogleSubject("google-oauth2|12345678901234567890");
        studentRepo.save(sA);

        MvcResult result = mockMvc.perform(get("/api/students/" + studentAId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String json = result.getResponse().getContentAsString();
        assertThat(json).doesNotContain("passwordHash");
        assertThat(json).doesNotContain("googleSubject");
        assertThat(json).doesNotContain("google-oauth2|12345678901234567890");
    }

    @Test
    @DisplayName("Student A cannot access or modify Student B's projects or internships (IDOR protection)")
    void testIdorProtectionAcrossStudents() throws Exception {
        // 1. Student A creates a project
        StudentProjectDto project = new StudentProjectDto(null, "Alice AI Chatbot", "Python, FastAPI", "NLP Chatbot", "https://github.com/alice/ai-bot");
        String pRes = mockMvc.perform(post("/api/students/" + studentAId + "/projects")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(project)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long projectId = objectMapper.readTree(pRes).get("id").asLong();

        // 2. Student B attempts to access Student A's project list -> 403 Forbidden
        mockMvc.perform(get("/api/students/" + studentAId + "/projects")
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isForbidden());

        // 3. Student B attempts to update Student A's project -> 404 Not Found (prevents resource enumeration)
        StudentProjectDto maliciousUpdate = new StudentProjectDto(projectId, "Hacked Project", "Java", "Tampered", "https://github.com/bob/hacked");
        mockMvc.perform(put("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousUpdate)))
                .andExpect(status().isNotFound());

        // 4. Student B attempts to delete Student A's project -> 404 Not Found
        mockMvc.perform(delete("/api/projects/" + projectId)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // 5. Student A creates an internship
        InternshipDto internship = new InternshipDto(null, "Acme Corp Intern", Internship.InternshipType.PHYSICAL, null);
        String iRes = mockMvc.perform(post("/api/students/" + studentAId + "/internships")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(internship)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long internshipId = objectMapper.readTree(iRes).get("id").asLong();

        // 6. Student B attempts to access Student A's internship list -> 403 Forbidden
        mockMvc.perform(get("/api/students/" + studentAId + "/internships")
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isForbidden());

        // 7. Student B attempts to update Student A's internship -> 404 Not Found
        InternshipDto maliciousInternUpdate = new InternshipDto(internshipId, "Tampered Internship", Internship.InternshipType.VIRTUAL, null);
        mockMvc.perform(put("/api/internships/" + internshipId)
                        .header("Authorization", "Bearer " + studentBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousInternUpdate)))
                .andExpect(status().isNotFound());

        // 8. Student B attempts to delete Student A's internship -> 404 Not Found
        mockMvc.perform(delete("/api/internships/" + internshipId)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Failed logins, blocked accounts, and successful logins trigger audit logs")
    void testLoginAuditLogging() throws Exception {
        auditLogRepo.deleteAll();

        // 1. Invalid password
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice@spars.edu", "WrongPassword!"))))
                .andExpect(status().isUnauthorized());

        assertThat(auditLogRepo.findAll())
                .anyMatch(log -> "LOGIN_FAILED".equals(log.getAction()) && "alice@spars.edu".equals(log.getPerformedBy()));

        // 2. Non-existent email
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("nonexistent@spars.edu", "SomePass123!"))))
                .andExpect(status().isUnauthorized());

        assertThat(auditLogRepo.findAll())
                .anyMatch(log -> "LOGIN_FAILED".equals(log.getAction()) && "nonexistent@spars.edu".equals(log.getPerformedBy()));

        // 3. Suspended account
        Student sB = studentRepo.findById(studentBId).orElseThrow();
        sB.setStatus(AccountStatus.SUSPENDED);
        studentRepo.save(sB);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("bob@spars.edu", "Password123!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Account is suspended")));

        assertThat(auditLogRepo.findAll())
                .anyMatch(log -> "LOGIN_BLOCKED".equals(log.getAction()) && "bob@spars.edu".equals(log.getPerformedBy()));

        // 4. Successful login
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice@spars.edu", "Password123!"))))
                .andExpect(status().isOk());

        assertThat(auditLogRepo.findAll())
                .anyMatch(log -> "STUDENT_LOGIN".equals(log.getAction()) && "alice@spars.edu".equals(log.getPerformedBy()));
    }

    @Test
    @DisplayName("Unauthenticated requests to protected endpoints return 401 Unauthorized")
    void testUnauthenticatedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/students/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/internships/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Malformed pagination and query parameters return HTTP 400 Bad Request")
    void testPaginationMalformedParametersReturn400() throws Exception {
        // Non-integer page parameter
        mockMvc.perform(get("/api/admin/students?page=notanumber")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid parameter value for 'page'")));

        // Non-integer size parameter
        mockMvc.perform(get("/api/admin/students?size=invalidSize")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid parameter value for 'size'")));

        // Invalid enum value for status
        mockMvc.perform(get("/api/admin/students?status=NOT_A_REAL_STATUS")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid parameter value for 'status'")));
    }

    @Test
    @DisplayName("Unsupported HTTP method returns 405 and unsupported media type returns 415")
    void testUnsupportedMethodAndMediaTypeReturnSafe4xx() throws Exception {
        // POST to a GET-only endpoint returns 405 Method Not Allowed (NOT 500)
        mockMvc.perform(post("/api/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));

        // Sending unsupported Content-Type (text/plain) to a JSON endpoint returns 415 Unsupported Media Type (NOT 500)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("user:pass"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.error").value("Unsupported Media Type"));
    }

    @Test
    @DisplayName("Student B cannot upload or read certificates belonging to Student A (IDOR defense)")
    void testCertificateCrossStudentUploadAndDownloadBlocked() throws Exception {
        // Student A creates an internship
        InternshipDto internship = new InternshipDto(null, "Defense Corp Intern", Internship.InternshipType.PHYSICAL, null);
        String iRes = mockMvc.perform(post("/api/students/" + studentAId + "/internships")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(internship)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long internshipId = objectMapper.readTree(iRes).get("id").asLong();

        // Bob attempts to upload a certificate to Alice's internship -> 404 Not Found
        org.springframework.mock.web.MockMultipartFile mockFile = new org.springframework.mock.web.MockMultipartFile(
                "file",
                "cert.pdf",
                "application/pdf",
                "%PDF-1.4 test certificate".getBytes()
        );
        mockMvc.perform(multipart("/api/internships/" + internshipId + "/certificate")
                        .file(mockFile)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isNotFound());

        // Bob attempts to read certificate for Alice's internship -> 404 Not Found
        mockMvc.perform(get("/api/internships/" + internshipId + "/certificate")
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Mass assignment attempts cannot modify privileged fields (role, status, googleSubject)")
    void testMassAssignmentProtection() throws Exception {
        // Alice attempts to promote herself to ADMIN and mark status SUSPENDED via profile update
        String maliciousPayload = """
                {
                    "fullName": "Alice Hacking",
                    "phone": "9876543210",
                    "role": "ADMIN",
                    "status": "SUSPENDED",
                    "googleSubject": "hacked-subject",
                    "profileCompleted": true
                }
                """;

        mockMvc.perform(put("/api/students/me")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(maliciousPayload))
                .andExpect(status().isOk());

        // Verify Alice in DB remains ROLE_STUDENT and ACTIVE
        Student refreshed = studentRepo.findById(studentAId).orElseThrow();
        assertThat(refreshed.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(refreshed.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(refreshed.getGoogleSubject()).isNull();
    }

    @Test
    @DisplayName("Admin endpoint access rules: Unauthenticated=401, Student=403, Admin=200")
    void testAdminAuthorizationEnforcement() throws Exception {
        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());

        // 2. Student -> 403 Forbidden
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isForbidden());

        // 3. Admin -> 200 OK
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CORS header verification: Allowed origin accepted, disallowed origin rejected")
    void testCorsAllowedAndDisallowedOrigins() throws Exception {
        // 1. Allowed origin (matches http://localhost:*)
        mockMvc.perform(options("/api/health")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        // 2. Disallowed external origin
        mockMvc.perform(options("/api/health")
                        .header("Origin", "https://unauthorized-attacker.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}

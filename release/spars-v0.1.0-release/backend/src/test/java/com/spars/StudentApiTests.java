package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.LoginRequest;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StudentApiTests {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setup() {
        academicRepo.deleteAll();
        skillRepo.deleteAll();
        projectRepo.deleteAll();
        internshipRepo.deleteAll();
        studentRepo.deleteAll();
    }

    @Test
    void testCreateStudentWithValidDataReturns201() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("Alice Smith", "alice@example.com", "Password@123", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void testPasswordConfirmationMismatchReturns400() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest(
                "Mismatch User",
                "mismatch@example.com",
                "Password@123",
                "Different@456",
                "9876543210"
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Password and confirmation password do not match"));
    }

    @Test
    void testInvalidEmailReturns400() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("Bob Jones", "invalid-email-format", "Password@123", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void testMissingRequiredNameReturns400() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("", "carol@example.com", "Password@123", "9876543210");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void testDuplicateEmailReturnsConflict409() throws Exception {
        StudentRegisterRequest req1 = new StudentRegisterRequest("David Miller", "david@example.com", "Password@123", "1234567890");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated());

        StudentRegisterRequest req2 = new StudentRegisterRequest("David Duplicate", "david@example.com", "Password@123", "0987654321");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isConflict());
    }

    @Test
    void testStudentAccessingOtherStudentIdReturnsForbidden403() throws Exception {
        // Authenticate as a student
        StudentRegisterRequest req = new StudentRegisterRequest("Auth User", "auth@example.com", "Password@123", null);
        String authRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(authRes).get("token").asText();

        // Accessing other ID (999999) must be rejected with 403 Forbidden
        mockMvc.perform(get("/api/students/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void testAdminAccessingUnknownStudentReturns404() throws Exception {
        // Bootstrap admin
        Student admin = new Student();
        admin.setFullName("Admin User");
        admin.setEmail("admin-test@spars.edu");
        admin.setPasswordHash(passwordEncoder.encode("AdminPass123!"));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(AccountStatus.ACTIVE);
        studentRepo.save(admin);

        LoginRequest loginReq = new LoginRequest("admin-test@spars.edu", "AdminPass123!");
        String adminRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String adminToken = objectMapper.readTree(adminRes).get("token").asText();

        // Admin requesting non-existent student gets 404 Not Found
        mockMvc.perform(get("/api/students/999999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void testStudentCannotAccessAdminEndpoints() throws Exception {
        StudentRegisterRequest req = new StudentRegisterRequest("Regular Student", "student@example.com", "Password@123", null);
        String authRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(authRes).get("token").asText();

        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/students")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void testCourseAndBranchFieldsAreStrictlyAbsent() {
        Field[] fields = Student.class.getDeclaredFields();
        boolean hasCourseOrBranch = Arrays.stream(fields)
                .map(Field::getName)
                .anyMatch(name -> name.equalsIgnoreCase("course") || name.equalsIgnoreCase("branch"));

        assertFalse(hasCourseOrBranch, "Violation: Course or Branch fields found in Student entity!");
    }
}

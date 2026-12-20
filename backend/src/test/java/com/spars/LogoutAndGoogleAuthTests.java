package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.LoginRequest;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.repository.StudentRepository;
import com.spars.security.TokenBlacklistService;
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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class LogoutAndGoogleAuthTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepo;

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        tokenBlacklistService.clear();
        studentRepo.deleteAll();
    }

    @Test
    @DisplayName("User logout invalidates and blacklists JWT token preventing subsequent API calls")
    void testLogoutBlacklistsTokenAndBlocksSubsequentAccess() throws Exception {
        // 1. Register student
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Emma Watson",
                "emma.watson@university.edu",
                "SecurePass123!",
                "SecurePass123!",
                "+1-555-1122"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();
        assertThat(token).isNotBlank();

        // 2. Token works for protected endpoint
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("emma.watson@university.edu"));

        // 3. Perform logout
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));

        // 4. Token must now be blacklisted and rejected
        assertThat(tokenBlacklistService.isBlacklisted(token)).isTrue();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Protected routes reject unauthenticated requests")
    void testProtectedRoutesRejectUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/students/me/dashboard"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Google OAuth endpoint is completely removed/disabled and returns 404 for any token including test tokens")
    void testGoogleAuthEndpointIsDisabledAndRejectsRequests() throws Exception {
        // Verify that sending a Google test token is completely blocked and returns 404 Not Found
        Map<String, String> testTokenPayload = Map.of("idToken", "test-google-token:sub-10001:clara.oswald@gmail.com:Clara Oswald");
        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(testTokenPayload)))
                .andExpect(status().isNotFound());

        // Verify that random/arbitrary Google tokens are also rejected with 404
        Map<String, String> rawTokenPayload = Map.of("idToken", "some-google-jwt-id-token");
        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rawTokenPayload)))
                .andExpect(status().isNotFound());

        // Verify that no student account was created
        assertThat(studentRepo.findByEmail("clara.oswald@gmail.com")).isEmpty();
    }

    @Test
    @DisplayName("Google OAuth config endpoint is completely removed/disabled and returns 404")
    void testGoogleConfigEndpointIsDisabled() throws Exception {
        mockMvc.perform(get("/api/auth/google/config"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Normal email/password registration and authentication flows continue to function")
    void testStandardEmailPasswordAuthenticationFlow() throws Exception {
        // 1. Register student
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Harry Potter",
                "harry.potter@hogwarts.edu",
                "Expelliarmus123!",
                "Expelliarmus123!",
                "+1-555-9988"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("harry.potter@hogwarts.edu"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();
        assertThat(token).isNotBlank();

        // 2. Login with correct password
        LoginRequest login = new LoginRequest("harry.potter@hogwarts.edu", "Expelliarmus123!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.email").value("harry.potter@hogwarts.edu"));

        // 3. Login with incorrect password fails
        LoginRequest badLogin = new LoginRequest("harry.potter@hogwarts.edu", "WrongPassword!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badLogin)))
                .andExpect(status().isUnauthorized());

        // 4. Access protected profile with valid token
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Harry Potter"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.authProvider").value("LOCAL"));
    }

    @Test
    @DisplayName("STUDENT role is prohibited from accessing ADMIN endpoints (403 Forbidden)")
    void testStudentRoleCannotAccessAdminEndpoints() throws Exception {
        // Register student
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Hermione Granger",
                "hermione@hogwarts.edu",
                "Alohomora123!",
                "Alohomora123!",
                "+1-555-3344"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String studentToken = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();

        // Student tries to access admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/admin/students")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
    }
}

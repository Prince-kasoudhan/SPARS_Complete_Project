package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.dto.StudentRegisterRequest;
import com.spars.entity.RevokedToken;
import com.spars.exception.TokenRevocationStorageException;
import com.spars.repository.RevokedTokenRepository;
import com.spars.repository.StudentRepository;
import com.spars.security.JwtAuthenticationFilter;
import com.spars.security.JwtService;
import com.spars.security.TokenBlacklistService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public class PersistentTokenRevocationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private RevokedTokenRepository revokedTokenRepository;

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    @Autowired
    private JwtService jwtService;

    @Value("${spars.jwt.secret:sparsSecretKeyForJwtTokenGeneration2026SecureKeyWithAtLeast256BitsLength}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        tokenBlacklistService.clear();
        studentRepository.deleteAll();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("1-3: Valid token works before logout, logout revokes it persistently, and subsequent requests are rejected")
    void testValidTokenWorks_LogoutRevokes_SubsequentRequestRejected() throws Exception {
        // 1. Register a student and obtain a valid token
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Harry Potter",
                "harry.potter@hogwarts.edu",
                "Gryffindor2026!",
                "Gryffindor2026!",
                "+1-555-0199"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();
        assertThat(token).isNotBlank();

        // 2. Token works for protected endpoint before logout
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("harry.potter@hogwarts.edu"));

        // 3. Perform logout
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));

        // 4. Verify revocation in service and database
        assertThat(tokenBlacklistService.isBlacklisted(token)).isTrue();

        String expectedHash = TokenBlacklistService.hashToken(token);
        assertThat(revokedTokenRepository.existsByTokenHash(expectedHash)).isTrue();

        // Verify cryptographic hash is stored, NEVER the raw token
        RevokedToken record = revokedTokenRepository.findByTokenHash(expectedHash).orElseThrow();
        assertThat(record.getTokenHash()).isEqualTo(expectedHash);
        assertThat(record.getTokenHash()).doesNotContain(token);
        assertThat(record.getTokenHash()).hasSize(64); // SHA-256 hex length
        assertThat(record.getReason()).isEqualTo("USER_LOGOUT");

        // 5. Subsequent request with revoked token must be rejected with 401 Unauthorized
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token has been revoked/blacklisted. Please log in again."));
    }

    @Test
    @DisplayName("4: Revocation persists after recreating the service instance (simulating restart)")
    void testRevocationPersistsAfterRecreatingServiceInstance() throws Exception {
        // 1. Register student and obtain token
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Hermione Granger",
                "hermione@hogwarts.edu",
                "Alohomora2026!",
                "Alohomora2026!",
                "+1-555-0188"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();

        // 2. Logout using default service
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 3. Simulate backend restart: Instantiate a brand new TokenBlacklistService instance
        TokenBlacklistService reloadedService = new TokenBlacklistService(jwtService, revokedTokenRepository);

        // 4. The reloaded service must immediately observe that the token is blacklisted
        assertThat(reloadedService.isBlacklisted(token)).isTrue();

        // 5. Verify through a newly created filter instance backed by reloaded service
        JwtAuthenticationFilter newFilter = new JwtAuthenticationFilter(jwtService, studentRepository, reloadedService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = Mockito.mock(FilterChain.class);

        newFilter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        Mockito.verifyNoInteractions(filterChain);
    }

    @Test
    @DisplayName("5: Multiple backend service instances sharing the database observe the same revocation")
    void testMultipleServiceInstancesShareRevocationState() throws Exception {
        // Simulate two backend replica nodes sharing the database
        TokenBlacklistService replicaNodeA = new TokenBlacklistService(jwtService, revokedTokenRepository);
        TokenBlacklistService replicaNodeB = new TokenBlacklistService(jwtService, revokedTokenRepository);

        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Ron Weasley",
                "ron@hogwarts.edu",
                "Scabbers2026!",
                "Scabbers2026!",
                "+1-555-0177"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();

        // Initially neither replica sees it blacklisted
        assertThat(replicaNodeA.isBlacklisted(token)).isFalse();
        assertThat(replicaNodeB.isBlacklisted(token)).isFalse();

        // Replica A blacklists the token upon logout
        replicaNodeA.blacklistToken(token, "REPLICA_A_LOGOUT");

        // Replica B must immediately observe that the token is revoked
        assertThat(replicaNodeB.isBlacklisted(token)).isTrue();
    }

    @Test
    @DisplayName("6: Expired tokens and expired revocation entries are handled and cleaned up correctly")
    void testExpiredTokensAndRevocationCleanup() throws Exception {
        // Part A: An expired revocation record is no longer active and is purged by cleanExpired()
        String fakeToken = "dummy-token-for-expiration-test";
        String fakeHash = TokenBlacklistService.hashToken(fakeToken);

        // Save a revocation entry that expired 1 hour ago
        RevokedToken expiredRecord = new RevokedToken(
                fakeHash,
                LocalDateTime.now().minusHours(1),
                LocalDateTime.now().minusHours(2),
                "EXPIRED_ENTRY_TEST"
        );
        revokedTokenRepository.save(expiredRecord);

        // Since expires_at is in the past, isBlacklisted must return false
        assertThat(tokenBlacklistService.isBlacklisted(fakeToken)).isFalse();

        // Run cleanup
        int cleaned = tokenBlacklistService.cleanExpired();
        assertThat(cleaned).isGreaterThanOrEqualTo(1);
        assertThat(revokedTokenRepository.findByTokenHash(fakeHash)).isEmpty();

        // Part B: Naturally expired JWT is rejected by authentication
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        String naturallyExpiredToken = Jwts.builder()
                .subject("expired.user@hogwarts.edu")
                .issuedAt(new Date(System.currentTimeMillis() - 7200000))
                .expiration(new Date(System.currentTimeMillis() - 3600000))
                .signWith(Keys.hmacShaKeyFor(keyBytes))
                .compact();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + naturallyExpiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("7: Revocation storage failure fails closed and does not allow protected access")
    void testRevocationStorageFailureFailsClosed() throws Exception {
        // 1. Create a mocked repository that throws a database connectivity error
        RevokedTokenRepository failingRepository = Mockito.mock(RevokedTokenRepository.class);
        Mockito.when(failingRepository.existsByTokenHashAndExpiresAtAfter(anyString(), any(LocalDateTime.class)))
                .thenThrow(new DataAccessResourceFailureException("Database cluster connection lost"));

        TokenBlacklistService failingService = new TokenBlacklistService(jwtService, failingRepository);

        // 2. Calling isBlacklisted must throw TokenRevocationStorageException (not return false!)
        assertThatThrownBy(() -> failingService.isBlacklisted("some-jwt-token"))
                .isInstanceOf(TokenRevocationStorageException.class)
                .hasMessageContaining("Unable to verify token revocation status due to storage failure");

        // 3. Register a valid student to obtain a genuine signed token
        StudentRegisterRequest reg = new StudentRegisterRequest(
                "Neville Longbottom",
                "neville@hogwarts.edu",
                "Trevor2026!#",
                "Trevor2026!#",
                "+1-555-0166"
        );
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();

        String token = objectMapper.readTree(regResult.getResponse().getContentAsString()).path("token").asText();

        // 4. Test through JwtAuthenticationFilter backed by failing revocation service
        JwtAuthenticationFilter filterWithStorageFailure = new JwtAuthenticationFilter(
                jwtService,
                studentRepository,
                failingService
        );

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = Mockito.mock(FilterChain.class);

        filterWithStorageFailure.doFilter(request, response, filterChain);

        // 5. Filter MUST fail closed:
        // - Responds with 503 Service Unavailable
        // - Never establishes authentication in SecurityContext
        // - Never proceeds down the filter chain to protected endpoints
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).contains("Authentication service temporarily unavailable");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        Mockito.verifyNoInteractions(filterChain);
    }
}

package com.spars;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.controller.HealthController;
import com.spars.dto.MlAnalysisRequest;
import com.spars.dto.MlAnalysisResponse;
import com.spars.service.MlServiceClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
public class HealthAndOperationalDiagnosticsTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MlServiceClient mlServiceClient;

    @Test
    @DisplayName("Health endpoint is public, returns UP with components, and contains zero sensitive info")
    void testPublicHealthEndpointUpAndSanitized() throws Exception {
        String responseContent = mockMvc.perform(get("/api/health")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("spars-backend"))
                .andExpect(jsonPath("$.timestamp").isNumber())
                .andExpect(jsonPath("$.components.database").value("UP"))
                .andExpect(jsonPath("$.components.mlService").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        // Security check: verify no database url, credentials, or stack traces are leaked
        String lower = responseContent.toLowerCase();
        assertFalse(lower.contains("jdbc:"), "Health response must not contain JDBC connection strings");
        assertFalse(lower.contains("password"), "Health response must not leak password fields");
        assertFalse(lower.contains("sa"), "Health response must not leak database user names");
        assertFalse(lower.contains("exception"), "Health response must not leak exception strings");
        assertFalse(lower.contains("stacktrace"), "Health response must not leak stack traces");
    }

    @Test
    @DisplayName("HealthController returns HTTP 503 DOWN when database connection is invalid")
    void testHealthReturnsDownWhenDatabaseFails() throws Exception {
        DataSource mockDataSource = mock(DataSource.class);
        Connection mockConnection = mock(Connection.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        when(mockDataSource.getConnection()).thenReturn(mockConnection);
        when(mockConnection.isValid(anyInt())).thenReturn(false);
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(mockDataSource, mockMl);
        ResponseEntity<Map<String, Object>> response = controller.health();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("DOWN", components.get("database"));
    }

    @Test
    @DisplayName("HealthController handles database exception gracefully without leaking internals")
    void testHealthHandlesDatabaseExceptionGracefully() throws Exception {
        DataSource mockDataSource = mock(DataSource.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        when(mockDataSource.getConnection()).thenThrow(new SQLException("Simulated connection timeout to 127.0.0.1:3306"));
        when(mockMl.isServiceAvailable()).thenReturn(false);

        HealthController controller = new HealthController(mockDataSource, mockMl);
        ResponseEntity<Map<String, Object>> response = controller.health();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("DOWN", components.get("database"));
        assertEquals("UNAVAILABLE", components.get("mlService"));

        // Verify no exception message or IP leaked in response body
        String serialized = objectMapper.writeValueAsString(response.getBody());
        assertFalse(serialized.contains("Simulated connection timeout"));
        assertFalse(serialized.contains("127.0.0.1:3306"));
    }

    @Test
    @DisplayName("ML Service client fallback produces explainable rule-based analysis without crashing")
    void testMlServiceFallbackRobustness() {
        MlAnalysisRequest request = new MlAnalysisRequest(
                8.5,
                8.7,
                92.0,
                0,
                150,
                List.of("Java", "Spring Boot", "React", "SQL"),
                2,
                1
        );

        MlAnalysisResponse response = mlServiceClient.analyzeStudent(request);
        assertNotNull(response);
        assertEquals("success", response.status());
        assertNotNull(response.performanceIndex());
        assertTrue(response.performanceIndex() > 0 && response.performanceIndex() <= 100);
        assertNotNull(response.riskLevel());
        assertNotNull(response.predictedOutcome());
        assertNotNull(response.recommendations());
        assertFalse(response.recommendations().isEmpty());
        assertTrue(List.of("ML_SERVICE", "RULE_BASED_FALLBACK").contains(response.source()));
    }

    @Test
    @DisplayName("HealthController returns HTTP 503 DOWN on pool contention timeout even if active connections exist")
    void testHealthReturnsDownOnPoolContentionTimeoutEvenWithActiveConnections() throws Exception {
        com.zaxxer.hikari.HikariDataSource mockHikari = mock(com.zaxxer.hikari.HikariDataSource.class);
        com.zaxxer.hikari.HikariPoolMXBean mockMxBean = mock(com.zaxxer.hikari.HikariPoolMXBean.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        when(mockHikari.isRunning()).thenReturn(true);
        when(mockHikari.isClosed()).thenReturn(false);
        when(mockHikari.getMaximumPoolSize()).thenReturn(15);
        when(mockHikari.getHikariPoolMXBean()).thenReturn(mockMxBean);
        when(mockMxBean.getActiveConnections()).thenReturn(15);
        when(mockMxBean.getIdleConnections()).thenReturn(0);
        when(mockMxBean.getThreadsAwaitingConnection()).thenReturn(4);
        when(mockMxBean.getTotalConnections()).thenReturn(15);

        // Connection acquisition fails due to pool exhaustion / contention
        when(mockHikari.getConnection()).thenThrow(new java.sql.SQLTransientConnectionException("SparsHikariPool - Connection request timed out after 3000ms"));
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(mockHikari, mockMl);
        try {
            ResponseEntity<Map<String, Object>> response = controller.health();

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode(),
                    "Contention timeout must return 503 SERVICE_UNAVAILABLE, not 200 OK");
            assertNotNull(response.getBody());
            assertEquals("DOWN", response.getBody().get("status"),
                    "Overall status must be DOWN when connection acquisition fails");
            @SuppressWarnings("unchecked")
            Map<String, String> components = (Map<String, String>) response.getBody().get("components");
            assertEquals("DOWN", components.get("database"),
                    "Database component must be reported as DOWN, never falsely UP");
        } finally {
            controller.destroy();
        }
    }

    @Test
    @DisplayName("HealthController returns HTTP 503 DOWN when database outage occurs while active connections were leased")
    void testHealthReturnsDownOnDatabaseOutageWithLeasedConnections() throws Exception {
        com.zaxxer.hikari.HikariDataSource mockHikari = mock(com.zaxxer.hikari.HikariDataSource.class);
        com.zaxxer.hikari.HikariPoolMXBean mockMxBean = mock(com.zaxxer.hikari.HikariPoolMXBean.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        when(mockHikari.isRunning()).thenReturn(true);
        when(mockHikari.isClosed()).thenReturn(false);
        when(mockHikari.getMaximumPoolSize()).thenReturn(15);
        when(mockHikari.getHikariPoolMXBean()).thenReturn(mockMxBean);
        when(mockMxBean.getActiveConnections()).thenReturn(8);
        when(mockMxBean.getIdleConnections()).thenReturn(2);
        when(mockMxBean.getThreadsAwaitingConnection()).thenReturn(0);
        when(mockMxBean.getTotalConnections()).thenReturn(10);

        // Actual database outage: communications link failure
        when(mockHikari.getConnection()).thenThrow(new SQLException("Communications link failure: Connection refused"));
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(mockHikari, mockMl);
        try {
            ResponseEntity<Map<String, Object>> response = controller.health();

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode(),
                    "Database outage must return 503 SERVICE_UNAVAILABLE");
            assertNotNull(response.getBody());
            assertEquals("DOWN", response.getBody().get("status"));
            @SuppressWarnings("unchecked")
            Map<String, String> components = (Map<String, String>) response.getBody().get("components");
            assertEquals("DOWN", components.get("database"),
                    "Database must be reported as DOWN during outage despite leased connections");
        } finally {
            controller.destroy();
        }
    }

    @Test
    @DisplayName("HealthController returns HTTP 503 DOWN when Hikari pool is stopped or closed")
    void testHealthReturnsDownWhenHikariPoolClosed() {
        com.zaxxer.hikari.HikariDataSource mockHikari = mock(com.zaxxer.hikari.HikariDataSource.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        when(mockHikari.isRunning()).thenReturn(false);
        when(mockHikari.isClosed()).thenReturn(true);
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(mockHikari, mockMl);
        try {
            ResponseEntity<Map<String, Object>> response = controller.health();

            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals("DOWN", response.getBody().get("status"));
            @SuppressWarnings("unchecked")
            Map<String, String> components = (Map<String, String>) response.getBody().get("components");
            assertEquals("DOWN", components.get("database"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    @DisplayName("HealthController probe execution respects Docker timeout and completes within bounded window")
    void testHealthProbeTimeoutBoundsExecution() throws Exception {
        DataSource slowDataSource = mock(DataSource.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        // Simulate hanging connection acquisition that would exceed Docker's 5s timeout if unconstrained
        when(slowDataSource.getConnection()).thenAnswer(invocation -> {
            Thread.sleep(10000);
            return mock(Connection.class);
        });
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(slowDataSource, mockMl);
        long startTime = System.currentTimeMillis();
        try {
            ResponseEntity<Map<String, Object>> response = controller.health();
            long elapsed = System.currentTimeMillis() - startTime;

            assertTrue(elapsed < 4500, "Health probe execution must finish in under 4.5s (Docker timeout is 5s), actual: " + elapsed + "ms");
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals("DOWN", response.getBody().get("status"));
            @SuppressWarnings("unchecked")
            Map<String, String> components = (Map<String, String>) response.getBody().get("components");
            assertEquals("DOWN", components.get("database"));
        } finally {
            controller.destroy();
        }
    }

    @Test
    @DisplayName("HealthController does not accumulate threads under repeated connection timeouts")
    void testRepeatedTimeoutsDoNotAccumulateThreads() throws Exception {
        DataSource hangingDataSource = mock(DataSource.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);

        // Connection acquisition hangs
        when(hangingDataSource.getConnection()).thenAnswer(invocation -> {
            Thread.sleep(5000);
            return mock(Connection.class);
        });
        when(mockMl.isServiceAvailable()).thenReturn(true);

        // Configure fast probe timeout (1s) to test repeated timeout cycle
        HealthController controller = new HealthController(hangingDataSource, mockMl, 1L);
        try {
            for (int i = 0; i < 3; i++) {
                ResponseEntity<Map<String, Object>> response = controller.health();
                assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
                assertNotNull(response.getBody());
                assertEquals("DOWN", response.getBody().get("status"));
            }

            // Pool size must strictly respect maximum bound (<= 2) and must NOT grow with each request
            assertTrue(controller.getProbePoolSize() <= 2,
                    "Probe thread pool size must remain bounded (<= 2), actual: " + controller.getProbePoolSize());
        } finally {
            controller.destroy();
        }
    }

    @Test
    @DisplayName("HealthController handles invocation after shutdown gracefully with HTTP 503 DOWN")
    void testHealthCheckRejectionWhenExecutorIsShutDown() {
        DataSource mockDataSource = mock(DataSource.class);
        MlServiceClient mockMl = mock(MlServiceClient.class);
        when(mockMl.isServiceAvailable()).thenReturn(true);

        HealthController controller = new HealthController(mockDataSource, mockMl);
        controller.destroy(); // Shut down probe executor

        assertTrue(controller.isProbeExecutorShutdown(), "Executor must report shutdown");

        // Request arriving during or after shutdown must return HTTP 503 DOWN without throwing unhandled exceptions
        ResponseEntity<Map<String, Object>> response = controller.health();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("DOWN", components.get("database"));
    }
}

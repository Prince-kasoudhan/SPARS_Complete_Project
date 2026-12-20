package com.spars;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class DatabaseConnectionPoolConfigurationTests {

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("HikariCP DataSource is active and matches configured pool parameters")
    void testHikariCpConfigurationParameters() {
        assertNotNull(dataSource, "DataSource bean must be present in Spring context");
        assertInstanceOf(HikariDataSource.class, dataSource, "DataSource must be an instance of HikariDataSource");

        HikariDataSource hikari = (HikariDataSource) dataSource;

        assertTrue(hikari.getPoolName().startsWith("SparsHikari"),
                "Pool name should be explicitly customized (expected starts with SparsHikari, got: " + hikari.getPoolName() + ")");
        assertEquals(15, hikari.getMaximumPoolSize(), "Maximum pool size must equal 15");
        assertEquals(5, hikari.getMinimumIdle(), "Minimum idle connections must equal 5");
        assertEquals(10000L, hikari.getConnectionTimeout(), "Connection timeout must equal 10,000ms");
        assertEquals(300000L, hikari.getIdleTimeout(), "Idle timeout must equal 300,000ms (5 minutes)");
        assertEquals(1200000L, hikari.getMaxLifetime(), "Max lifetime must equal 1,200,000ms (20 minutes)");
        assertEquals(10000L, hikari.getLeakDetectionThreshold(), "Leak detection threshold must equal 10,000ms");
        assertEquals(5000L, hikari.getValidationTimeout(), "Validation timeout must equal 5,000ms");
        assertTrue(hikari.isRunning(), "HikariDataSource must be running");
        assertFalse(hikari.isClosed(), "HikariDataSource must not be closed");
    }

    @Test
    @DisplayName("HikariCP connection acquisition, validation, and release cycle executes cleanly")
    void testConnectionAcquisitionAndRelease() throws SQLException {
        assertInstanceOf(HikariDataSource.class, dataSource);
        HikariDataSource hikari = (HikariDataSource) dataSource;

        int initialActive = hikari.getHikariPoolMXBean() != null ? hikari.getHikariPoolMXBean().getActiveConnections() : 0;

        try (Connection conn = dataSource.getConnection()) {
            assertNotNull(conn, "Connection must not be null");
            assertTrue(conn.isValid(2), "Connection must be valid");
            assertFalse(conn.isClosed(), "Connection must be open");

            if (hikari.getHikariPoolMXBean() != null) {
                assertTrue(hikari.getHikariPoolMXBean().getActiveConnections() >= 1,
                        "Active connection count should reflect the leased connection");
            }
        }

        // After try-with-resources block, the connection is closed (returned to pool)
        if (hikari.getHikariPoolMXBean() != null) {
            assertEquals(initialActive, hikari.getHikariPoolMXBean().getActiveConnections(),
                    "Active connection count must return to pre-acquisition baseline after release");
        }
    }

    @Test
    @DisplayName("HikariCP configuration clamps minimumIdle when configured to exceed maximumPoolSize")
    void testHikariPoolClampsMinimumIdleWhenExceedingMaximum() {
        com.zaxxer.hikari.HikariConfig config = new com.zaxxer.hikari.HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:spars_clamp_test;MODE=MySQL");
        config.setUsername("sa");
        config.setPassword("");
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(25); // Exceeds maxPoolSize

        try (HikariDataSource ds = new HikariDataSource(config)) {
            assertTrue(ds.getMinimumIdle() <= ds.getMaximumPoolSize(),
                    "HikariCP must clamp minimumIdle to maximumPoolSize to prevent pool starvation or unbounded allocation");
            assertEquals(10, ds.getMinimumIdle(), "Clamped minimumIdle must equal maximumPoolSize");
        }
    }

    @Test
    @DisplayName("HikariCP fails fast with IllegalArgumentException on invalid non-positive maximumPoolSize")
    void testHikariPoolFailsFastOnInvalidMaxPoolSize() {
        com.zaxxer.hikari.HikariConfig config = new com.zaxxer.hikari.HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:spars_invalid_pool_test;MODE=MySQL");
        config.setUsername("sa");
        config.setPassword("");

        assertThrows(IllegalArgumentException.class, () -> config.setMaximumPoolSize(0),
                "HikariCP must fail fast with IllegalArgumentException when maximumPoolSize is 0");
        assertThrows(IllegalArgumentException.class, () -> config.setMaximumPoolSize(-5),
                "HikariCP must fail fast with IllegalArgumentException when maximumPoolSize is negative");
    }

    @Test
    @DisplayName("HikariCP config accepts and validates custom pool parameters and timeouts")
    void testHikariConfigAcceptsExplicitParameters() {
        com.zaxxer.hikari.HikariConfig config = new com.zaxxer.hikari.HikariConfig();
        config.setPoolName("CustomTestPool");
        config.setMaximumPoolSize(20);
        config.setMinimumIdle(8);
        config.setConnectionTimeout(5000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);
        config.setLeakDetectionThreshold(15000);
        config.setValidationTimeout(3000);

        assertEquals("CustomTestPool", config.getPoolName());
        assertEquals(20, config.getMaximumPoolSize());
        assertEquals(8, config.getMinimumIdle());
        assertEquals(5000L, config.getConnectionTimeout());
        assertEquals(600000L, config.getIdleTimeout());
        assertEquals(1800000L, config.getMaxLifetime());
        assertEquals(15000L, config.getLeakDetectionThreshold());
        assertEquals(3000L, config.getValidationTimeout());
    }
}

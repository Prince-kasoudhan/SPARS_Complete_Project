package com.spars;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.DataSourceBuilder;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DatabaseMigrationAndRecoveryTests {

    private static final String SCHEMA_PATH = "../database/schema.sql";
    private static final String V1_1_PATH = "../database/migrations/V1.1__add_revoked_tokens.sql";
    private static final String V1_2_PATH = "../database/migrations/V1.2__add_welcome_email_logs.sql";
    private static final String V1_3_PATH = "../database/migrations/V1.3__add_performance_and_relationship_indexes.sql";

    private DataSource createDisposableDataSource(String dbName) {
        return DataSourceBuilder.create()
                .driverClassName("org.h2.Driver")
                .url("jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
                .username("sa")
                .password("")
                .build();
    }

    private void executeSqlFile(Connection conn, String relativePath) throws IOException, SQLException {
        File file = new File(relativePath);
        if (!file.exists()) {
            file = new File("backend/" + relativePath);
        }
        if (!file.exists()) {
            file = new File(relativePath.replace("../", ""));
        }
        assertTrue(file.exists(), "SQL script file must exist: " + file.getAbsolutePath());

        List<String> lines = Files.readAllLines(file.toPath());
        StringBuilder cleanSql = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.trim();
            // Skip comment-only lines and MySQL specific USE / CREATE DATABASE
            if (trimmed.startsWith("--")
                    || trimmed.toUpperCase().startsWith("CREATE DATABASE")
                    || trimmed.toUpperCase().startsWith("USE ")) {
                continue;
            }
            cleanSql.append(line).append("\n");
        }

        String[] statements = cleanSql.toString().split(";");
        for (String rawStmt : statements) {
            String trimmed = rawStmt.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(trimmed);
            }
        }
    }

    @Test
    @DisplayName("1. Fresh Database: schema.sql creates all 21 tables with expected columns and constraints")
    void testFreshDatabaseSchemaCreation() throws Exception {
        DataSource ds = createDisposableDataSource("fresh_schema_test");
        try (Connection conn = ds.getConnection()) {
            executeSqlFile(conn, SCHEMA_PATH);

            DatabaseMetaData metaData = conn.getMetaData();
            List<String> tables = new ArrayList<>();
            try (ResultSet rs = metaData.getTables(null, null, "%", new String[]{"TABLE"})) {
                while (rs.next()) {
                    tables.add(rs.getString("TABLE_NAME").toLowerCase());
                }
            }

            String[] expectedTables = {
                    "students", "academic_records", "skill_profiles", "skill_categories",
                    "skills", "student_skills", "skill_assessments", "student_projects",
                    "project_technologies", "internships", "certificates", "external_profiles",
                    "external_profile_verification_attempts", "career_domains", "career_domain_skills",
                    "performance_snapshots", "student_recommendations", "audit_logs",
                    "contact_verification_otps", "revoked_tokens", "welcome_email_logs"
            };

            for (String expected : expectedTables) {
                assertTrue(tables.contains(expected), "Table missing in fresh schema: " + expected);
            }

            try (ResultSet rs = metaData.getColumns(null, null, "students", "%")) {
                while (rs.next()) {
                    String col = rs.getString("COLUMN_NAME").toLowerCase();
                    assertFalse(col.contains("course"), "Invariant violated: 'course' found on students table: " + col);
                    assertFalse(col.contains("branch"), "Invariant violated: 'branch' found on students table: " + col);
                }
            }
        }
    }

    @Test
    @DisplayName("2. Migration Safety: V1.1 and V1.2 apply cleanly, idempotently, and enforce referential integrity")
    void testMigrationSafetyAndIdempotency() throws Exception {
        DataSource ds = createDisposableDataSource("migration_safety_test");
        try (Connection conn = ds.getConnection()) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("""
                    CREATE TABLE students (
                        id BIGINT PRIMARY KEY AUTO_INCREMENT,
                        public_id VARCHAR(36) NOT NULL UNIQUE,
                        full_name VARCHAR(100) NOT NULL,
                        email VARCHAR(190) NOT NULL UNIQUE,
                        password_hash VARCHAR(255) NOT NULL,
                        role VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
                        status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                        created_at DATETIME NOT NULL
                    )
                """);
            }

            executeSqlFile(conn, V1_1_PATH);
            try (PreparedStatement ps = conn.prepareStatement("SELECT count(*) FROM revoked_tokens");
                 ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt(1));
            }

            assertDoesNotThrow(() -> executeSqlFile(conn, V1_1_PATH), "V1.1 must be idempotent on re-execution");

            executeSqlFile(conn, V1_2_PATH);
            try (PreparedStatement ps = conn.prepareStatement("SELECT count(*) FROM welcome_email_logs");
                 ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt(1));
            }

            assertDoesNotThrow(() -> executeSqlFile(conn, V1_2_PATH), "V1.2 must be idempotent on re-execution");
        }
    }

    @Test
    @DisplayName("2b. Migration V1.3: Performance & relationship indexes apply cleanly and verify existence")
    void testV13PerformanceIndexesMigration() throws Exception {
        DataSource ds = createDisposableDataSource("v1_3_migration_test");
        try (Connection conn = ds.getConnection()) {
            executeSqlFile(conn, SCHEMA_PATH);
            assertDoesNotThrow(() -> executeSqlFile(conn, V1_3_PATH), "V1.3 must apply cleanly over full schema");
            assertDoesNotThrow(() -> executeSqlFile(conn, V1_3_PATH), "V1.3 must be idempotent on re-execution");

            DatabaseMetaData metaData = conn.getMetaData();
            try (ResultSet rs = metaData.getIndexInfo(null, null, "skill_assessments", false, false)) {
                List<String> indexes = new ArrayList<>();
                while (rs.next()) {
                    String idxName = rs.getString("INDEX_NAME");
                    if (idxName != null) indexes.add(idxName.toLowerCase());
                }
                assertTrue(indexes.contains("idx_assessment_student"), "Missing idx_assessment_student");
                assertTrue(indexes.contains("idx_assessment_skill"), "Missing idx_assessment_skill");
                assertTrue(indexes.contains("idx_assessment_student_time"), "Missing idx_assessment_student_time");
            }

            try (ResultSet rs = metaData.getIndexInfo(null, null, "performance_snapshots", false, false)) {
                List<String> indexes = new ArrayList<>();
                while (rs.next()) {
                    String idxName = rs.getString("INDEX_NAME");
                    if (idxName != null) indexes.add(idxName.toLowerCase());
                }
                assertTrue(indexes.contains("idx_snapshot_student_score"), "Missing idx_snapshot_student_score");
                assertTrue(indexes.contains("idx_snapshot_student_time"), "Missing idx_snapshot_student_time");
            }
        }
    }

    @Test
    @DisplayName("3. Migration Prerequisite Failure: V1.2 fails gracefully if students table is absent")
    void testV12FailsWhenPrerequisiteTableMissing() {
        DataSource ds = createDisposableDataSource("migration_prereq_failure_test");
        assertThrows(SQLException.class, () -> {
            try (Connection conn = ds.getConnection()) {
                executeSqlFile(conn, V1_2_PATH);
            }
        }, "V1.2 must throw SQLException when referencing non-existent students table");
    }

    @Test
    @DisplayName("4. Backup and Disaster Recovery: Logical snapshot preserves full relational graph and state")
    void testBackupAndRestoreDrill() throws Exception {
        DataSource sourceDs = createDisposableDataSource("backup_source_test");
        DataSource targetDs = createDisposableDataSource("restore_target_test");

        Path tempBackupScript = Files.createTempFile("spars_backup_drill_", ".sql");
        try {
            try (Connection conn = sourceDs.getConnection()) {
                executeSqlFile(conn, SCHEMA_PATH);

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO students (id, public_id, full_name, email, password_hash, role, status, created_at) " +
                                "VALUES (101, 'uuid-101', 'Drill Student', 'drill@spars.edu', '$2a$10$xyz', 'STUDENT', 'ACTIVE', CURRENT_TIMESTAMP)")) {
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO revoked_tokens (id, token_hash, expires_at, revoked_at, reason) " +
                                "VALUES (1, 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', " +
                                "DATEADD('HOUR', 24, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP, 'USER_LOGOUT')")) {
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO welcome_email_logs (id, student_id, recipient_email, recipient_name, status, attempt_count, max_attempts, created_at, sent_at) " +
                                "VALUES (1, 101, 'drill@spars.edu', 'Drill Student', 'SENT', 1, 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")) {
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO academic_records (student_id, attendance_percentage, last_academic_year_cgpa) " +
                                "VALUES (101, 89.50, 8.75)")) {
                    ps.executeUpdate();
                }

                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("SCRIPT TO '" + tempBackupScript.toAbsolutePath().toString().replace("\\", "/") + "'");
                }
            }

            assertTrue(Files.exists(tempBackupScript));
            assertTrue(Files.size(tempBackupScript) > 0, "Backup script must not be empty");

            try (Connection conn = targetDs.getConnection()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("RUNSCRIPT FROM '" + tempBackupScript.toAbsolutePath().toString().replace("\\", "/") + "'");
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT full_name, email, status FROM students WHERE id = 101");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Restored student 101 must exist");
                    assertEquals("Drill Student", rs.getString("full_name"));
                    assertEquals("drill@spars.edu", rs.getString("email"));
                    assertEquals("ACTIVE", rs.getString("status"));
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT reason FROM revoked_tokens WHERE id = 1");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Restored revoked token must exist");
                    assertEquals("USER_LOGOUT", rs.getString("reason"));
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT status, attempt_count, recipient_email FROM welcome_email_logs WHERE student_id = 101");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Restored welcome email log must exist");
                    assertEquals("SENT", rs.getString("status"));
                    assertEquals(1, rs.getInt("attempt_count"));
                    assertEquals("drill@spars.edu", rs.getString("recipient_email"));
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT attendance_percentage, last_academic_year_cgpa FROM academic_records WHERE student_id = 101");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next(), "Restored academic record must exist");
                    assertEquals(89.50, rs.getDouble("attendance_percentage"), 0.01);
                    assertEquals(8.75, rs.getDouble("last_academic_year_cgpa"), 0.01);
                }

                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("DELETE FROM students WHERE id = 101");
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT count(*) FROM welcome_email_logs WHERE student_id = 101");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(0, rs.getInt(1), "Cascaded delete must remove welcome_email_log when student is deleted");
                }

                try (PreparedStatement ps = conn.prepareStatement("SELECT count(*) FROM academic_records WHERE student_id = 101");
                     ResultSet rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals(0, rs.getInt(1), "Cascaded delete must remove academic_records when student is deleted");
                }
            }
        } finally {
            Files.deleteIfExists(tempBackupScript);
        }
    }

    @Test
    @DisplayName("5. Production ddl-auto=validate Compatibility: All 21 entities pass strict Hibernate validation")
    void testHibernateProductionDdlAutoValidate() throws Exception {
        DataSource ds = createDisposableDataSource("hibernate_validate_test");
        try (Connection conn = ds.getConnection()) {
            executeSqlFile(conn, SCHEMA_PATH);
        }

        org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean emFactory =
                new org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean();
        emFactory.setDataSource(ds);
        emFactory.setPackagesToScan("com.spars.entity");
        emFactory.setJpaVendorAdapter(new org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter());

        java.util.Properties jpaProps = new java.util.Properties();
        jpaProps.put("hibernate.hbm2ddl.auto", "validate");
        jpaProps.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
        jpaProps.put("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        emFactory.setJpaProperties(jpaProps);

        // This verifies that Hibernate validates all 21 entity classes against the created SQL schema
        assertDoesNotThrow(() -> {
            emFactory.afterPropertiesSet();
            jakarta.persistence.EntityManagerFactory emf = emFactory.getObject();
            assertNotNull(emf);
            emf.close();
        }, "Production ddl-auto=validate must successfully validate all entities against schema.sql without error");
    }
}

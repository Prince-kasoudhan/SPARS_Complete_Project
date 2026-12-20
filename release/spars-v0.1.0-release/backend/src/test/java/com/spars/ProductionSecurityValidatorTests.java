package com.spars;

import com.spars.config.ProductionSecurityValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

public class ProductionSecurityValidatorTests {

    private static final String STRONG_JWT = "aVeryStrongAndSecureRandomProductionJwtSecretKeyOfAtLeast32Bytes2026!";
    private static final String STRONG_ADMIN_PASS = "SuperSecureAdminPassword2026!#";
    private static final String VALID_ADMIN_EMAIL = "admin@spars.edu";
    private static final String VALID_WEBSITE_URL = "https://spars.edu";
    private static final String VALID_MAIL_HOST = "smtp.sendgrid.net";
    private static final String VALID_MAIL_USER = "spars_smtp_user";
    private static final String VALID_MAIL_PASS = "SuperSecureMailPassword2026!";
    private static final String VALID_MAIL_FROM = "noreply@spars.edu";

    private void setAllValidProductionFields(ProductionSecurityValidator validator) {
        ReflectionTestUtils.setField(validator, "jwtSecret", STRONG_JWT);
        ReflectionTestUtils.setField(validator, "adminPassword", STRONG_ADMIN_PASS);
        ReflectionTestUtils.setField(validator, "adminEmail", VALID_ADMIN_EMAIL);
        ReflectionTestUtils.setField(validator, "websiteUrl", VALID_WEBSITE_URL);
        ReflectionTestUtils.setField(validator, "mailHost", VALID_MAIL_HOST);
        ReflectionTestUtils.setField(validator, "mailUsername", VALID_MAIL_USER);
        ReflectionTestUtils.setField(validator, "mailPassword", VALID_MAIL_PASS);
        ReflectionTestUtils.setField(validator, "mailFrom", VALID_MAIL_FROM);
    }

    private DataSource createMockDataSource() throws Exception {
        DataSource mockDs = mock(DataSource.class);
        Connection mockConn = mock(Connection.class);
        DatabaseMetaData mockMeta = mock(DatabaseMetaData.class);
        when(mockDs.getConnection()).thenReturn(mockConn);
        when(mockConn.getMetaData()).thenReturn(mockMeta);
        when(mockMeta.getDatabaseProductName()).thenReturn("MySQL");
        return mockDs;
    }

    @Test
    @DisplayName("1a: Release startup flag (SPARS_RELEASE=true) without production profile is rejected")
    void testReleaseStartupWithoutProductionProfileThrows() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        when(mockEnv.getProperty("SPARS_RELEASE")).thenReturn("true");
        when(mockEnv.getActiveProfiles()).thenReturn(new String[]{"default"});

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("requires an explicit production profile");
    }

    @Test
    @DisplayName("1b: External database URL (MySQL) without production profile is rejected")
    void testExternalDatabaseWithoutProductionProfileThrows() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        when(mockEnv.getProperty("DB_URL", "")).thenReturn("jdbc:mysql://production-cluster:3306/spars_db");
        when(mockEnv.getActiveProfiles()).thenReturn(new String[]{});

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("requires an explicit production profile");
    }

    @Test
    @DisplayName("2a: Production profile rejects default development JWT secret")
    void testProductionRejectsDefaultJwtSecret() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "jwtSecret", ProductionSecurityValidator.DEFAULT_DEV_JWT);

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("default development JWT secret");
    }

    @Test
    @DisplayName("2b: Production profile rejects missing or blank JWT secret")
    void testProductionRejectsMissingOrBlankJwtSecret() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "jwtSecret", "   ");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without a configured JWT secret");
    }

    @Test
    @DisplayName("2c: Production profile rejects weak JWT secret (< 32 characters)")
    void testProductionRejectsWeakJwtSecret() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "jwtSecret", "tooShortSecretKey123");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("weak JWT secret");
    }

    @Test
    @DisplayName("2d: Production profile rejects template placeholder in JWT secret")
    void testProductionRejectsPlaceholderJwtSecret() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "jwtSecret", "CHANGE_ME_GENERATE_AT_LEAST_32_CHAR_RANDOM_SECRET_KEY_HERE_2026");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("unconfigured template placeholder for JWT_SECRET");
    }

    @Test
    @DisplayName("3a: Production profile rejects default administrative password")
    void testProductionRejectsDefaultAdminPassword() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "adminPassword", ProductionSecurityValidator.DEFAULT_DEV_ADMIN_PASS);

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("default administrative bootstrap password");
    }

    @Test
    @DisplayName("3b: Production profile rejects weak administrative password (< 8 characters)")
    void testProductionRejectsWeakAdminPassword() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "adminPassword", "12345");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("weak administrative bootstrap password");
    }

    @Test
    @DisplayName("3c: Production profile rejects missing or blank admin email")
    void testProductionRejectsMissingAdminEmail() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "adminEmail", "  ");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without an administrative email address");
    }

    @Test
    @DisplayName("3d: Production profile rejects template placeholder in admin password")
    void testProductionRejectsPlaceholderAdminPassword() {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "adminPassword", "CHANGE_ME_GENERATE_STRONG_ADMIN_PASSWORD_MIN_16_CHARS");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("unconfigured template placeholder for SPARS_ADMIN_PASSWORD");
    }

    @Test
    @DisplayName("4: Production profile rejects embedded H2 database")
    void testProductionRejectsH2Database() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        Connection mockConn = mock(Connection.class);
        DatabaseMetaData mockMeta = mock(DatabaseMetaData.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);
        when(mockDs.getConnection()).thenReturn(mockConn);
        when(mockConn.getMetaData()).thenReturn(mockMeta);
        when(mockMeta.getDatabaseProductName()).thenReturn("H2");

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("embedded H2 database");
    }

    @Test
    @DisplayName("5a: Production profile rejects missing or blank SPARS_WEBSITE_URL")
    void testProductionRejectsMissingWebsiteUrl() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "websiteUrl", "   ");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without a configured SPARS_WEBSITE_URL");
    }

    @Test
    @DisplayName("5b: Production profile rejects insecure HTTP SPARS_WEBSITE_URL")
    void testProductionRejectsInsecureHttpWebsiteUrl() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "websiteUrl", "http://insecure-spars.edu");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("must use the HTTPS protocol");
    }

    @Test
    @DisplayName("5c: Production profile rejects placeholder or localhost SPARS_WEBSITE_URL")
    void testProductionRejectsPlaceholderWebsiteUrl() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "websiteUrl", "https://spars.yourdomain.com");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("unconfigured placeholder or localhost for SPARS_WEBSITE_URL");
    }

    @Test
    @DisplayName("6a: Production profile rejects missing or blank SMTP host")
    void testProductionRejectsMissingSmtpHost() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "mailHost", "");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without configured SMTP host");
    }

    @Test
    @DisplayName("6b: Production profile rejects placeholder or localhost SMTP host")
    void testProductionRejectsPlaceholderSmtpHost() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "mailHost", "localhost");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("unconfigured placeholder or localhost for SPARS_MAIL_HOST");
    }

    @Test
    @DisplayName("6c: Production profile rejects missing SMTP credentials")
    void testProductionRejectsMissingSmtpCredentials() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "mailPassword", "");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without valid SMTP password");
    }

    @Test
    @DisplayName("6d: Production profile rejects invalid or missing sender email")
    void testProductionRejectsInvalidSenderEmail() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = createMockDataSource();
        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        ReflectionTestUtils.setField(validator, "mailFrom", "invalid-email-no-at-sign");

        IllegalStateException ex = assertThrows(IllegalStateException.class, validator::run);
        assertThat(ex.getMessage()).contains("without a valid sender email address");
    }

    @Test
    @DisplayName("7: Valid production configuration is accepted without error")
    void testProductionAcceptsValidStrongConfiguration() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        Connection mockConn = mock(Connection.class);
        DatabaseMetaData mockMeta = mock(DatabaseMetaData.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);
        when(mockDs.getConnection()).thenReturn(mockConn);
        when(mockConn.getMetaData()).thenReturn(mockMeta);
        when(mockMeta.getDatabaseProductName()).thenReturn("MySQL");

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);

        assertDoesNotThrow(() -> validator.run());
    }

    @Test
    @DisplayName("8: Non-production development/test profiles permit local defaults without exception")
    void testNonProductionPermitsDevDefaults() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(false);
        when(mockEnv.getProperty("SPARS_RELEASE")).thenReturn(null);
        when(mockEnv.getProperty("DB_URL", "")).thenReturn("");
        when(mockEnv.getProperty("spring.datasource.url", "")).thenReturn("");

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        ReflectionTestUtils.setField(validator, "jwtSecret", ProductionSecurityValidator.DEFAULT_DEV_JWT);
        ReflectionTestUtils.setField(validator, "adminPassword", ProductionSecurityValidator.DEFAULT_DEV_ADMIN_PASS);

        assertDoesNotThrow(() -> validator.run());
        verifyNoInteractions(mockDs);
    }

    @Test
    @DisplayName("9: Production profile permits missing or unconfigured SMTP credentials when email sending is paused")
    void testProductionPermitsMissingSmtpWhenEmailSendingPaused() throws Exception {
        Environment mockEnv = mock(Environment.class);
        DataSource mockDs = mock(DataSource.class);
        Connection mockConn = mock(Connection.class);
        DatabaseMetaData mockMeta = mock(DatabaseMetaData.class);

        when(mockEnv.acceptsProfiles(any(Profiles.class))).thenReturn(true);
        when(mockDs.getConnection()).thenReturn(mockConn);
        when(mockConn.getMetaData()).thenReturn(mockMeta);
        when(mockMeta.getDatabaseProductName()).thenReturn("MySQL");

        ProductionSecurityValidator validator = new ProductionSecurityValidator(mockEnv, mockDs);
        setAllValidProductionFields(validator);
        // Explicitly pause email sending
        ReflectionTestUtils.setField(validator, "mailEnabled", false);
        // SMTP credentials and host are blank/unconfigured
        ReflectionTestUtils.setField(validator, "mailHost", "");
        ReflectionTestUtils.setField(validator, "mailUsername", "");
        ReflectionTestUtils.setField(validator, "mailPassword", "");
        ReflectionTestUtils.setField(validator, "mailFrom", "");

        assertDoesNotThrow(() -> validator.run());
    }
}

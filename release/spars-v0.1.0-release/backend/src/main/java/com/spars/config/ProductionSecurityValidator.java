package com.spars.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.Arrays;

@Component
public class ProductionSecurityValidator implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductionSecurityValidator.class);

    public static final String DEFAULT_DEV_JWT = "sparsSecretKeyForJwtTokenGeneration2026SecureKeyWithAtLeast256BitsLength";
    public static final String DEFAULT_DEV_ADMIN_PASS = "Admin@Spars2026!";
    private static final int MIN_JWT_SECRET_LENGTH = 32;
    private static final int MIN_ADMIN_PASSWORD_LENGTH = 8;

    private final Environment environment;
    private final DataSource dataSource;

    @Value("${spars.jwt.secret:}")
    private String jwtSecret;

    @Value("${spars.admin.password:}")
    private String adminPassword;

    @Value("${spars.admin.email:}")
    private String adminEmail;

    @Value("${spars.website.url:}")
    private String websiteUrl;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${spars.mail.from:}")
    private String mailFrom;

    @Value("${spars.mail.enabled:${SPARS_EMAIL_SENDING_ENABLED:true}}")
    private boolean mailEnabled = true;

    public ProductionSecurityValidator(Environment environment, DataSource dataSource) {
        this.environment = environment;
        this.dataSource = dataSource;
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void setMailEnabledForTesting(boolean mailEnabled) {
        this.mailEnabled = mailEnabled;
    }

    @Override
    public void run(String... args) throws Exception {
        boolean isProdProfile = environment.acceptsProfiles(Profiles.of("prod", "production"));

        // Detect if the application is starting in a release/production environment
        boolean isReleaseFlag = "true".equalsIgnoreCase(environment.getProperty("SPARS_RELEASE")) ||
                                "true".equalsIgnoreCase(environment.getProperty("spars.release")) ||
                                "production".equalsIgnoreCase(environment.getProperty("SPARS_ENV")) ||
                                "production".equalsIgnoreCase(environment.getProperty("ENVIRONMENT"));

        String rawDbUrl = environment.getProperty("DB_URL", "");
        String springDsUrl = environment.getProperty("spring.datasource.url", "");
        boolean hasExternalDb = isExternalDatabaseUrl(rawDbUrl) || isExternalDatabaseUrl(springDsUrl);

        // 1. Enforce that release/production environments MUST explicitly activate a valid production profile
        if ((isReleaseFlag || hasExternalDb) && !isProdProfile) {
            String activeProfilesStr = Arrays.toString(environment.getActiveProfiles());
            throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                    "Production/release deployment requires an explicit production profile ('prod' or 'production'). " +
                    "Active profiles: " + activeProfilesStr + ". " +
                    "Cannot silently boot with development profile or fallback credentials. " +
                    "Please set SPRING_PROFILES_ACTIVE=prod.");
        }

        // 2. When the production profile is active, strictly audit secrets and database standards
        if (isProdProfile) {
            log.info("Production Security Validator: Auditing active configuration against production standards...");

            // A. Validate JWT secret
            if (jwtSecret == null || jwtSecret.isBlank()) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production without a configured JWT secret. " +
                        "Please configure a cryptographically secure JWT_SECRET environment variable.");
            }
            if (DEFAULT_DEV_JWT.equals(jwtSecret.trim())) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with the default development JWT secret. " +
                        "Please configure a cryptographically secure JWT_SECRET environment variable.");
            }
            if (jwtSecret.trim().length() < MIN_JWT_SECRET_LENGTH) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with a weak JWT secret. " +
                        "JWT secret must be at least " + MIN_JWT_SECRET_LENGTH + " characters (256 bits). " +
                        "Please configure a stronger JWT_SECRET environment variable.");
            }
            if (jwtSecret.contains("CHANGE_ME")) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with an unconfigured template placeholder for JWT_SECRET. " +
                        "Please configure a genuine secret.");
            }

            // B. Validate Admin Email
            if (adminEmail == null || adminEmail.isBlank()) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production without an administrative email address. " +
                        "Please configure the SPARS_ADMIN_EMAIL environment variable.");
            }

            // C. Validate Admin Password
            if (adminPassword == null || adminPassword.isBlank()) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production without an administrative bootstrap password. " +
                        "Please configure a strong SPARS_ADMIN_PASSWORD environment variable.");
            }
            if (DEFAULT_DEV_ADMIN_PASS.equals(adminPassword.trim())) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with the default administrative bootstrap password. " +
                        "Please configure a strong SPARS_ADMIN_PASSWORD environment variable.");
            }
            if (adminPassword.trim().length() < MIN_ADMIN_PASSWORD_LENGTH) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with a weak administrative bootstrap password (minimum " +
                        MIN_ADMIN_PASSWORD_LENGTH + " characters). " +
                        "Please configure a strong SPARS_ADMIN_PASSWORD environment variable.");
            }
            if (adminPassword.contains("CHANGE_ME")) {
                throw new IllegalStateException("CRITICAL PRODUCTION SECURITY VIOLATION: " +
                        "The application cannot start in production with an unconfigured template placeholder for SPARS_ADMIN_PASSWORD. " +
                        "Please configure a genuine strong password.");
            }

            // D. Enforce that production does not use embedded/in-memory H2 database
            if (isH2Url(rawDbUrl) || isH2Url(springDsUrl)) {
                throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                        "Production profile cannot operate on an embedded H2 database. " +
                        "Please provide a production MySQL 8 JDBC connection URL via DB_URL.");
            }

            if (dataSource != null) {
                try (Connection conn = dataSource.getConnection()) {
                    if (conn != null) {
                        DatabaseMetaData meta = conn.getMetaData();
                        String dbProduct = meta != null ? meta.getDatabaseProductName() : null;
                        if (dbProduct != null && dbProduct.toLowerCase().contains("h2")) {
                            throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                                    "Production profile cannot operate on an embedded H2 database. " +
                                    "Please provide a production MySQL 8 JDBC connection URL via DB_URL.");
                        }
                    }
                }
            }

            // E. Validate SPARS_WEBSITE_URL (Production requires a valid HTTPS URL)
            if (websiteUrl == null || websiteUrl.isBlank()) {
                throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                        "The application cannot start in production without a configured SPARS_WEBSITE_URL. " +
                        "Please configure a valid HTTPS URL (e.g. https://spars.yourdomain.com).");
            }
            String trimmedUrl = websiteUrl.trim();
            if (trimmedUrl.contains("CHANGE_ME") || trimmedUrl.contains("yourdomain.com") || trimmedUrl.contains("localhost")) {
                throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                        "The application cannot start in production with an unconfigured placeholder or localhost for SPARS_WEBSITE_URL. " +
                        "Please configure the genuine production HTTPS website URL.");
            }
            if (!trimmedUrl.startsWith("https://")) {
                throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                        "Production SPARS_WEBSITE_URL must use the HTTPS protocol (e.g. https://spars.yourdomain.com). " +
                        "Insecure HTTP or invalid protocol is rejected.");
            }

            // F. Validate SMTP Mail Configuration
            if (mailEnabled) {
                if (mailHost == null || mailHost.isBlank()) {
                    throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                            "The application cannot start in production without configured SMTP host. " +
                            "Please configure SPARS_MAIL_HOST.");
                }
                if (mailHost.contains("CHANGE_ME") || "localhost".equalsIgnoreCase(mailHost.trim())) {
                    throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                            "The application cannot start in production with an unconfigured placeholder or localhost for SPARS_MAIL_HOST.");
                }
                if (mailUsername == null || mailUsername.isBlank() || mailUsername.contains("CHANGE_ME")) {
                    throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                            "The application cannot start in production without valid SMTP username. " +
                            "Please configure SPARS_MAIL_USERNAME.");
                }
                if (mailPassword == null || mailPassword.isBlank() || mailPassword.contains("CHANGE_ME")) {
                    throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                            "The application cannot start in production without valid SMTP password. " +
                            "Please configure SPARS_MAIL_PASSWORD.");
                }
                if (mailFrom == null || mailFrom.isBlank() || mailFrom.contains("CHANGE_ME") || !mailFrom.contains("@")) {
                    throw new IllegalStateException("CRITICAL PRODUCTION CONFIGURATION VIOLATION: " +
                            "The application cannot start in production without a valid sender email address. " +
                            "Please configure SPARS_MAIL_FROM.");
                }
                log.info("Production Security Validator: Verified that production configuration uses custom secrets, external database, secure HTTPS website URL, and valid SMTP configuration.");
            } else {
                log.info("Production Security Validator: Outbound email sending is explicitly PAUSED (spars.mail.enabled=false / SPARS_EMAIL_SENDING_ENABLED=false). SMTP credentials validation skipped.");
            }
        }
    }

    private boolean isExternalDatabaseUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        String lower = url.toLowerCase().trim();
        if (lower.contains(":h2:")) {
            return false;
        }
        return lower.startsWith("jdbc:mysql:") ||
               lower.startsWith("jdbc:mariadb:") ||
               lower.startsWith("jdbc:postgresql:") ||
               lower.startsWith("jdbc:oracle:");
    }

    private boolean isH2Url(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return url.toLowerCase().contains(":h2:");
    }
}

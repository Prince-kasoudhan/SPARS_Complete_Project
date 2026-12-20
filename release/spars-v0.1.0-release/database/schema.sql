-- ============================================================================
-- SPARS: Student Performance Analyzer and Recommendation System
-- Complete Relational Database Schema (MySQL 8 / Hibernate Compliant)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS spars_db;
USE spars_db;

-- 1. Student / User Accounts
CREATE TABLE IF NOT EXISTS students (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(190) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(30),
    role VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    profile_completed BOOLEAN NOT NULL DEFAULT FALSE,
    google_subject VARCHAR(100) UNIQUE NULL,
    auth_provider VARCHAR(30) NOT NULL DEFAULT 'LOCAL',
    avatar_url VARCHAR(500) NULL,
    bio VARCHAR(500) NULL,
    last_name_change_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_student_email (email),
    INDEX idx_student_role (role),
    INDEX idx_student_status (status),
    INDEX idx_student_google_sub (google_subject)
);

-- 2. Academic Records
CREATE TABLE IF NOT EXISTS academic_records (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL UNIQUE,
    college_email VARCHAR(190),
    is_lateral_student BOOLEAN,
    class12_completed BOOLEAN,
    class12_percentage DECIMAL(5,2),
    class12_stream VARCHAR(50),
    diploma_completed BOOLEAN,
    diploma_course VARCHAR(120),
    diploma_branch VARCHAR(120),
    last_semester_sgpa DECIMAL(4,2),
    last_academic_year_cgpa DECIMAL(4,2),
    attendance_percentage DECIMAL(5,2),
    active_backlogs INT,
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 3. Legacy Skill Profiles (Maintained for Backward Compatibility)
CREATE TABLE IF NOT EXISTS skill_profiles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL UNIQUE,
    leet_code_profile BOOLEAN,
    leet_code_url VARCHAR(500),
    leet_code_questions_solved INT,
    technical_skills VARCHAR(1000),
    skill_level VARCHAR(20),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 4. Master Skill Categories
CREATE TABLE IF NOT EXISTS skill_categories (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    category_name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

-- 5. Master Skill Catalog
CREATE TABLE IF NOT EXISTS skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    skill_name VARCHAR(100) NOT NULL UNIQUE,
    category_id BIGINT NOT NULL,
    description TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    INDEX idx_skill_category (category_id),
    FOREIGN KEY (category_id) REFERENCES skill_categories(id) ON DELETE RESTRICT
);

-- 6. Student Skills (Evidence-Based Skill Mapping)
CREATE TABLE IF NOT EXISTS student_skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    self_reported_level VARCHAR(20) DEFAULT 'BEGINNER',
    assessment_score DECIMAL(5,2),
    assessment_status VARCHAR(30) NOT NULL DEFAULT 'NOT_ASSESSED',
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    UNIQUE KEY uk_student_skill (student_id, skill_id),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT
);

-- 7. Skill Assessments (Historical Evaluation Records)
CREATE TABLE IF NOT EXISTS skill_assessments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    assessment_type VARCHAR(30) NOT NULL DEFAULT 'QUIZ',
    score DECIMAL(5,2) NOT NULL,
    max_score DECIMAL(5,2) NOT NULL,
    assessed_at DATETIME NOT NULL,
    assessment_version VARCHAR(30) NOT NULL DEFAULT 'v2.0-evidence-based',
    INDEX idx_assessment_student (student_id),
    INDEX idx_assessment_skill (skill_id),
    INDEX idx_assessment_student_time (student_id, assessed_at),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT
);

-- 8. Student Projects
CREATE TABLE IF NOT EXISTS student_projects (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    project_name VARCHAR(150) NOT NULL,
    technologies_used VARCHAR(500) NOT NULL,
    description VARCHAR(2000),
    project_url VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_project_student (student_id),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 9. Project Technologies Mapping (Normalized Relational Table; Kept for backward compatibility with normalized scripts while student_projects.technologies_used stores active runtime tech)
CREATE TABLE IF NOT EXISTS project_technologies (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    project_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    UNIQUE KEY uk_project_technology (project_id, skill_id),
    FOREIGN KEY (project_id) REFERENCES student_projects(id) ON DELETE CASCADE,
    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT
);

-- 10. Internships
CREATE TABLE IF NOT EXISTS internships (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    internship_name VARCHAR(120) NOT NULL,
    organization_name VARCHAR(150),
    internship_type VARCHAR(20) NOT NULL,
    start_date DATE,
    end_date DATE,
    certificate_storage_key VARCHAR(500),
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_internship_student (student_id),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 11. Certificates (Reserved Schema Structure; Kept for backward compatibility with external storage scripts while active certificate uploads are tracked directly in internships.certificate_storage_key)
CREATE TABLE IF NOT EXISTS certificates (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    internship_id BIGINT,
    original_filename VARCHAR(255) NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'NOT_VERIFIED',
    uploaded_at DATETIME NOT NULL,
    verified_at DATETIME,
    INDEX idx_cert_student (student_id),
    INDEX idx_cert_internship (internship_id),
    INDEX idx_cert_status (verification_status),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    FOREIGN KEY (internship_id) REFERENCES internships(id) ON DELETE SET NULL
);

-- 12. External Profiles (LeetCode, GitHub, HackerRank, Codeforces)
CREATE TABLE IF NOT EXISTS external_profiles (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    platform VARCHAR(30) NOT NULL,
    profile_url VARCHAR(500) NOT NULL,
    platform_username VARCHAR(150),
    ownership_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    data_status VARCHAR(30) NOT NULL DEFAULT 'UNVERIFIED',
    verified_question_count INT,
    self_reported_question_count INT,
    verification_method VARCHAR(30),
    source_checked_at DATETIME,
    last_verified_at DATETIME,
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_ext_profile_student (student_id),
    INDEX idx_ext_profile_platform_user (platform, platform_username),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 13. External Profile Verification Attempts (Auditable Log)
CREATE TABLE IF NOT EXISTS external_profile_verification_attempts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    external_profile_id BIGINT NOT NULL,
    verification_method VARCHAR(30) NOT NULL,
    result VARCHAR(30) NOT NULL,
    reason_code VARCHAR(50) NOT NULL,
    attempted_at DATETIME NOT NULL,
    INDEX idx_attempt_profile (external_profile_id),
    INDEX idx_attempt_time (attempted_at),
    FOREIGN KEY (external_profile_id) REFERENCES external_profiles(id) ON DELETE CASCADE
);

-- 14. Master Career Domains
CREATE TABLE IF NOT EXISTS career_domains (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    domain_name VARCHAR(120) NOT NULL UNIQUE,
    description TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- 15. Career Domain Required Skills
CREATE TABLE IF NOT EXISTS career_domain_skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    career_domain_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    required_level VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    importance_weight DECIMAL(4,2) NOT NULL DEFAULT 1.0,
    is_core_skill BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE KEY uk_domain_skill (career_domain_id, skill_id),
    INDEX idx_cds_skill (skill_id),
    FOREIGN KEY (career_domain_id) REFERENCES career_domains(id) ON DELETE CASCADE,
    FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT
);

-- 16. Performance Snapshots (Auditable Historical Calculations)
CREATE TABLE IF NOT EXISTS performance_snapshots (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    readiness_score DECIMAL(5,2),
    academic_score DECIMAL(5,2),
    coding_score DECIMAL(5,2),
    skills_score DECIMAL(5,2),
    projects_score DECIMAL(5,2),
    internship_score DECIMAL(5,2),
    data_coverage DECIMAL(5,2) NOT NULL,
    calculation_version VARCHAR(30) NOT NULL DEFAULT 'v2.0-evidence-based',
    calculated_at DATETIME NOT NULL,
    INDEX idx_snapshot_student (student_id),
    INDEX idx_snapshot_time (calculated_at),
    INDEX idx_snapshot_student_score (student_id, readiness_score),
    INDEX idx_snapshot_student_time (student_id, calculated_at),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 17. Actionable Student Recommendations
CREATE TABLE IF NOT EXISTS student_recommendations (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    career_domain_id BIGINT,
    recommendation_type VARCHAR(30) NOT NULL,
    title VARCHAR(200) NOT NULL,
    reason TEXT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    calculation_version VARCHAR(30) NOT NULL DEFAULT 'v2.0-evidence-based',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL,
    updated_at DATETIME,
    INDEX idx_rec_student_status (student_id, status),
    INDEX idx_rec_priority (priority),
    INDEX idx_rec_domain (career_domain_id),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    FOREIGN KEY (career_domain_id) REFERENCES career_domains(id) ON DELETE SET NULL
);

-- 18. Audit Logs
CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    action VARCHAR(60) NOT NULL,
    performed_by VARCHAR(190) NOT NULL,
    target_entity VARCHAR(190),
    details TEXT,
    timestamp DATETIME NOT NULL,
    INDEX idx_audit_timestamp (timestamp),
    INDEX idx_audit_action (action)
);

-- 19. Contact Verification OTPs (Email and Mobile Changes)
CREATE TABLE IF NOT EXISTS contact_verification_otps (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    contact_type VARCHAR(20) NOT NULL,
    current_contact VARCHAR(190) NOT NULL,
    new_contact VARCHAR(190) NOT NULL,
    otp_hash VARCHAR(255) NOT NULL,
    expires_at DATETIME NOT NULL,
    resend_available_at DATETIME NOT NULL,
    attempts_remaining INT NOT NULL DEFAULT 3,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL,
    verified_at DATETIME NULL,
    INDEX idx_cvo_student (student_id),
    INDEX idx_cvo_lookup (student_id, contact_type, verified),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);

-- 20. Revoked JWT Tokens (Persistent Logout Revocation)
CREATE TABLE IF NOT EXISTS revoked_tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME NOT NULL,
    revoked_at DATETIME NOT NULL,
    reason VARCHAR(100),
    INDEX idx_revoked_token_hash (token_hash),
    INDEX idx_revoked_token_expires_at (expires_at)
);

-- 21. Welcome Email Logs (Automatic Post-Registration Email Delivery & Deduplication)
CREATE TABLE IF NOT EXISTS welcome_email_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL UNIQUE,
    recipient_email VARCHAR(190) NOT NULL,
    recipient_name VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    last_error VARCHAR(500),
    created_at DATETIME NOT NULL,
    sent_at DATETIME,
    last_attempt_at DATETIME,
    INDEX idx_welcome_email_student (student_id),
    INDEX idx_welcome_email_status (status),
    FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);



# Data Dictionary

| Table | Purpose | Key fields | Primary / Foreign Keys & Indexes |
|---|---|---|---|
| `students` | Core student profile & credentials | `id`, `public_id`, `full_name`, `email`, `password_hash`, `phone`, `account_status`, `role` | PK: `id`, UNIQUE: `email`, `public_id` |
| `academic_records` | Academic history & backlog tracking | `id`, `student_id`, `class10_percentage`, `class12_percentage`, `last_academic_year_cgpa`, `active_backlogs` | PK: `id`, FK: `student_id` -> `students.id`, UNIQUE: `student_id` |
| `skill_categories` | Skill taxonomy classifications | `id`, `category_name`, `description` | PK: `id`, UNIQUE: `category_name` |
| `skills` | Master skill catalog | `id`, `skill_name`, `category_id`, `description`, `active` | PK: `id`, FK: `category_id` -> `skill_categories.id`, UNIQUE: `skill_name`, INDEX: `idx_skill_category` |
| `student_skills` | Student-skill relationships & evidence | `id`, `student_id`, `skill_id`, `self_reported_level`, `assessment_score`, `assessment_status` | PK: `id`, FK: `student_id`, `skill_id`, UNIQUE: `uk_student_skill (student_id, skill_id)` |
| `skill_assessments` | Quiz attempts & assessment history | `id`, `student_id`, `skill_id`, `score`, `max_score`, `assessment_type`, `assessed_at` | PK: `id`, FK: `student_id`, `skill_id`, INDEX: `idx_assessment_student`, `idx_assessment_skill`, `idx_assessment_student_time` |
| `student_projects` | Student portfolio projects | `id`, `student_id`, `project_name`, `technologies_used`, `description`, `project_url` | PK: `id`, FK: `student_id` -> `students.id`, INDEX: `idx_project_student` |
| `project_technologies` | Normalized project-skill mapping | `id`, `project_id`, `skill_id` | PK: `id`, FK: `project_id`, `skill_id`, UNIQUE: `uk_project_technology` |
| `internships` | Work experience & internship records | `id`, `student_id`, `internship_name`, `organization_name`, `internship_type`, `certificate_storage_key` | PK: `id`, FK: `student_id` -> `students.id`, INDEX: `idx_internship_student` |
| `certificates` | Uploaded credentials & verification | `id`, `student_id`, `internship_id`, `original_filename`, `storage_key`, `verification_status` | PK: `id`, FK: `student_id`, `internship_id`, INDEX: `idx_cert_student`, `idx_cert_internship`, `idx_cert_status` |
| `external_profiles` | External platform links & metrics | `id`, `student_id`, `platform`, `profile_url`, `platform_username`, `ownership_status`, `data_status` | PK: `id`, FK: `student_id`, INDEX: `idx_ext_profile_student`, `idx_ext_profile_platform_user` |
| `external_profile_verification_attempts` | External verification audit trail | `id`, `external_profile_id`, `verification_method`, `result`, `reason_code`, `attempted_at` | PK: `id`, FK: `external_profile_id`, INDEX: `idx_attempt_profile`, `idx_attempt_time` |
| `career_domains` | Target industry career roles | `id`, `domain_name`, `description`, `active` | PK: `id`, UNIQUE: `domain_name` |
| `career_domain_skills` | Required/preferred skills per domain | `id`, `career_domain_id`, `skill_id`, `required_level`, `importance_weight`, `is_core_skill` | PK: `id`, FK: `career_domain_id`, `skill_id`, UNIQUE: `uk_domain_skill (career_domain_id, skill_id)`, INDEX: `idx_cds_skill` |
| `student_recommendations`| Generated career recommendations | `id`, `student_id`, `career_domain_id`, `recommendation_type`, `title`, `reason`, `priority`, `status` | PK: `id`, FK: `student_id`, `career_domain_id`, INDEX: `idx_rec_student_status`, `idx_rec_priority`, `idx_rec_domain` |
| `performance_snapshots` | Historical student progress tracking | `id`, `student_id`, `readiness_score`, `academic_score`, `coding_score`, `skills_score`, `data_coverage`, `calculated_at` | PK: `id`, FK: `student_id`, INDEX: `idx_snapshot_student`, `idx_snapshot_time`, `idx_snapshot_student_score`, `idx_snapshot_student_time` |
| `audit_logs` | Security and administrative audit trail | `id`, `action`, `performed_by`, `target_entity`, `details`, `timestamp` | PK: `id`, INDEX: `idx_audit_timestamp`, `idx_audit_action` |
| `contact_verification_otps` | 2FA / contact verification tokens | `id`, `student_id`, `contact_type`, `current_contact`, `new_contact`, `otp_hash`, `expires_at` | PK: `id`, FK: `student_id`, INDEX: `idx_otp_student_type` |
| `revoked_tokens` | Persistent JWT logout revocation | `id`, `token_hash`, `expires_at`, `revoked_at`, `reason` | PK: `id`, UNIQUE: `token_hash`, INDEX: `idx_revoked_tokens_expires_at` |
| `welcome_email_logs` | Welcome email delivery audit trail | `id`, `student_id`, `recipient_email`, `status`, `attempt_count`, `last_attempt_at`, `sent_at` | PK: `id`, UNIQUE: `student_id`, INDEX: `idx_welcome_email_student`, `idx_welcome_email_status` |

**Strict Architectural Invariant:**
No `course` or `branch` columns are included in any table, DTO, or payload across the entire SPARS application architecture.

-- ============================================================================
-- SPARS Database Migration V1.3: Performance & Relationship Indexes
-- ============================================================================
-- This migration adds performance and foreign-key relationship indexes
-- across skill assessments, projects, internships, certificates, recommendations,
-- snapshots, and skill catalog tables without dropping or altering data.
-- ============================================================================

-- 1. Skill Assessments Query & Sort Indexes
CREATE INDEX IF NOT EXISTS idx_assessment_student ON skill_assessments (student_id);
CREATE INDEX IF NOT EXISTS idx_assessment_skill ON skill_assessments (skill_id);
CREATE INDEX IF NOT EXISTS idx_assessment_student_time ON skill_assessments (student_id, assessed_at);

-- 2. Student Foreign-Key Relationship Indexes
CREATE INDEX IF NOT EXISTS idx_project_student ON student_projects (student_id);
CREATE INDEX IF NOT EXISTS idx_internship_student ON internships (student_id);

-- 3. Career Recommendations Domain Foreign-Key Index
CREATE INDEX IF NOT EXISTS idx_rec_domain ON student_recommendations (career_domain_id);

-- 4. Performance Snapshots Optimization Indexes
CREATE INDEX IF NOT EXISTS idx_snapshot_student_score ON performance_snapshots (student_id, readiness_score);
CREATE INDEX IF NOT EXISTS idx_snapshot_student_time ON performance_snapshots (student_id, calculated_at);

-- 5. Master Skill and Domain Skill Foreign-Key Indexes
CREATE INDEX IF NOT EXISTS idx_skill_category ON skills (category_id);
CREATE INDEX IF NOT EXISTS idx_cds_skill ON career_domain_skills (skill_id);

-- 6. Certificates Relationship & Status Indexes
CREATE INDEX IF NOT EXISTS idx_cert_student ON certificates (student_id);
CREATE INDEX IF NOT EXISTS idx_cert_internship ON certificates (internship_id);
CREATE INDEX IF NOT EXISTS idx_cert_status ON certificates (verification_status);

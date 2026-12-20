USE spars_db;

-- Initial Demo Student (Password is 'Password@123', hashed with BCrypt)
INSERT INTO students (id, public_id, full_name, email, password_hash, phone, created_at)
VALUES (1, 'a1b2c3d4-e5f6-7890-abcd-ef1234567890', 'Alex Mercer', 'alex.mercer@spars.edu', '$2a$10$wTfZjO5zG7kXGzZ1vL9aOeW3L2k4X5r8Q9v3j8a1Z8r3c2x8u9y1K', '+1-555-0199', NOW())
ON DUPLICATE KEY UPDATE full_name=VALUES(full_name);

-- Academic Record for Alex
INSERT INTO academic_records (id, student_id, college_email, is_lateral_student, class12_completed, class12_percentage, class12_stream, diploma_completed, diploma_course, diploma_branch, last_semester_sgpa, last_academic_year_cgpa, attendance_percentage, active_backlogs)
VALUES (1, 1, 'alex.mercer@spars.edu', FALSE, TRUE, 92.50, 'Science', FALSE, NULL, NULL, 8.75, 8.50, 91.50, 0)
ON DUPLICATE KEY UPDATE last_academic_year_cgpa=VALUES(last_academic_year_cgpa);

-- Skill Profile for Alex
INSERT INTO skill_profiles (id, student_id, leet_code_profile, leet_code_url, leet_code_questions_solved, technical_skills, skill_level)
VALUES (1, 1, TRUE, 'https://leetcode.com/u/alexmercer', 215, 'Java, Spring Boot, React, MySQL, Docker, REST APIs, Git', 'ADVANCED')
ON DUPLICATE KEY UPDATE leet_code_questions_solved=VALUES(leet_code_questions_solved);

-- Projects for Alex
INSERT INTO student_projects (id, student_id, project_name, technologies_used, description, project_url)
VALUES 
(1, 1, 'Distributed Task Orchestrator', 'Java, Spring Boot, Redis, RabbitMQ', 'High-throughput asynchronous task execution engine with dead-letter queueing.', 'https://github.com/alex/task-orchestrator'),
(2, 1, 'SPARS Analytics Frontend', 'React 19, Vite, CSS Grid, Charting', 'Dynamic student performance dashboard with real-time ML recommendation feedback.', 'https://github.com/alex/spars-ui')
ON DUPLICATE KEY UPDATE project_name=VALUES(project_name);

-- Internships for Alex
INSERT INTO internships (id, student_id, internship_name, internship_type, certificate_storage_key)
VALUES 
(1, 1, 'Backend Systems Engineering Intern at CloudCore Labs', 'PHYSICAL', NULL)
ON DUPLICATE KEY UPDATE internship_name=VALUES(internship_name);

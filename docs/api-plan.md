# SPARS API Specification

Base URL: `/api`

## Authentication & Security
- `POST /auth/register` — Register student with credentials (returns JWT token and student details)
- `POST /auth/login` — Authenticate student credentials (returns JWT token)
- `GET /auth/me` — Return currently authenticated student profile

## Students
- `GET /students` — List all registered students (Protected)
- `GET /students/{id}` — Retrieve student by ID (Returns 404 if not found)
- `POST /students` — Create basic student record

## Academic Records
- `GET /students/{id}/academic` — Retrieve student's academic record
- `PUT /students/{id}/academic` — Create or update academic record with bounds validation (SGPA/CGPA 0.0–10.0, Percentage 0.0–100.0)

## Skills & Coding Profile
- `GET /students/{id}/skills` — Retrieve student's coding profile & technical skills
- `PUT /students/{id}/skills` — Create or update skill profile (LeetCode metrics & skills tags)

## Projects Portfolio
- `GET /students/{id}/projects` — List all projects for student
- `POST /students/{id}/projects` — Add project to student portfolio
- `PUT /projects/{projectId}` — Update existing project
- `DELETE /projects/{projectId}` — Delete project (204 No Content)

## Internships & Certificates
- `GET /students/{id}/internships` — List student internships
- `POST /students/{id}/internships` — Add internship (VIRTUAL or PHYSICAL)
- `POST /internships/{id}/certificate` — Upload certificate file (PDF, PNG, JPG max 5MB outside public web root)
- `GET /internships/{id}/certificate` — Download or inline view certificate file

## Dashboard & Analytics
- `GET /students/{id}/dashboard` — Aggregated dashboard with persisted records, metrics, and ML analysis
- `POST /students/{id}/analyze` — Trigger real-time profile analysis with ML model
- `GET /students/{id}/recommendations` — Fetch current explainable recommendations

## Health
- `GET /health` — Public service health check

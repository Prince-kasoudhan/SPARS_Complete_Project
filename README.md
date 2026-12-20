# SPARS — Student Performance Analyzer and Recommendation System

SPARS is an enterprise-grade academic and skilling performance platform featuring a Java 21 Spring Boot 3 REST backend, a Python FastAPI Scikit-Learn recommendation microservice, a MySQL 8 relational schema, and a modern React 19 + Vite student and administrative dashboard.

---

## 1. System Architecture

```text
React 19 + Vite Frontend (Port 5173)
         │  (REST / JWT Bearer)
         ▼
Java 21 + Spring Boot 3.5.6 API (Port 8080)
   ├── Security: BCrypt, Stateless JWT, Role-Based Access Control (RBAC)
   ├── Strict IDOR / BOLA Isolation: /api/students/me/**
   ├── Governance & Admin Operations: /api/admin/**
   ├── Persistence: Spring Data JPA + Hibernate (MySQL 8)
   └── Audit Trail: Asynchronous / REQUIRES_NEW Security Audit Logging
         │                              │
         ▼                              ▼
MySQL 8 Database          Python FastAPI ML Service (Port 8000)
(spars_db schema)         (Scikit-Learn Random Forest Pipeline)
```

---

## 2. Core Security & Architectural Principles

1. **Role-Based Access Control (RBAC):**
   - `STUDENT`: Public self-registration strictly assigns `STUDENT`. Authenticated students manage exclusively their own records via `/api/students/me/**`.
   - `ADMIN`: Dedicated management dashboard (`/api/admin/**`). Pre-provisioned on startup via secure environment-based `AdminBootstrap`. Never publicly registrable.
2. **IDOR / BOLA Prevention:**
   - Identity is derived strictly from the validated security context (`@AuthenticationPrincipal UserPrincipal principal`), never from untrusted client-supplied IDs.
   - Any access attempt by a student to another student's ID triggers an immediate `403 Forbidden`.
3. **Account Lifecycle & Suspension:**
   - Statuses: `ACTIVE`, `INACTIVE`, `SUSPENDED`.
   - Admins can transition student accounts (`PATCH /api/admin/students/{id}/status`).
   - Accounts marked `SUSPENDED` are blocked at login (HTTP 401) and rejected in JWT filter checks.
4. **Security Audit Logging (`AuditLog`):**
   - Sensitive administrative and security events (`STUDENT_REGISTERED`, `ADMIN_LOGIN`, `USER_LOGOUT`, `STUDENT_STATUS_CHANGED`) are persistently captured in the `audit_logs` table with timestamps and initiator emails.
5. **Strict Constraint Adherence:**
   - **Zero `Course` or `Branch` fields** exist on `Student` profiles, accounts, registration forms, entities, or DTOs.
   - Pre-university Polytechnic Diploma specializations are supported strictly under `AcademicRecord` for lateral entry students.

---

## 3. API Contract Reference

### Authentication Endpoints
- `POST /api/auth/register` — Public registration (validates name, email, password matching confirmPassword, BCrypt hashes, assigns `STUDENT`).
- `POST /api/auth/login` — Authenticates credentials, checks account status, returns JWT with role claims.
- `POST /api/auth/logout` — Logs out session and records audit trail.
- `GET /api/auth/me` — Returns authenticated user identity (without password hashes).

### Student Self-Service Endpoints (`/api/students/me/**`)
- `GET /api/students/me` — View current student profile.
- `PUT /api/students/me` — Update full name and contact phone.
- `GET /api/students/me/academic` — Retrieve academic performance records.
- `PUT /api/students/me/academic` — Upsert academic records (lateral track, SGPA, CGPA, attendance %, backlogs, institutional email).
- `GET /api/students/me/skills` — Retrieve technical skills and LeetCode metrics.
- `PUT /api/students/me/skills` — Upsert skill profile and proficiency tiers.
- `GET /api/students/me/projects` — List project portfolio.
- `POST /api/students/me/projects` — Create project entry.
- `PUT /api/students/me/projects/{projectId}` — Update project entry (verifying ownership).
- `DELETE /api/students/me/projects/{projectId}` — Delete project entry (verifying ownership).
- `GET /api/students/me/internships` — List internships.
- `POST /api/students/me/internships` — Create internship entry.
- `PUT /api/students/me/internships/{internshipId}` — Update internship entry.
- `DELETE /api/students/me/internships/{internshipId}` — Delete internship entry and remove certificate file.
- `POST /api/students/me/internships/{internshipId}/certificate` — Upload certificate file (PDF, PNG, JPG max 5MB outside web root).
- `GET /api/students/me/internships/{internshipId}/certificate` — Download verified certificate file.
- `GET /api/students/me/dashboard` — Aggregated student dashboard with metrics and ML analysis.
- `GET /api/students/me/recommendations` — Fetch actionable AI recommendations.

### Administrator Endpoints (`/api/admin/**`) — Requires `ROLE_ADMIN`
- `GET /api/admin/dashboard` — System KPIs (total students, active, suspended).
- `GET /api/admin/students` — Paginated student directory with search filtering (`?page=0&size=10&q=query`).
- `GET /api/admin/students/{studentId}` — Full student dossier including academic, skills, projects, internships, and ML readiness.
- `PUT /api/admin/students/{studentId}` — Update permitted student profile fields.
- `PATCH /api/admin/students/{studentId}/status` — Transition student account status (`ACTIVE`, `INACTIVE`, `SUSPENDED`).
- `GET /api/admin/audit-logs` — Paginated administrative audit logs.

### ML Risk Prediction Dashboard
- Student and administrator dashboards include a separate academic-risk prediction workspace.
- Authenticated users can check model status with `GET /api/ml/risk/status` and make a single prediction with `POST /api/ml/risk/predict`.
- Only administrators can train/retrain the demo model with `POST /api/admin/ml/risk/train-demo`.
- The demo model is a Random Forest classifier trained on generated synthetic data. Demo labels use illustrative cutoffs (SGPA below 6.0, CGPA below 6.5, attendance below 75%, or any active backlog). Its metrics and predictions are not validated against real outcomes and must not be used to make academic decisions. Training state is in memory and resets when the ML service restarts.

### ML Placement Prediction
- Students and administrators can check placement model status (`GET /api/ml/placement/status`) and submit the six non-leaky dataset features for one prediction (`POST /api/ml/placement/predict`).
- Only administrators can train the placement model (`POST /api/admin/ml/placement/train`). The ML service reads `ml-service/student_dataset_10000_rows.csv`, validates the feature and label columns, evaluates a stratified holdout split, and saves the dedicated `app/placement_model.joblib` artifact and metadata.
- `exam_score` is excluded because it perfectly separates the placement labels in the supplied dataset, which would leak the target into training. This placement model is separate from the academic-risk model and the existing `/analyze` pipeline. Its predictions and metrics reflect only the configured dataset and do not guarantee student placement outcomes.

---

## 4. Local Execution & Startup Guide

### Prerequisites
- Java 21 LTS (`java -version`)
- Maven 3.9+ (`mvn -version`)
- Node.js 20+ (`node -v`)
- Python 3.11+ (`python --version`)
- MySQL 8.x (running on port 3306)

---

### Step 1: Database Setup (MySQL 8)
1. Initialize the database and tables:
   ```bash
   mysql -u root -p < database/schema.sql
   ```

---

### Step 2: Start the Python ML Service
From the `ml-service/` folder:
```bash
cd ml-service
# Windows:
.venv\Scripts\activate
# Linux/macOS:
source .venv/bin/activate

pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```
Health check: `http://localhost:8000/health`

---

### Step 3: Start the Spring Boot Backend
From the `backend/` folder:
```bash
cd backend
mvn spring-boot:run
```
The backend initializes the database schema and automatically creates the initial administrative user:
- **Default Admin Email:** `admin@spars.edu`
- **Default Admin Password:** `Admin@Spars2026!`
(Configurable in `.env` via `SPARS_ADMIN_EMAIL` and `SPARS_ADMIN_PASSWORD`).

Health check: `http://localhost:8080/api/health`

---

### Step 4: Start the React Frontend
From the `frontend/` folder:
```bash
cd frontend
npm install
npm run dev
```
Open your browser at `http://localhost:5173`.

---

## 5. Automated Test Suite

Run the full integration test suite:
```bash
cd backend
mvn test
```

### Verified Test Cases (23 Passed, 0 Failures):
1. **`StudentApiTests` (9 tests):**
   - Valid student registration returning HTTP 201 with BCrypt hash and JWT.
   - Rejection of mismatched `password` and `confirmPassword` (HTTP 400).
   - Rejection of invalid email formats and empty names (HTTP 400).
   - Duplicate email rejection via unique constraint (HTTP 409).
   - Strict student data isolation: student accessing another student ID returns HTTP 403.
   - Admin accessing non-existent student returns HTTP 404.
   - Students blocked from `/api/admin/**` endpoints with HTTP 403 Forbidden.
   - Strict absence of `Course` and `Branch` fields verified via Java reflection.
2. **`AdminAndSelfServiceApiTests` (2 tests):**
   - Complete `/api/students/me/**` self-service workflow (profile, academic, skills, projects, logout).
   - Admin management lifecycle: KPI summary, student directory search, status suspension, suspended student login block (HTTP 401), and audit logging.
3. **`AcademicRecordApiTests` (7 tests):**
   - Numerical validations (SGPA/CGPA 0–10, attendance 0–100%, backlogs ≥ 0).
   - Admission pathway conditional logic (Regular vs. Lateral entry diploma branch selection).
4. **`ProjectAndInternshipApiTests` (2 tests):**
   - Project CRUD lifecycle with ownership verification.
   - Certificate file upload security (rejects executable files, accepts valid PDFs).
5. **`DashboardAndMlApiTests` (2 tests):**
   - Live dashboard calculation aggregating persisted database data and ML recommendations.
6. **`SparsBackendApplicationTests` (1 test):**
   - Spring application context initialization sanity check.
7. **`ProductionSecurityValidatorTests` (4 tests):**
   - Fails fast in production against default dev JWT, default admin password, and embedded H2 database.

---

## 6. Production Deployment (Docker Compose)

For complete production provisioning, Docker Compose configurations, and disaster recovery procedures, refer to [`docs/deployment.md`](docs/deployment.md).

Quick start on production host:
```bash
cp .env.example .env
chmod 600 .env
# Configure secure passwords and secrets in .env
docker compose up -d --build
```

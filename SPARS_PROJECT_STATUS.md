# SPARS — Project Status Report

**Current Local Time:** 2026-10-27T00:38:00+05:30  
**Project Workspace:** `C:\Users\hp\Desktop\SPARs\SPARS_Complete_Project`  
**Overall System State:** Production-Ready Core Stack (Backend, Frontend, MySQL, ML Service)  
**Latest WDLC Milestone:** WDLC-DEPLOY-EXEC — Server Provisioning & Deployment Preparation  
**Overall WDLC Status:** **PREPARATION COMPLETE — WAITING FOR SERVER PROVISIONING**  

---

## 1. Executive Summary

| Phase / Component | Status | Evidence / Metrics |
| :--- | :---: | :--- |
| **Server Provisioning & Deployment Preparation** | **PREPARATION COMPLETE** | `SPARS_WDLC_DEPLOY_EXEC_Preparation_Report.md`: Verified vs missing prerequisites, hardware/firewall, domain/TLS, .env checklist, rollback plan. |
| **Deployment Readiness Assessment** | **PASS WITH LIMITATIONS** | Complete hardware/OS/Docker specs, network/TLS, DR runbooks, 10 verified local items, 7 server configs, 2 external blockers documented. |
| **Release Archive Integrity & SHA-256** | **PASS** | `spars-v0.1.0-release.zip` (55.03 MB), SHA-256 `da0dc870d186870e69f9be471a9038fc1342c0d3a5e9855682202d9a31929288` matches `.sha256` and `CHECKSUMS.sha256`. |
| **Archive Manifest & Extraction Match** | **PASS** | Extracted cleanly to temporary scratch directory; 214/214 files matched byte-for-byte and hash-for-hash against `RELEASE_MANIFEST.txt`. |
| **Secret & Sensitive Data Leakage Scan** | **PASS** | 0 real `.env` files, 0 private keys, 0 JWTs, 0 live SMTP credentials, 0 DB dumps detected across all 215 files. |
| **Docker Compose Syntax & Templates** | **PASS** | Base and TLS production compose configurations validated via `docker compose config --quiet` (exit code 0). |
| **Docker Stack Health** | **PASS** | All 4 services healthy (`spars-backend`, `spars-frontend`, `spars-mysql`, `spars-ml-service`). |
| **API Health Endpoint** | **PASS** | `GET http://localhost:3000/api/health` returned HTTP 200 (`database: UP`, `mlService: UP`). |
| **Live Runtime Regression Audit** | **PASS** | 13/13 live integration checks passed against running Docker stack (`step_2_5d_regression_audit.py`). |
| **Outbound Email Pause Runtime Probe** | **PASS** | `WelcomeEmailLog` records `status: DISABLED`, `attempt_count: 0`; OTP returns `PROVIDER_NOT_CONFIGURED`. |
| **Backend Unit & Integration Tests** | **PASS** | 132/132 passed across all 16 test suites (0 failures, 0 skipped, 1m 29s). |
| **Backend Packaging (JAR)** | **PASS** | `spars-backend-0.1.0-SNAPSHOT.jar` executable packaged successfully (6.58s). |
| **Frontend Production Build** | **PASS** | Vite v6.4.4 production build succeeded in 3.07s (`dist/` generated, 0 errors, 0 warnings). |
| **Disaster Recovery Utilities** | **HARDENED** | Automated `scripts/backup.sh` and `scripts/restore.sh`, updated backup/restore and rollback runbooks. |
| **Database Persistence & Data Preservation** | **PASS** | All 15 real student records (IDs 1-15) and MySQL persistent volume `spars_mysql_data` preserved. |
| **Course / Branch Constraint** | **PASS** | Zero Course or Branch fields introduced anywhere. |

---

## 2. WDLC Step 2.5-D Detailed Audit Results Table

| Check # | Audit Item | Command / Probe | Status | Verified Result / Evidence |
| :---: | :--- | :--- | :---: | :--- |
| 1 | **Frontend Production HTML Delivery** | `GET http://localhost:3000` | **PASS** | HTTP 200 OK, root mount div `<div id="root">` delivered cleanly via Nginx proxy. |
| 2 | **System Health & ML Integration** | `GET http://localhost:3000/api/health` | **PASS** | HTTP 200 OK, status: `UP`, `components: {database: UP, mlService: UP}`. |
| 3 | **Admin Authentication & Role Enforcement** | `POST /api/auth/login` | **PASS** | HTTP 200 OK, role: `ADMIN`, zero password hash or credentials leaked in response. |
| 4 | **Admin Directory & Audit Logs Access** | `GET /api/admin/students`, `GET /api/admin/audit-logs` | **PASS** | HTTP 200 OK on both; directory and audit log records retrieved successfully. |
| 5 | **Student Registration (Decoupled)** | `POST /api/auth/register` | **PASS** | HTTP 201 Created; student record committed, JWT generated, post-commit event triggered without thread stalling. |
| 6 | **Student Profile Self-Service** | `GET /api/students/me` | **PASS** | HTTP 200 OK; authenticated student profile delivered correctly. |
| 7 | **Student Academic Record Upsert** | `PUT /api/students/me/academic` | **PASS** | HTTP 200 OK; SGPA and academic record persisted successfully. |
| 8 | **Student Projects & Internships** | `POST /api/students/me/projects`, `POST /api/students/me/internships` | **PASS** | HTTP 201 Created on both; validated DTO fields (`projectName`, `technologiesUsed`, `internshipName`, `internshipType`). |
| 9 | **Student Dashboard & ML Recommendations** | `GET /api/students/me/dashboard`, `GET /api/students/me/recommendations` | **PASS** | HTTP 200 OK on both; ML recommendation pipeline executed and returned recommendations. |
| 10 | **IDOR & Role-Based Access Control** | Student token to `/api/admin/students` & `/api/admin/audit-logs` | **PASS** | HTTP 403 Forbidden; privilege escalation strictly blocked. |
| 11 | **Admin Suspension & Reactivation Lifecycle** | `PATCH /api/admin/students/{id}/status` | **PASS** | HTTP 200 OK; status changes dynamically between `ACTIVE` and `SUSPENDED`; auth revoked during suspension. |
| 12 | **Input Validation & Error Format Sanitation** | Malformed `POST /api/auth/login` | **PASS** | HTTP 400 Bad Request; structured error payload without internal stack trace leakage. |
| 13 | **Database Persistence & Record Preservation** | SQL verification via MySQL container | **PASS** | Student count preserved at exactly 15 records after clean-up of temporary synthetic audit records. |

---

## 3. Real Email & OTP Delivery Status

| Component | Status | Technical Details |
| :--- | :---: | :--- |
| **TCP Outbound Connectivity** | **PASS** | Connected to `smtp.sendgrid.net:587` (~45ms); banner: `220 SG ESMTP service ready at geopod-ismtpd-8`. |
| **STARTTLS Negotiation** | **PASS** | TLS handshake negotiation confirmed (`220 Begin TLS negotiation now...`). |
| **Socket Timeouts** | **PASS** | Bounded 5000ms connection, read, and write timeouts enforced in `application.properties`, `application-prod.properties`, and `docker-compose.yml`. |
| **SendGrid Username Alignment** | **PASS** | Set `SPARS_MAIL_USERNAME=apikey` in `.env`, `docker-compose.yml`, and `application-prod.properties`. |
| **Post-Commit Event Lifecycle** | **PASS** | Welcome email dispatched via `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` strictly outside active DB transaction. |
| **Error Containment & Logging** | **PASS** | SMTP authentication failures captured safely (`[WELCOME-EMAIL-FAILED]` and `[OTP-EMAIL-FAILED]`) without thread hangs, crashes, or secret exposure. |
| **OTP Security Lifecycle** | **PASS** | 6-digit `SecureRandom`, BCrypt hash persistence, 5-minute expiry, 3-attempt limit, 60s cooldown rate-limiting, and zero OTP code leakage in responses. |
| **Physical Inbox Delivery** | **EXTERNAL BLOCKED** | Blocked solely by external third-party provider credentials (valid `SG.` API key) and SendGrid Single Sender Verification for `SPARS_MAIL_FROM`. |

---

## 4. Active Service Topology

```
Host (Windows) -> Port 3000 (spars-frontend / Nginx reverse proxy)
  ├── Static Assets -> Vite production build (HTML/CSS/JS)
  ├── /api/* -> spars-backend:8080 (Java 21 Spring Boot 3)
  │    ├── Database -> spars-mysql:3306 (MySQL 8, HikariCP pool)
  │    └── ML Client -> spars-ml-service:8000 (FastAPI ML Service)
```

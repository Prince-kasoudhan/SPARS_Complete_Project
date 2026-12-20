# SPARS — Task Backlog & Milestone Tracker

**Workspace:** `C:\Users\hp\Desktop\SPARs\SPARS_Complete_Project`  
**Current Date:** 2026-10-25  

---

## 1. Completed Milestones

| Task ID | Description | Status | Evidence / Verification |
| :--- | :--- | :---: | :--- |
| **WDLC-2.5-A** | Student End-to-End Workflow Verification | **DONE** | Complete student onboarding, academic profile, dashboard insights, and projects verified. |
| **WDLC-2.5-B** | Admin End-to-End Workflow Verification | **DONE** | Admin directory search, student dossier inspection, status updates, and audit logging verified. |
| **WDLC-2.5-C-FIX** | Email & OTP Delivery Remediation | **DONE** | Bounded 5000ms socket timeouts, infinite retry cap (3), OTP BCrypt hashing, and 129/129 tests passed. |
| **WDLC-2.5-C-FINAL** | Real SMTP Provider Auditing & Decoupled Delivery | **DONE** | Transport protocol verified; external credentials documented as external blocker. |
| **WDLC-2.5-D** | Final End-to-End Regression & Production Audit | **DONE** | 129/129 backend tests, frontend build, and 13/13 live stack integration checks passed. |
| **WDLC-RCA-01** | Root-Cause Investigation & Focused Remediation | **DONE** | Produced RCA report, aligned SendGrid `apikey` username in `.env` and `docker-compose.yml`, verified database preservation. |
| **WDLC-EMAIL-PAUSE** | Temporary Email Sending Pause & Safe Isolation | **DONE** | Implemented `SPARS_EMAIL_SENDING_ENABLED=false`, `DISABLED` status logging, skipped SMTP validation on pause, 132 tests & live stack verified. |
| **WDLC-2.6-AUDIT** | Pre-Release Audit, Gap Analysis & Operational Hardening | **DONE** | Verified 132/132 tests, JAR packaging, frontend build, compose config; created `backup.sh`, `restore.sh`, and rollback runbook. |
| **WDLC-2.6-RUNTIME** | Live Container Stack Runtime Verification | **DONE** | Verified 4/4 containers healthy, API/ML/DB up, paused email probe, 13/13 live regression passed, 15 records intact. |
| **WDLC-2.6-PKG** | Production Release Packaging & Distribution Archive | **DONE** | Assembled `spars-v0.1.0-release.zip` (55.03 MB, SHA-256 `da0dc87...`), 214-file manifest, extraction verified. |
| **WDLC-2.6-VERIFY** | Final Release Archive Integrity & Leakage Verification | **DONE** | Validated SHA-256 hash match, 214/214 manifest match, zero secret leakage, compose validation code 0, 15 records preserved. |
| **WDLC-DEPLOY-READINESS**| Production Deployment Readiness Assessment | **DONE** | Produced readiness report, preflight commands, 4-tier requirement breakdown, DR runbooks, verdict PASS WITH LIMITATIONS. |
| **WDLC-DEPLOY-PREP** | Server Provisioning & Deployment Preparation | **PREPARATION COMPLETE** | `SPARS_WDLC_DEPLOY_EXEC_Preparation_Report.md`: Verified vs missing prerequisites, hardware/network, domain/TLS, .env, rollback. |

---

## 2. Active Backlog & Action Items

| Task ID | Task Description | Priority | Prerequisite | Status | Target Deliverable |
| :--- | :--- | :---: | :--- | :---: | :--- |
| **WDLC-DEPLOY-LIVE** | Production Host Transfer, Setup & Stack Launch | High | User authorization & host IP/SSH | **WAITING FOR SERVER PROVISIONING** | Live deployment of verified archive to Ubuntu production server |
| **TASK-EXT-01** | Provision authentic SendGrid API key or Corporate SMTP credentials in `.env` | High | External credential issuance | **WAITING_EXTERNAL** | Real mailbox inbox delivery verification |
| **TASK-EXT-02** | Complete SendGrid Single Sender Verification or Domain DNS Authentication (SPF/DKIM) | High | External mailbox access | **WAITING_EXTERNAL** | Authorize sender address (`SPARS_MAIL_FROM`) |
| **TASK-EXT-03** | (Optional) Configure Twilio SMS provider credentials in `.env` | Low | Twilio account creation | **OPTIONAL** | Live SMS OTP delivery verification |

---

## 3. Strict Development Invariants

1. **Zero Course/Branch Fields:** Do not introduce generic Course or Branch fields anywhere in the application.
2. **Zero Secret Exposure:** Never log, print, or commit passwords, JWTs, API keys, or OTPs.
3. **Database & Volume Preservation:** Never reset MySQL database or delete persistent Docker volumes.
4. **Idempotency & Rate Limiting:** All critical workflows (registration, OTPs, password resets) must remain bounded and rate-limited.

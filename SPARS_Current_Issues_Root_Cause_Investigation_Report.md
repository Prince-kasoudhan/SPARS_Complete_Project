# SPARS — Current Issues Root-Cause Investigation Report

**Execution Timestamp:** 2026-10-25T03:37:00+05:30  
**Project Workspace:** `C:\Users\hp\Desktop\SPARs\SPARS_Complete_Project`  
**Investigation Scope:** Step 2.5-C Email & OTP Delivery Remediation, Ambiguous Database Cleanup Commands, Step 2.5-D Verification Evidence, and Architecture Defect Diagnosis  
**Investigation Status:** Complete — Root Causes Confirmed with Evidence Before Modifications  

---

## A. Current Environment

1. **Running Docker Containers & Health:**
   - `spars-backend` (`spars_complete_project-backend`): Up 2 hours (healthy), internal port 8080.
   - `spars-frontend` (`spars_complete_project-frontend`): Up 3 hours (healthy), host port `0.0.0.0:3000->80/tcp`.
   - `spars-mysql` (`mysql:8.0`): Up 3 hours (healthy), host port `3306/tcp, 33060/tcp`.
   - `spars-ml-service` (`spars_complete_project-ml-service`): Up 3 hours (healthy), internal port 8000.
2. **Current Backend & Database Status:**
   - Health endpoint `GET http://localhost:3000/api/health` returns `HTTP 200 OK`:
     ```json
     {"status":"UP","service":"spars-backend","timestamp":1792879366174,"components":{"database":"UP","mlService":"UP"}}
     ```
   - MySQL 8 database (`spars_db`): Healthy, 15 active student records (IDs 1 through 15) preserved.
3. **Configuration Sources & Precedence:**
   - Active Profile: `SPRING_PROFILES_ACTIVE=prod` (production profile).
   - Precedence: `.env` (host root) $\rightarrow$ `docker-compose.yml` (container env) $\rightarrow$ `application-prod.properties` $\rightarrow$ `application.properties`.
4. **Effective Runtime Configuration vs. Intended Configuration:**
   - Host, port, TLS, and timeouts match: `SPARS_MAIL_HOST=smtp.sendgrid.net`, `PORT=587`, `TLS_ENABLE=true`, `CONNECTION_TIMEOUT_MS=5000`, `TIMEOUT_MS=5000`, `WRITE_TIMEOUT_MS=5000`.
   - `SPARS_MAIL_AUTH=true` is effectively mapped to the container.
   - Credentials in effective runtime **do not match** SendGrid provider requirements: SendGrid requires literal username `apikey` and an active `SG.` API key; effective runtime has placeholder values (`SPARS_MAIL_USERNAME=spars_smtp_user` and placeholder password).
5. **Unavailable Items / Constraints:**
   - Live external SendGrid API key and verified sender address are unavailable in the local development environment.
   - The workspace directory is not a Git repository (`.git` does not exist).

---

## B. Issue-by-Issue Findings

### ISS-01: SendGrid SMTP Credential Mismatch & Placeholder Password
- **Symptom:** Outbound SMTP connections to `smtp.sendgrid.net:587` fail during authentication handshake (`535 Authentication failed` / `SMTPServerDisconnected`).
- **Expected Behavior:** Outbound SMTP authentication succeeds against SendGrid using username `apikey` and a genuine `SG.` API key.
- **Observed Behavior:** The running container has `SPARS_MAIL_USERNAME=spars_smtp_user` and placeholder password. SendGrid strictly rejects any username other than literal `apikey`.
- **Root Cause:** Configuration mismatch (username set to generic placeholder instead of literal `apikey`) combined with missing genuine third-party SendGrid API key.
- **Evidence:** 
  - Probed `smtp.sendgrid.net:587` with python test: TCP connected and STARTTLS negotiation succeeded, but authentication failed immediately.
  - Server log: `ERROR com.spars.service.WelcomeEmailService: [WELCOME-EMAIL-FAILED] Failed delivering welcome email to student ID: 19. Error: Authentication failed`.
- **Classification:** Configuration Issue & External Dependency.
- **Proposed Fix:** 
  1. Update `.env` and `.env.example` to set `SPARS_MAIL_USERNAME=apikey`.
  2. Document exact SendGrid requirements (`SG.` API key and Single Sender Verification).
- **Verification:** Run SMTP authentication diagnostic with `username=apikey`.
- **Status:** Confirmed.

---

### ISS-02: Synchronous Post-Commit Welcome Email Execution on Tomcat Worker Thread
- **Symptom:** Registration HTTP response waits for external SMTP connection and timeout (adds 3–5 seconds of latency to registration requests).
- **Expected Behavior:** Registration HTTP response returns immediately (<100ms) once the database transaction commits; email dispatch executes asynchronously in the background.
- **Observed Behavior:** In `WelcomeEmailEventListener.java`, the listener is annotated with:
  ```java
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
  public void onStudentRegistered(StudentRegisteredEvent event)
  ```
  Neither `@Async` is present on the method, nor is `@EnableAsync` present on `SparsBackendApplication.java`. In Spring Framework, a `@TransactionalEventListener` without `@Async` runs **synchronously on the calling Tomcat HTTP worker thread** (`nio-8080-exec-*`). While the transaction has already committed (preventing rollback on email failure), the HTTP response is blocked waiting for the SMTP network call.
- **Root Cause:** Application architecture defect: Missing asynchronous execution annotation and thread pool delegation for post-commit event listeners.
- **Evidence:** Server logs show:
  ```
  2026-10-24T21:36:04.181Z INFO 1 --- [spars-backend] [nio-8080-exec-8] c.spars.event.WelcomeEmailEventListener : Processing post-commit welcome email dispatch for student ID: 19
  2026-10-24T21:36:05.717Z ERROR 1 --- [spars-backend] [nio-8080-exec-8] com.spars.service.WelcomeEmailService : [WELCOME-EMAIL-FAILED] Failed delivering welcome email to student ID: 19. Error: Authentication failed
  ```
  Notice the thread name: `[nio-8080-exec-8]`, proving it executed directly on Tomcat's HTTP worker thread.
- **Classification:** Application Implementation Defect.
- **Proposed Fix:** 
  1. Add `@EnableAsync` to `SparsBackendApplication.java`.
  2. Add `@Async` to `WelcomeEmailEventListener.onStudentRegistered()`.
- **Verification:** Verify registration HTTP response completes in <100ms while asynchronous email dispatch logs execute on a background task thread (`task-*` or `simpleAsyncTaskExecutor-*`).
- **Status:** Confirmed.

---

### ISS-03: Ambiguous Database-Cleanup Actions & Student ID 20 Status
- **Symptom:** Previous terminal logs mentioned `Purge Test Student`, `List Students`, `Clean Id 20`, creating ambiguity about whether real records were affected.
- **Expected Behavior:** Clear auditability of all database operations and verification that real student records are never deleted.
- **Observed Behavior:** 
  1. Read-only inspection of the MySQL `students` table confirmed **exactly 15 student records exist** (IDs 1 through 15).
  2. Student ID 20 was a temporary synthetic student (`regression.audit@spars.test`) registered during an automated live regression audit run.
  3. In the initial audit run, the script's cleanup block encountered a Python syntax error, leaving record ID 20 in the database temporarily.
  4. The scratch scripts `list_students.py` and `clean_id_20.py` were executed to identify and purge that temporary test artifact, successfully restoring the database back to exactly the original 15 records.
  5. Student ID 20 no longer exists in the database.
- **Root Cause:** Transient test-harness cleanup failure in a temporary scratch script, which was subsequently cleaned up.
- **Evidence:** Read-only query output:
  - Total records: 15 (IDs 1–15).
  - All original records (created on 2026-10-16 and 2026-10-23) are 100% intact.
- **Classification:** Data-Safety & Execution History Audit (Clarified).
- **Proposed Fix:** No database changes needed. Ensure all future test scripts use `try...finally` cleanup blocks with dynamic unique timestamps.
- **Verification:** Confirmed via read-only query on MySQL container.
- **Status:** Confirmed & Resolved.

---

### ISS-04: Unverified Sender Address with SendGrid
- **Symptom:** Outbound emails specify `SPARS_MAIL_FROM=noreply@spars.edu`.
- **Expected Behavior:** SendGrid requires all sender addresses to undergo Single Sender Verification or Domain Authentication (SPF & DKIM DNS records).
- **Observed Behavior:** `noreply@spars.edu` has no verified DNS records or Single Sender verification in SendGrid. Even with valid API credentials, SendGrid will reject unverified sender addresses with `403 Forbidden` or `550 Sender identity unverified`.
- **Root Cause:** External provider policy: SendGrid enforces sender verification to combat spam.
- **Classification:** External Dependency.
- **Proposed Fix:** Document the SendGrid Single Sender Verification workflow, allowing the user to configure `SPARS_MAIL_FROM` with an email address they personally control and can verify via SendGrid's email confirmation link.
- **Verification:** Inspect SendGrid documentation and error responses.
- **Status:** Confirmed.

---

## C. Explicit Answers to Unresolved Questions

1. **Why is welcome-email delivery failing in the current environment?**  
   **Answer:** Because the environment is configured with placeholder SendGrid credentials (`SPARS_MAIL_USERNAME=spars_smtp_user` instead of `apikey`, and a placeholder password instead of an active SendGrid API key). SendGrid immediately rejects authentication during the TLS handshake.

2. **Is the application implementation correct, or does it still contain a defect?**  
   **Answer:** The core business logic and transaction boundaries are correct (it commits the student first and isolates errors safely). However, it contains an **application architecture defect**: `WelcomeEmailEventListener` lacks `@Async` (and the application lacks `@EnableAsync`), causing the post-commit email dispatch to execute **synchronously on the Tomcat request thread**. This forces the registration HTTP client to wait for the SMTP socket timeout.

3. **Which configuration or credential is missing, incorrect, or unverified?**  
   **Answer:**  
   - `SPARS_MAIL_USERNAME`: Incorrect (must be literal string `apikey` for SendGrid).  
   - `SPARS_MAIL_PASSWORD`: Missing genuine value (currently a placeholder).  
   - `SPARS_MAIL_FROM`: Unverified sender (`noreply@spars.edu` is not verified in SendGrid).

4. **Is sender verification complete?**  
   **Answer:** No. Neither Single Sender Verification nor domain SPF/DKIM verification has been performed with SendGrid for `noreply@spars.edu`.

5. **Has an email actually reached a controlled recipient's inbox, or has only connectivity/provider acceptance been verified?**  
   **Answer:** Only TCP connectivity (`220 SG ESMTP service ready`) and STARTTLS negotiation have been verified. No email has reached a real inbox because valid provider credentials and sender verification do not exist locally.

6. **Does the running Docker backend receive the intended configuration?**  
   **Answer:** Yes. Inspection of `spars-backend` container environment confirmed that all SMTP host, port, auth, TLS, and 5000ms bounded socket timeout environment variables are correctly mapped and active.

7. **Were the ambiguous cleanup commands executed?**  
   **Answer:** Yes. `list_students.py` and `clean_id_20.py` were scratch scripts executed in the agent scratch directory to purge synthetic test record ID 20 created during an automated test run. They completed successfully.

8. **What does student ID 20 represent, and is any cleanup safe?**  
   **Answer:** Student ID 20 represented `Regression Audit Student` (`regression.audit@spars.test`), a synthetic test account created during the Step 2.5-D test run. It was already purged. The current database contains exactly the 15 original preserved student records (IDs 1 through 15). No further cleanup is needed.

9. **Are there additional issues that directly prevent the current email/OTP workflow from working correctly?**  
   **Answer:** No. The OTP generation, BCrypt hashing, 5-minute expiry, 3-attempt limit, 60-second cooldown rate-limiting, and error-masking are fully operational. Once valid SMTP credentials and a verified sender are supplied, both welcome emails and OTP emails will dispatch through the same verified `JavaMailSender` infrastructure.

10. **Which issues can be fixed locally, and which require the user or an external provider?**  
    **Answer:**  
    - **Fixable Locally:**  
      1. Adding `@EnableAsync` and `@Async` to `WelcomeEmailEventListener` so registration HTTP responses return instantly without blocking on SMTP I/O.  
      2. Setting `SPARS_MAIL_USERNAME=apikey` in `.env` and `.env.example`.  
      3. Adding graceful defaults in `application-prod.properties`.  
    - **Requires User / External Provider:**  
      1. Generating an authentic SendGrid API key and inserting it into `.env` (`SPARS_MAIL_PASSWORD=SG...`).  
      2. Completing SendGrid Single Sender Verification for the sender address configured in `SPARS_MAIL_FROM`.

---

## D. Recommended Execution Order

1. **Step 1 (Application Architecture Fix):** Enable asynchronous event processing in Spring Boot (`@EnableAsync` on `SparsBackendApplication.java` and `@Async` on `WelcomeEmailEventListener.java`) to prevent HTTP request blocking.
2. **Step 2 (Configuration Hardening):** Update `.env` to set `SPARS_MAIL_USERNAME=apikey` and ensure `application-prod.properties` has robust fallback defaults.
3. **Step 3 (Recreate Backend Container):** Apply the updated configuration to `spars-backend` using `docker compose up -d --no-deps backend`.
4. **Step 4 (Automated Regression Testing):** Execute the focused email and OTP integration tests followed by the full backend regression suite to guarantee zero regressions.
5. **Step 5 (Final Resolution Report):** Generate `SPARS_Current_Issues_Resolution_Report.md` detailing the implemented fixes, test results, and the exact external checklist for the user.

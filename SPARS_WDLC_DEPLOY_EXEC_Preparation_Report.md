# SPARS WDLC-DEPLOY-EXEC — Server Provisioning & Deployment Preparation Report

**Execution Timestamp:** 2026-10-27T00:38:00+05:30  
**Project Workspace:** `C:\Users\hp\Desktop\SPARs\SPARS_Complete_Project`  
**Verified Release Archive:** [`release/spars-v0.1.0-release.zip`](file:///C:/Users/hp/Desktop/SPARs/SPARS_Complete_Project/release/spars-v0.1.0-release.zip) (SHA-256: `da0dc870d186870e69f9be471a9038fc1342c0d3a5e9855682202d9a31929288`)  
**Milestone:** WDLC-DEPLOY-EXEC — Server Provisioning & Deployment Preparation  
**Status:** **`PREPARATION COMPLETE — WAITING FOR SERVER PROVISIONING`**  

---

## 1. Current Readiness Summary

This preparation phase establishes the complete operational blueprint for deploying the verified **SPARS v0.1.0** production release to an Ubuntu 22.04 LTS server. 

### Key Readiness Highlights:
- **Verified Distribution Archive:** The release archive [`release/spars-v0.1.0-release.zip`](file:///C:/Users/hp/Desktop/SPARs/SPARS_Complete_Project/release/spars-v0.1.0-release.zip) (55.03 MB / 57,701,295 bytes) is cryptographically locked with SHA-256 `da0dc870d186870e69f9be471a9038fc1342c0d3a5e9855682202d9a31929288`, matching its manifest bit-for-bit with zero secret leakage.
- **Local Runtime Safety & Invariants:** All 4 existing Docker containers (`spars-backend`, `spars-frontend`, `spars-mysql`, `spars-ml-service`) remain healthy on the local development machine. All 15 original student records in `spars_db` remain preserved. Outbound email sending remains safely paused (`SPARS_EMAIL_SENDING_ENABLED=false`). Zero Course or Branch fields exist anywhere in the application.
- **Execution Boundary:** No deployment has been executed, no remote connections have been opened, and no infrastructure modifications have been made.

---

## 2. Verified Prerequisites vs. Missing Prerequisites

The readiness requirements are explicitly partitioned between confirmed project capabilities and missing target infrastructure:

### Verified Prerequisites (Confirmed Locally):
| Component / Prerequisite | Evidence / Verification Method | Status |
| :--- | :--- | :---: |
| **Executable Backend JAR** | `backend/target/spars-backend-0.1.0-SNAPSHOT.jar` (63.75 MB, Java 21 LTS) | **VERIFIED** |
| **Frontend Production Assets** | React 19 static build in `frontend/dist/` (Vite 6.4.4, 0 errors, 0 warnings) | **VERIFIED** |
| **Full Regression Suite** | 132/132 unit & integration tests passing across all 16 test suites | **VERIFIED** |
| **Container Images & Dockerfiles** | Multi-stage Dockerfiles for backend (JRE 21), frontend (Nginx 1.27), and ML service (Python 3.11) | **VERIFIED** |
| **Compose Orchestration** | Standard (`docker-compose.yml`) & TLS override (`docker-compose.prod.ssl.yml`) syntax valid (exit code 0) | **VERIFIED** |
| **Runtime Service Health** | 4/4 containers healthy on host; `/api/health` returns `database: UP`, `mlService: UP` | **VERIFIED** |
| **Database Schema & Migrations** | Hibernate-aligned schema (`database/schema.sql`) and Flyway migrations `V1.1`, `V1.2`, `V1.3` | **VERIFIED** |
| **Disaster Recovery Utilities** | `scripts/backup.sh` (atomic mysqldump + uploads) and `scripts/restore.sh` (recovery drill) | **VERIFIED** |
| **Release Archive Cryptographic Seal** | SHA-256 matched against `.sha256` and `CHECKSUMS.sha256`; 214/214 files verified | **VERIFIED** |
| **Email Safe Isolation Mode** | `SPARS_EMAIL_SENDING_ENABLED=false` logs `DISABLED` status, returns `PROVIDER_NOT_CONFIGURED` safely | **VERIFIED** |
| **Course / Branch Invariant** | 0 Course/Branch columns across entities, DTOs, database tables, and UI | **VERIFIED** |

### Missing Prerequisites (Pending User / Target Server Provisioning):
| Missing Prerequisite | Description & Impact | Responsibility |
| :--- | :--- | :---: |
| **Target Ubuntu 22.04 LTS VPS** | Cloud VPS / dedicated host with public IPv4 address not yet provisioned | User / Hosting Provider |
| **SSH Key Authentication** | Secure SSH access credentials (non-root sudoer with Ed25519 or RSA-4096 key) | User / Infrastructure |
| **Domain Registration & DNS A Record** | FQDN (e.g. `spars.yourdomain.com`) pointing to target public IP address | User / DNS Registrar |
| **Target Docker & Compose Engine** | Docker Engine $\ge 24.0.0$ and Compose plugin $\ge 2.20.0$ on target host | Provisioning Script / Operator |
| **Target Firewall Configuration** | Inbound 80, 443, 22 allowed; 3306, 8080, 8000 blocked via UFW | Target Server Setup |
| **Target Production `.env`** | Generation of random, high-entropy secrets on target host with `chmod 600` | Target Server Setup |
| **Live TLS / SSL Certificates** | Let's Encrypt / Certbot issuance on target host (or cloud load balancer cert) | Target Server Setup |
| **External Email Credentials** | SendGrid API key (`TASK-EXT-01`) and sender domain DNS (`TASK-EXT-02`) | External Provider (Deferred) |

---

## 3. Server Requirements Checklist

### 3.1 Hardware & Compute Capacity
| Resource | Minimum Documented | Recommended Specification | Project Justification |
| :--- | :--- | :--- | :--- |
| **CPU Architecture** | 2 vCPUs (64-bit x86_64) | 4 vCPUs (64-bit x86_64) | Java 21 C2 JIT compiler, ML inference pipeline, Nginx SSL cryptography |
| **System Memory (RAM)** | 4 GB RAM | 8 GB RAM + 4 GB Swap | Spring Boot JVM (512MB–1GB heap), MySQL 8 InnoDB buffer pool (512MB), Python FastAPI (256MB), OS buffer cache |
| **Storage (Disk)** | 20 GB SSD | 50 GB NVMe SSD | OS root, Docker image layers (~4GB), database persistence, uploads, and 7-day backup snapshots |
| **Swap Space** | 2 GB Swap file | 4 GB Swap file | Prevents kernel OOM-killer from terminating MySQL during transient memory spikes |

### 3.2 Operating System & Software Prerequisites
- [ ] **Operating System:** Ubuntu Server 22.04 LTS (`jammy`) or Ubuntu Server 24.04 LTS (`noble`) with kernel $\ge 5.15$ and cgroup v2 support.
- [ ] **Docker Engine:** Version $\ge 24.0.0$ installed from the official Docker APT repository (`https://download.docker.com/linux/ubuntu`).
- [ ] **Docker Compose:** Docker Compose V2 plugin `docker-compose-plugin` $\ge 2.20.0$.
- [ ] **System Utilities:** `ca-certificates`, `curl`, `gnupg`, `lsb-release`, `ufw`, `jq`, `unzip`, `openssl`.

### 3.3 Network Ingress & Firewall Policy (UFW)
- [ ] **Port 22/TCP (SSH):** Open inbound; key-only authentication; root login disabled (`PermitRootLogin no`).
- [ ] **Port 80/TCP (HTTP):** Open inbound to public; handles ACME Let's Encrypt challenges and redirects to HTTPS.
- [ ] **Port 443/TCP (HTTPS):** Open inbound to public; handles all production web and REST API traffic.
- [ ] **Port 3306/TCP (MySQL):** **STRICTLY BLOCKED FROM PUBLIC INTERNET**; accessible only via `spars_internal` Docker bridge network.
- [ ] **Port 8080/TCP (Backend):** **STRICTLY BLOCKED FROM PUBLIC INTERNET**; accessible only via Nginx reverse proxy.
- [ ] **Port 8000/TCP (ML Service):** **STRICTLY BLOCKED FROM PUBLIC INTERNET**; accessible only via Spring Boot ML client.

---

## 4. Domain, DNS & HTTPS Setup Checklist

SPARS provides two validated architectures for TLS termination:

### Architecture Selection:
- **Option A (Recommended for Cloud):** Deploying behind an upstream cloud load balancer (AWS ALB, Cloudflare, GCP Cloud Load Balancing) that terminates TLS and forwards cleartext HTTP to Nginx port 80 with `X-Forwarded-Proto: https`.
- **Option B (Direct Nginx TLS Termination):** Running Certbot directly on the Ubuntu host, obtaining certificates via standalone or webroot mode, and mounting them read-only into Nginx using `docker-compose.prod.ssl.yml`.

### Domain & TLS Checklist (Option B Direct Host):
- [ ] **Domain Name:** Fully qualified domain name registered (e.g. `spars.yourdomain.com`).
- [ ] **DNS A Record:** Public IPv4 address assigned to the VPS mapped to `spars.yourdomain.com` with TTL $\le 300$s during setup.
- [ ] **DNS Propagation Verification:** Confirmed that `dig +short spars.yourdomain.com` or `nslookup spars.yourdomain.com` resolves to the target server IP.
- [ ] **Certbot Installation:** `sudo apt-get install -y certbot`.
- [ ] **Certificate Issuance:** `sudo certbot certonly --standalone -d spars.yourdomain.com` (run prior to starting Docker on port 80).
- [ ] **Certificate Path Verification:**
  - Fullchain: `/etc/letsencrypt/live/spars.yourdomain.com/fullchain.pem`
  - Private Key: `/etc/letsencrypt/live/spars.yourdomain.com/privkey.pem`
- [ ] **Automated Certificate Renewal:** Systemd timer `certbot.timer` active; renewal hook configured to reload Nginx container (`docker compose exec frontend nginx -s reload`).

---

## 5. Secure Environment Configuration Checklist (`.env`)

A dedicated production `.env` file must be generated directly on the target host from `.env.example`. Secrets must never be transmitted over plaintext channels or committed to source control.

### Required Production Environment Variables:
| Variable Name | Constraint / Security Requirement | Generation Method |
| :--- | :--- | :--- |
| `DB_ROOT_PASSWORD` | $\ge 24$ characters; high entropy | `openssl rand -base64 24` |
| `DB_PASSWORD` | $\ge 24$ characters; used by `spars_app` user | `openssl rand -base64 24` |
| `JWT_SECRET` | $\ge 64$ random hexadecimal characters; enforced $\ge 32$ chars by `ProductionSecurityValidator` | `openssl rand -hex 32` |
| `SPARS_ADMIN_PASSWORD` | $\ge 16$ characters; mixed case, numbers, special; cannot equal default `Admin@Spars2026!` | `openssl rand -base64 16` |
| `SPARS_ADMIN_EMAIL` | Valid institutional administrator email (e.g. `admin@spars.edu`) | Configured by Operator |
| `SPARS_WEBSITE_URL` | Canonical public HTTPS URL (e.g. `https://spars.yourdomain.com`) | Target FQDN |
| `SPARS_CORS_ALLOWED_ORIGINS` | Permitted browser origins (e.g. `https://spars.yourdomain.com`) | Target FQDN |
| `SPARS_EMAIL_SENDING_ENABLED` | **MUST REMAIN `false`** until `TASK-EXT-01`/`02` are completed | Static default |
| `SSL_CERT_PATH` | Host path to fullchain certificate (Option B only) | Certbot live path |
| `SSL_KEY_PATH` | Host path to private key (Option B only) | Certbot live path |
| `FRONTEND_PORT` | `80` | Production standard |
| `FRONTEND_SSL_PORT` | `443` (Option B only) | Production standard |

### Security Checklist:
- [ ] Copied `.env.example` to `.env` in `/opt/spars/`.
- [ ] Executed `chmod 600 /opt/spars/.env` immediately to prevent read access by other system accounts.
- [ ] Generated random passwords directly into `.env` using non-printing shell utilities (e.g., `sed`).
- [ ] Verified that `SPARS_EMAIL_SENDING_ENABLED=false` is preserved.

---

## 6. Deployment & Rollback Plan

### 6.1 Deployment Sequence (Step-by-Step)

```
┌────────────────────────────────────────────────────────────────────────┐
│                        DEPLOYMENT PIPELINE                             │
│                                                                        │
│  [ Step 1: Preflight ] ──► [ Step 2: Transfer Archive ]                │
│                                      │                                 │
│                                      ▼                                 │
│  [ Step 4: Launch Stack ] ◄── [ Step 3: Configure Target .env & TLS ]  │
│          │                                                             │
│          ▼                                                             │
│  [ Step 5: Post-Deployment Smoke Test & Health Audit ]                 │
│                                                                        │
└────────────────────────────────────────────────────────────────────────┘
```

1. **Local Preflight Verification:**
   - Operator runs local Windows PowerShell preflight commands to confirm archive checksum `da0dc870d186870e...` and verify local stack health.
2. **Transfer Release Package:**
   - Transfer `release/spars-v0.1.0-release.zip` to target server `/opt/spars/` via secure SCP/SFTP.
   - Verify archive checksum on target server using `sha256sum`.
3. **Target Environment Provisioning:**
   - Unpack archive to `/opt/spars/`.
   - Set execution permissions: `chmod +x scripts/*.sh`.
   - Configure `/opt/spars/.env` with random secrets and `chmod 600`.
   - Issue TLS certificate via Certbot (Option B) or configure cloud load balancer (Option A).
4. **Launch the Container Stack:**
   - Execute Compose configuration validation: `docker compose config --quiet`.
   - Start containers: `docker compose -f docker-compose.yml -f docker-compose.prod.ssl.yml up -d`.
5. **Database Initialization Safeguard:**
   - On first startup, `spars-mysql` initializes `/var/lib/mysql` using `database/schema.sql`.
   - Schema defines 21 Hibernate-compliant tables with zero Course/Branch columns.
   - Spring Boot production profile (`SPRING_PROFILES_ACTIVE=prod`) boots with `ddl-auto=validate`, ensuring zero unapproved schema modifications can occur.
6. **Automated Backup Scheduling:**
   - Configure daily crontab on target host to execute `scripts/backup.sh /var/backups/spars` at 02:00 AM UTC.

---

### 6.2 Emergency Rollback Plan

If unexpected regressions, container startup failures, or health probe timeouts occur post-deployment:

#### Scenario 1: Application Container Rollback (Fast Image Reversion)
*Use case: Frontend or Backend container failure without database corruption.*
```bash
cd /opt/spars
# Stop failed containers without disrupting database
docker compose stop backend frontend
# Relaunch from previous known-good image or backup archive
docker compose -f docker-compose.yml -f docker-compose.prod.ssl.yml up -d --no-deps backend frontend
```

#### Scenario 2: Full Database State Rollback (Data Recovery Drill)
*Use case: Unintended data corruption or schema incompatibility.*
```bash
cd /opt/spars
# 1. Stop backend container to halt incoming database transactions
docker compose stop backend

# 2. Ingest pre-deployment database backup snapshot using restore utility
./scripts/restore.sh /var/backups/spars/spars_db_PRE_DEPLOYMENT_TIMESTAMP.sql.gz

# 3. Restart backend and verify health
docker compose restart backend
curl -fsS https://spars.yourdomain.com/api/health | jq .
```

---

## 7. Post-Deployment Verification Checklist (Smoke Tests)

Execute these checks immediately after launching the production stack:

- [ ] **Container Status Check:** `docker compose ps` reports all 4 services `Up (healthy)`.
- [ ] **API Health Endpoint:** `curl -fsS https://spars.yourdomain.com/api/health` returns HTTP 200 with `status: UP`, `database: UP`, `mlService: UP`.
- [ ] **Security Validator Log:** `docker compose logs backend | grep "Production Security Validator"` confirms no unauthorized default secrets.
- [ ] **Outbound Email Pause Log:** `docker compose logs backend | grep "email sending is explicitly PAUSED"` confirms email delivery is safely dormant.
- [ ] **HTTP Redirection:** `curl -I http://spars.yourdomain.com/` returns `HTTP/1.1 301 Moved Permanently` to `https://`.
- [ ] **Security Headers:** Response headers include:
  - `strict-transport-security: max-age=31536000`
  - `content-security-policy` (with verified directive set)
  - `x-frame-options: SAMEORIGIN`
  - `x-content-type-options: nosniff`
- [ ] **Administrator Authentication Smoke Test:** `POST /api/auth/login` with bootstrap admin credentials returns HTTP 200 and signed JWT.
- [ ] **Student Registration Smoke Test:** `POST /api/auth/register` creates a test student (HTTP 201); `WelcomeEmailLog` records `status: DISABLED` with 0 failed attempts.
- [ ] **ML Recommendation Smoke Test:** `GET /api/students/me/recommendations` returns career match scores without errors.
- [ ] **Disaster Recovery Backup Drill:** Run `./scripts/backup.sh /var/backups/spars` and confirm `.sql.gz` and `.tar.gz` are generated with `chmod 600`.

---

## 8. Validation of Deployment Documentation & Recommendations

A critical audit of the existing documentation identified operational improvements:

| Document Audited | Finding / Ambiguity | Risk Identified | Recommended Improvement |
| :--- | :--- | :--- | :--- |
| [`docs/deployment.md`](file:///C:/Users/hp/Desktop/SPARs/SPARS_Complete_Project/docs/deployment.md) §3.2 | Recommends `git clone` on target host | Clones git history, dev files, and tests to production | Use `unzip spars-v0.1.0-release.zip -d /opt/spars` directly |
| [`docs/deployment.md`](file:///C:/Users/hp/Desktop/SPARs/SPARS_Complete_Project/docs/deployment.md) §7.1 | Backup snippet used `cut -d '=' -f2` | Truncates passwords containing `=` signs | Recommend strictly executing `scripts/backup.sh` |
| [`docs/deployment.md`](file:///C:/Users/hp/Desktop/SPARs/SPARS_Complete_Project/docs/deployment.md) §9.1 | Rollback referenced `git checkout` | Assumes git repository exists on server | Document archive-based image rollback and `scripts/restore.sh` |
| `docker-compose.yml` | `./database/schema.sql` init volume | Only runs on brand-new volumes | Highlight that Flyway migrations in `scripts/` apply to existing DBs |

> *Note: These improvements are fully documented in the deployment checklists above and do not require changing the sealed release archive.*

---

## 9. Risks, Unresolved Questions & Mitigations

| Risk / Unresolved Question | Potential Severity | Proposed Mitigation |
| :--- | :---: | :--- |
| **Accidental Database Volume Deletion** | **CRITICAL** | Operators must NEVER run `docker compose down -v`. Automated daily cron backups ensure recovery if volume is lost. |
| **Port 3306 Exposure** | **HIGH** | `docker-compose.yml` defines MySQL without published host ports. UFW firewall denies all inbound ports except 22, 80, and 443. |
| **Weak or Default Secrets** | **HIGH** | `ProductionSecurityValidator` aborts backend startup if `JWT_SECRET` is $< 32$ chars or passwords equal defaults. |
| **Third-Party Email Delivery** | **MEDIUM** | Kept `SPARS_EMAIL_SENDING_ENABLED=false`. All user workflows operate cleanly in email-paused mode. |
| **Target Server Host Selection** | **OPEN QUESTION** | Awaiting user input: Cloud provider (e.g. AWS EC2, Hetzner, DigitalOcean) and IP assignment. |

---

## 10. Exact Next Action Required from User

To proceed with live deployment (`WDLC-DEPLOY-EXEC`), please provide:

1. **Target Server Confirmation:** Confirm an Ubuntu 22.04 LTS server is provisioned with public IP address.
2. **Domain & DNS Confirmation:** Confirm target domain (e.g. `spars.yourdomain.com`) has a DNS A record pointing to the public IP.
3. **Explicit Authorization:** Provide explicit authorization to initiate remote connection, transfer the verified release archive, and launch the production stack.

**Autonomous execution is now stopped. No remote connection or deployment has been initiated.**

# SPARS — Production Release Package (Version 0.1.0)

**Release Archive:** `spars-v0.1.0-release.zip`  
**Package Version:** `0.1.0`  
**Distribution Date:** 2026-10-26  
**Target Environment:** Linux Ubuntu 22.04/24.04 LTS (Docker Engine & Docker Compose Plugin) or Windows/macOS with Docker Desktop  

---

## 1. Release Manifest & Component Versions

| Component | Container Name | Version | Runtime Technology | Port Mappings |
| :--- | :--- | :---: | :--- | :--- |
| **Backend REST API** | `spars-backend` | `0.1.0-SNAPSHOT` | Java 21 LTS (Eclipse Temurin JRE), Spring Boot 3.5.6, Spring Security, JWT (0.12.6), Hibernate 6 | `8080` (Internal bridge network only) |
| **Frontend Web App & Reverse Proxy** | `spars-frontend` | `0.1.0` | React 19, Vite 6.4.4, Nginx 1.27 Alpine | `80` (or `443` via direct TLS termination) |
| **ML Microservice** | `spars-ml-service` | `1.0.0` | Python 3.11 Slim, FastAPI, Scikit-Learn, Joblib, Uvicorn | `8000` (Internal bridge network only) |
| **Relational Database** | `spars-mysql` | `8.0` | MySQL Community Server 8.0, `utf8mb4_unicode_ci` | `3306` (Internal bridge network only) |
| **Recommendation Engine** | — | `v2.0-evidence-based` | Multi-factor evidence-based scoring pipeline | Internal algorithm |

---

## 2. Directory Structure of the Release Package

```text
spars-v0.1.0-release/
├── backend/
│   ├── Dockerfile                  # Multi-stage production container build (Java 21 JRE)
│   ├── pom.xml                     # Maven project descriptor (Spring Boot 3.5.6)
│   ├── src/                        # Complete backend source tree (controllers, entities, services, security)
│   └── target/
│       └── spars-backend-0.1.0-SNAPSHOT.jar  # Pre-compiled executable production JAR
├── frontend/
│   ├── Dockerfile                  # Multi-stage production container build (Node 20 -> Nginx 1.27)
│   ├── package.json                # React 19 dependencies manifest
│   ├── vite.config.js              # Vite build configuration
│   ├── nginx.conf                  # Production reverse-proxy & security headers config (Option A)
│   ├── nginx-ssl.conf              # Direct TLS termination & HSTS configuration (Option B)
│   ├── src/                        # React 19 component source tree
│   └── dist/                       # Pre-compiled static production distribution
├── ml-service/
│   ├── Dockerfile                  # Python 3.11 production container build
│   ├── requirements.txt            # Python dependencies (FastAPI, scikit-learn, joblib)
│   └── app/
│       ├── main.py                 # FastAPI service and recommendation endpoint
│       └── model_pipeline.joblib   # Trained Scikit-Learn RandomForest pipeline
├── database/
│   ├── schema.sql                  # Complete relational schema (21 tables, Hibernate-compliant)
│   ├── seed.sql                    # Initial master data seed (skills, categories, domains)
│   ├── backup-restore.md           # Disaster recovery procedures
│   ├── data-dictionary.md          # Complete data dictionary
│   └── migrations/                 # Idempotent database migrations (V1.1, V1.2, V1.3)
├── scripts/
│   ├── backup.sh                   # Automated database dump & uploads archiving script
│   └── restore.sh                  # Atomic database restoration utility
├── docs/
│   ├── deployment.md               # End-to-end production deployment & operations guide
│   ├── api-plan.md                 # Complete REST API specification
│   ├── architecture.md             # Security and service topology design
│   └── wdlc-checklist.md           # Release verification checklist
├── tests/
│   ├── api-test-plan.md            # API verification plan
│   └── manual-frontend-checklist.md# UI verification checklist
├── docker-compose.yml              # Standard production Docker Compose topology (Option A)
├── docker-compose.prod.ssl.yml     # Direct TLS termination Compose override (Option B)
├── .env.example                    # Production configuration template (passwords & secrets)
├── .dockerignore                   # Build exclusion rules
├── .gitignore                      # Version control exclusion rules
├── README.md                       # Comprehensive project documentation
├── RELEASE_README.md               # This release document
└── RELEASE_MANIFEST.txt            # Complete cryptographic file manifest & SHA-256 hashes
```

---

## 3. Quick-Start Deployment Guide

### Step 3.1: Server Requirements
- **OS:** Ubuntu 22.04 LTS / 24.04 LTS, Debian 12, or RHEL 9
- **Docker:** Docker Engine 24.0+ and Docker Compose plugin 2.20+
- **Hardware:** Minimum 2 vCPU, 4GB RAM, 20GB SSD storage

### Step 3.2: Extract Release Package
```bash
unzip spars-v0.1.0-release.zip -d /opt/spars
cd /opt/spars
```

### Step 3.3: Configure Production Secrets (`.env`)
Copy the production environment template and restrict permissions:
```bash
cp .env.example .env
chmod 600 .env
nano .env
```

**Mandatory Security Settings in `.env`:**
- `DB_ROOT_PASSWORD`: Unique strong password ($\ge$ 20 characters).
- `DB_PASSWORD`: Unique strong password for `spars_app` ($\ge$ 20 characters).
- `JWT_SECRET`: Cryptographically strong random string ($\ge$ 32 characters / 256 bits).
- `SPARS_ADMIN_PASSWORD`: Unique administrative password ($\ge$ 16 characters).
- `SPARS_ADMIN_EMAIL`: Administrative email (e.g. `admin@spars.edu`).
- `SPARS_WEBSITE_URL`: Canonical public URL (e.g. `https://spars.yourdomain.com`).
- `SPARS_CORS_ALLOWED_ORIGINS`: Allowed client domains (e.g. `https://spars.yourdomain.com`).
- `SPARS_EMAIL_SENDING_ENABLED`: Leave set to `false` until SendGrid / SMTP credentials and sender verification are configured.

### Step 3.4: Launch the Stack

#### Option A: Behind Upstream Load Balancer / Reverse Proxy (Standard)
```bash
docker compose up -d --build
```

#### Option B: Direct Nginx TLS Termination on Host
```bash
# Provide valid host certificate and key paths in .env (SSL_CERT_PATH and SSL_KEY_PATH)
docker compose -f docker-compose.yml -f docker-compose.prod.ssl.yml up -d --build
```

### Step 3.5: Verify Container Health
```bash
docker compose ps
```
All 4 containers should report `Up (healthy)`:
- `spars-mysql` (healthy)
- `spars-backend` (healthy)
- `spars-frontend` (healthy)
- `spars-ml-service` (healthy)

Check API health endpoint:
```bash
curl -f http://localhost:80/api/health # or port 3000 if FRONTEND_PORT=3000
```
Expected response:
```json
{"status":"UP","service":"spars-backend","components":{"database":"UP","mlService":"UP"}}
```

---

## 4. Outbound Email Delivery Configuration & Safe Pause

The release defaults to **paused outbound email delivery**:
```env
SPARS_EMAIL_SENDING_ENABLED=false
```

- **Student Registration:** Functions 100% normally. New accounts are created immediately with full dashboard access. A `WelcomeEmailLog` is stored in MySQL with status `DISABLED` (0 failed attempts).
- **Contact Change OTPs:** Self-service email/phone changes safely report `PROVIDER_NOT_CONFIGURED` without exposing OTP codes or bypassing verification.
- **Application Startup:** The backend `ProductionSecurityValidator` skips SMTP credential validation while paused, preventing startup crashes.

### Reactivating Email Delivery in the Future:
Once your SendGrid API key or Corporate SMTP credentials are ready:
1. Update `.env`:
   ```env
   SPARS_EMAIL_SENDING_ENABLED=true
   SPARS_MAIL_HOST=smtp.sendgrid.net
   SPARS_MAIL_PORT=587
   SPARS_MAIL_USERNAME=apikey
   SPARS_MAIL_PASSWORD=SG.your_actual_api_key_here
   SPARS_MAIL_FROM=verified_sender@yourdomain.com
   SPARS_MAIL_TLS_ENABLE=true
   ```
2. Restart backend:
   ```bash
   docker compose up -d --no-deps backend
   ```

---

## 5. Automated Disaster Recovery & Backups

Two hardened shell scripts are bundled in `scripts/`:

### Create an Atomic Backup:
```bash
chmod +x scripts/backup.sh scripts/restore.sh
./scripts/backup.sh /var/backups/spars
```
- Performs a consistent `mysqldump` streamed directly to gzip.
- Archives persistent certificate and avatar uploads from `/app/uploads`.
- Enforces `chmod 600` on generated archives.
- Automatically purges backups older than 7 days.

### Restore from Backup:
```bash
./scripts/restore.sh /var/backups/spars/spars_db_TARGET_TIMESTAMP.sql.gz
```
- Restores database dump into `spars-mysql`.
- Restarts `spars-backend` to refresh JPA states.
- Executes automated post-restore health check against `/api/health`.

---

## 6. Emergency Rollback Procedure

If an update introduces regressions:
```bash
# 1. Roll back containers to previous image/build:
docker compose up -d --no-deps backend frontend

# 2. If database rollback is needed, restore previous snapshot:
./scripts/restore.sh /var/backups/spars/spars_db_PRE_UPDATE.sql.gz
```

---

## 7. Safety Invariants Confirmed

- **Zero Course / Branch Fields:** Zero generic Course or Branch fields exist in student entities, profiles, DTOs, or registration forms.
- **Zero Secret Exposure:** No passwords, JWT secrets, database secrets, or OTP codes are bundled in this release.
- **Production Fail-Safe:** Refuses to boot if development defaults or `CHANGE_ME` placeholders are used with production flags.

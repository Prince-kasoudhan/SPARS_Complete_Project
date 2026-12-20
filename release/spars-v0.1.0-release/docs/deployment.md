# SPARS Production Deployment & Operations Guide

This operational manual details the end-to-end procedures for building, provisioning, deploying, and maintaining **SPARS** in production.

---

## 1. System Overview & Container Architecture

The production architecture consists of four tightly integrated, non-root containers coordinated via Docker Compose:

```
                            [ Public Web Traffic (Port 80/443) ]
                                            │
                                            ▼
                    ┌──────────────────────────────────────────────┐
                    │               spars-frontend                 │
                    │        (Nginx 1.27 + React 19 SPA)          │
                    │  - Serves static assets                      │
                    │  - Reverse-proxies /api/ to backend:8080     │
                    └──────────────────────┬───────────────────────┘
                                           │
                     ┌─────────────────────┴─────────────────────┐
                     │ (Internal Bridge Network: spars_internal) │
                     ▼                                           ▼
       ┌───────────────────────────┐               ┌───────────────────────────┐
       │       spars-backend       │               │     spars-ml-service      │
       │ (Spring Boot 3.5.6 / JRE21│◄─────────────►│  (FastAPI / Scikit-Learn  │
       │   Non-root user: 10001)   │               │   Non-root user: 10002)   │
       └─────────────┬─────────────┘               └───────────────────────────┘
                     │ (MySQL Protocol: 3306)
                     ▼
       ┌───────────────────────────┐
       │        spars-mysql        │
       │ (MySQL 8.0, utf8mb4)      │
       │ (Port 3306 NOT published) │
       └───────────────────────────┘
```

---

## 2. Pre-Deployment: Actions on Windows Developer Machine

Execute these commands locally in PowerShell to validate tests and compile the production artifacts prior to server transfer:

```powershell
# 1. Navigate to the backend directory and run the full test suite
cd c:\Users\hp\Desktop\SPARs\SPARS_Complete_Project\backend
mvn.cmd test

# 2. Package the production executable JAR (verifies compiler and packaging)
mvn.cmd clean package -DskipTests

# 3. Navigate to the frontend directory and run production asset build
cd c:\Users\hp\Desktop\SPARs\SPARS_Complete_Project\frontend
npm.cmd run build
```

**Artifacts validated:**
- `backend/target/spars-backend-0.1.0-SNAPSHOT.jar`
- `frontend/dist/` (HTML, JS, CSS bundles)

---

## 3. Server Provisioning: Linux Ubuntu 22.04 / 24.04 LTS Setup

### Step 3.1: Install Docker Engine and Docker Compose Plugin
```bash
# Update repository indexes and install prerequisite packages
sudo apt-get update
sudo apt-get install -y ca-certificates curl gnupg lsb-release

# Add Docker's official GPG key
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg

# Add Docker repository to Apt sources
echo \
  "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu \
  $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | \
  sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

# Install Docker Engine and Compose
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Verify installation
docker --version
docker compose version
```

### Step 3.2: Transfer Application Code to Production Host
```bash
# Create application root directory
sudo mkdir -p /opt/spars
sudo chown -R $USER:$USER /opt/spars
cd /opt/spars

# Clone or copy repository files into /opt/spars
# Ensure the following file tree exists:
# /opt/spars/
# ├── backend/
# │   ├── Dockerfile
# │   ├── pom.xml
# │   └── src/
# ├── frontend/
# │   ├── Dockerfile
# │   ├── nginx.conf
# │   ├── package.json
# │   ├── package-lock.json
# │   └── src/
# ├── ml-service/
# │   ├── Dockerfile
# │   ├── requirements.txt
# │   └── app/
# ├── database/
# │   └── schema.sql
# ├── docker-compose.yml
# └── .env.example
```

### Step 3.3: Configure Production Secrets (`.env`)
```bash
# Copy the secure configuration template
cp .env.example .env

# Lock down permissions immediately so only owner can view secrets
chmod 600 .env

# Edit .env and supply unique, cryptographically strong passwords:
nano .env
```

**Mandatory Security Settings in `.env`:**
- `DB_ROOT_PASSWORD`: Unique string (min 20 chars).
- `DB_PASSWORD`: Unique string (min 20 chars).
- `JWT_SECRET`: Random string of **at least 32 characters** (cannot equal development default).
- `SPARS_ADMIN_PASSWORD`: Strong password (cannot equal `Admin@Spars2026!`).
- `SPARS_CORS_ALLOWED_ORIGINS`: Your production domain (e.g., `https://spars.yourdomain.com`).
- `FRONTEND_PORT`: `80` (or `443` if terminating TLS directly).
- `FRONTEND_SSL_PORT`: `443` (used with `docker-compose.prod.ssl.yml`).
- `SSL_CERT_PATH`: Host path to fullchain certificate (used with `docker-compose.prod.ssl.yml`).
- `SSL_KEY_PATH`: Host path to private key (used with `docker-compose.prod.ssl.yml`).

### Step 3.4: HTTPS / TLS Deployment Architecture Selection

SPARS provides two hardened deployment options for HTTPS/TLS traffic:

#### Option A: External Ingress / Trusted Reverse Proxy (Recommended for Cloud)
Suitable for deployments behind cloud load balancers or edge ingresses (AWS ALB, Cloudflare, Traefik, GCP Cloud Load Balancing, HAProxy).
- **Architecture**: The upstream load balancer terminates TLS on port 443 with its own certificates and proxies cleartext HTTP to `spars-frontend` on port 80 over an internal VPC or private overlay network.
- **Header Forwarding**: The load balancer injects standard headers:
  - `X-Forwarded-Proto: https`
  - `X-Forwarded-For: <client-ip>`
  - `Host: <domain>`
- **Loop Prevention & Safe Forwarding**: `frontend/nginx.conf` employs an Nginx `map` directive to preserve the upstream `$http_x_forwarded_proto`, ensuring Spring Boot's native forward-headers strategy (`server.forward-headers-strategy=native`) generates correct HTTPS URLs without infinite redirect loops.
- **Security Headers**: Nginx automatically injects clickjacking protection, MIME sniffing protection, referrer policy, and Content Security Policy (CSP).
- **Launch Command**:
  ```bash
  docker compose up -d --build
  ```

#### Option B: Direct Nginx TLS Termination with External Certificates
Suitable for standalone virtual machines (e.g. Ubuntu VPS on Hetzner, DigitalOcean, Linode, AWS EC2) where Nginx terminates TLS directly.
- **Architecture**: Nginx listens on both port 80 (HTTP) and port 443 (HTTPS) using the production override `docker-compose.prod.ssl.yml`.
- **Certificate Mounting**: Host certificates are mounted strictly **read-only** (`:ro`) into the container at `/etc/nginx/certs/spars.crt` and `/etc/nginx/certs/spars.key`. Never commit private keys or bake certificates into Docker images!
- **HTTP Redirection**: All port 80 requests are permanently redirected (HTTP 301) to `https://$host$request_uri`, except for `/.well-known/acme-challenge/` paths which serve ACME validation challenges for Let's Encrypt / Certbot automated renewals.
- **TLS Configuration**: Restricted to TLSv1.2 and TLSv1.3 with Mozilla Intermediate cipher suites, session resumption caching, and disabled session tickets.
- **HSTS Enforcement**: Emits `Strict-Transport-Security: max-age=31536000` on all HTTPS responses. Notice that `includeSubDomains` and `preload` are intentionally omitted until domain-wide verification is performed.
- **Certbot Setup Example on Host**:
  ```bash
  # 1. Install Certbot on the Ubuntu host
  sudo apt-get update && sudo apt-get install -y certbot

  # 2. Obtain certificate (using standalone mode before launching stack, or webroot after)
  sudo certbot certonly --standalone -d spars.yourdomain.com

  # 3. Reference certificates in /opt/spars/.env:
  # SSL_CERT_PATH=/etc/letsencrypt/live/spars.yourdomain.com/fullchain.pem
  # SSL_KEY_PATH=/etc/letsencrypt/live/spars.yourdomain.com/privkey.pem
  # FRONTEND_SSL_PORT=443
  ```
- **Launch Command**:
  ```bash
  docker compose -f docker-compose.yml -f docker-compose.prod.ssl.yml up -d --build
  ```

#### Content Security Policy (CSP) & Header Specifications
Both deployment options enforce a verified Content Security Policy tailored to the SPARS frontend:
```text
default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'; frame-ancestors 'self'; base-uri 'self'; form-action 'self';
```
- `'unsafe-inline'` in `script-src`: Required for the zero-flash theme bootstrap script in `index.html`.
- `'unsafe-inline'` in `style-src`: Required for dynamic React 19 inline styles (progress bars, badge widths, KPI metrics).
- `blob:` and `data:` in `img-src`: Required for local avatar previews via `URL.createObjectURL()` and embedded SVG icons.
- `connect-src 'self'`: Restricts all asynchronous API interactions to the same-origin reverse-proxied `/api/` endpoints.
- `frame-ancestors 'self'`: Prevents clickjacking from external frames while allowing same-origin embedding if needed.

---

## 4. Launching the Production Stack

### Launch via Option A (Upstream Load Balancer / Ingress):
```bash
cd /opt/spars
docker compose up -d --build
```

### Launch via Option B (Direct Nginx TLS Termination):
```bash
cd /opt/spars
docker compose -f docker-compose.yml -f docker-compose.prod.ssl.yml up -d --build
```

### Standalone Executable JAR Launch (Bare-Metal Alternative):
If running the compiled backend JAR directly on the host without Docker:
```bash
export SPRING_PROFILES_ACTIVE=prod
export SPARS_RELEASE=true
# Launch with explicit production profile:
java -Dspring.profiles.active=prod -jar target/spars-backend-0.1.0-SNAPSHOT.jar
```
> [!IMPORTANT]
> The `ProductionSecurityValidator` enforces strict fail-fast validation. It will abort startup immediately if:
> - The production profile (`prod` or `production`) is missing when external databases or release flags are active.
> - The `JWT_SECRET` is missing, blank, weak (< 32 characters), or equals the development default / placeholder.
> - The `SPARS_ADMIN_PASSWORD` is missing, weak (< 8 characters), or equals the development default / placeholder.
> - The `SPARS_ADMIN_EMAIL` is missing or blank.
> - An embedded or file-based H2 database is detected instead of MySQL 8.

### Verify Container Runtime Health
```bash
docker compose ps
```

Expected output:
```text
NAME                IMAGE                COMMAND                  SERVICE      STATUS                    PORTS
spars-mysql         mysql:8.0            "docker-entrypoint.s…"   mysql        Up (healthy)              3306/tcp
spars-ml-service    spars-ml-service     "uvicorn app.main:ap…"   ml-service   Up (healthy)              8000/tcp
spars-backend       spars-backend        "java -XX:+UseContai…"   backend      Up (healthy)              8080/tcp
spars-frontend      spars-frontend       "/docker-entrypoint.…"   frontend     Up (healthy)              0.0.0.0:80->80/tcp, 0.0.0.0:443->443/tcp
```

---

## 5. Health Checks & Verification

Verify that each subsystem responds as expected:

```bash
# 1. Verify frontend Nginx serves index.html
curl -I http://localhost/
# Expected: HTTP/1.1 200 OK

# 2. Verify backend health probe through Nginx reverse proxy
curl -s http://localhost/api/health | jq .
# Expected output:
# {
#   "status": "UP",
#   "database": "CONNECTED",
#   "mlService": "UP"
# }

# 3. Verify security validator prevented unauthorized defaults
docker compose logs backend | grep "Production Security Validator"
# Expected output:
# "Production Security Validator: Verified that production configuration uses custom secrets and external database."

# 4. Verify HTTP-to-HTTPS redirection (Direct TLS Option B):
curl -I http://localhost/
# Expected output:
# HTTP/1.1 301 Moved Permanently
# Location: https://localhost/

# 5. Verify HTTPS response and security headers (Direct TLS Option B):
curl -kI https://localhost/
# Expected output:
# HTTP/2 200
# strict-transport-security: max-age=31536000
# content-security-policy: default-src 'self'; script-src 'self' 'unsafe-inline'; ...
# x-frame-options: SAMEORIGIN
# x-content-type-options: nosniff
```

---

## 6. Operational Logs Monitoring

```bash
# Follow logs across all containers
docker compose logs -f

# Follow backend logs specifically (e.g. security audits, API requests)
docker compose logs -f backend

# Follow web server / reverse proxy access logs
docker compose logs -f frontend

# Inspect MySQL database startup and query logs
docker compose logs -f mysql
```

---

## 7. Automated Backups & Disaster Recovery

### Step 7.1: Performing an Atomic Database Dump
```bash
BACKUP_DIR="/var/backups/spars"
sudo mkdir -p "$BACKUP_DIR"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")

# Execute consistent mysqldump inside the running container without exposing port 3306
docker compose exec -T mysql mysqldump \
  -u root -p$(grep DB_ROOT_PASSWORD .env | cut -d '=' -f2) \
  --single-transaction \
  --quick \
  --routines \
  --triggers \
  --default-character-set=utf8mb4 \
  --databases spars_db | gzip > "$BACKUP_DIR/spars_db_${TIMESTAMP}.sql.gz"

chmod 600 "$BACKUP_DIR/spars_db_${TIMESTAMP}.sql.gz"
echo "Backup created at: $BACKUP_DIR/spars_db_${TIMESTAMP}.sql.gz"
```

### Step 7.2: Backing Up Uploaded Files (Certificates & Avatars)
```bash
# Backup persistent volume directory
docker run --rm \
  --volumes-from spars-backend \
  -v "$BACKUP_DIR":/backup \
  alpine tar -czf "/backup/spars_uploads_${TIMESTAMP}.tar.gz" -C /app uploads/

chmod 600 "$BACKUP_DIR/spars_uploads_${TIMESTAMP}.tar.gz"
```

### Step 7.3: Database Restoration Drill
```bash
# 1. Unpack and restore into running mysql container
gunzip -c "$BACKUP_DIR/spars_db_TARGET_TIMESTAMP.sql.gz" | \
  docker compose exec -T mysql mysql -u root -p$(grep DB_ROOT_PASSWORD .env | cut -d '=' -f2) spars_db

# 2. Restart backend to refresh JPA entity states
docker compose restart backend
```

---

## 8. Application Updates Procedure (Zero-Downtime Pipeline)

When deploying new code revisions:

```bash
cd /opt/spars

# 1. Pull or copy updated source code files
git pull origin main

# 2. Apply any pending database schema migrations on the running database:
# (Safe idempotent execution; required for Spring Boot prod profile ddl-auto=validate)
APP_DB_PASS=$(grep -E "^DB_PASSWORD=" .env | head -n 1 | cut -d '=' -f2-)
docker compose exec -T mysql mysql -u spars_app -p"$APP_DB_PASS" spars_db < database/migrations/V1.1__add_revoked_tokens.sql
docker compose exec -T mysql mysql -u spars_app -p"$APP_DB_PASS" spars_db < database/migrations/V1.2__add_welcome_email_logs.sql

# 3. Rebuild images with updated cache
docker compose build --no-cache backend frontend

# 4. Rolling update of running containers without database volume recreation
docker compose up -d --no-deps backend frontend

# 5. Verify post-deployment health
curl -f http://localhost/api/health
```

---

## 9. Emergency Rollback Runbook

If a deployment introduces regressions, container crashes, or failed health probes, execute this rollback procedure:

### Step 9.1: Immediate Application Container Rollback
```bash
cd /opt/spars

# 1. Checkout the previous known-good git release tag or commit
git checkout v0.1.0-release # or target commit hash

# 2. Fast image rebuild of application containers
docker compose build backend frontend

# 3. Rolling update to re-launch known-good containers without database disruption
docker compose up -d --no-deps backend frontend
```

### Step 9.2: Database State Restoration (If Schema / Data Corrupted)
If an incompatible database change occurred during deployment:
```bash
# 1. Stop backend container to prevent new transactions
docker compose stop backend

# 2. Ingest pre-deployment database backup using restoration script:
./scripts/restore.sh /var/backups/spars/spars_db_PRE_DEPLOYMENT_TIMESTAMP.sql.gz

# 3. Restart backend and verify health
docker compose restart backend
curl -f http://localhost/api/health
```

---

## 10. Graceful Shutdown & Maintenance

```bash
# Stop containers gracefully (preserves database and upload volumes)
docker compose down

# Stop containers and remove orphaned resources (preserves named volumes)
docker compose down --remove-orphans

# WARNING: NEVER run 'docker compose down -v' in production, as this removes named database volumes!
```


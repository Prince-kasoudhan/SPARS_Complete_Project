# SPARS Database Backup & Disaster Recovery Procedures (MySQL 8)

This operational guide details the standard operating procedures for taking backups, verifying data integrity, and executing point-in-time restores for the SPARS production database.

---

## 1. Automated Logical Backups (Daily)

### Option A: Containerized Deployment (Recommended for Docker Compose)
Because port 3306 is isolated on the private `spars_internal` Docker network, execute `mysqldump` directly inside the container without exposing ports or storing credentials in CLI arguments:

```bash
#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="/var/backups/spars"
mkdir -p "$BACKUP_DIR"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_ARCHIVE="$BACKUP_DIR/spars_db_${TIMESTAMP}.sql.gz"

# 1. Atomic logical dump streamed directly to gzip
ROOT_PASS=$(grep -E "^DB_ROOT_PASSWORD=" .env | head -n 1 | cut -d '=' -f2-)
docker compose exec -T mysql mysqldump \
  -u root -p"$ROOT_PASS" \
  --single-transaction \
  --quick \
  --routines \
  --triggers \
  --default-character-set=utf8mb4 \
  --databases spars_db | gzip > "$BACKUP_ARCHIVE"

chmod 600 "$BACKUP_ARCHIVE"
echo "SPARS backup successfully created: $BACKUP_ARCHIVE"

# 2. Automated retention pruning: Remove daily backups older than 7 days
find "$BACKUP_DIR" -name "spars_db_*.sql.gz" -mtime +7 -delete
```

### Option B: Native Host MySQL Instance
For deployments with native MySQL 8 on the host:
```bash
BACKUP_DIR="/var/backups/spars"
mkdir -p "$BACKUP_DIR"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILE="$BACKUP_DIR/spars_db_${TIMESTAMP}.sql"

mysqldump \
  --host="${DB_HOST:-localhost}" \
  --port="${DB_PORT:-3306}" \
  --user="${DB_USERNAME:-root}" \
  --password="${DB_PASSWORD}" \
  --single-transaction \
  --quick \
  --routines \
  --triggers \
  --default-character-set=utf8mb4 \
  --databases spars_db > "$BACKUP_FILE"

gzip "$BACKUP_FILE"
chmod 600 "${BACKUP_FILE}.gz"
```

---

## 2. File Uploads & Certificates Backup

Student verification files (internship certificates and profile pictures) are stored under persistent volumes or host directories configured by `spars.upload.dir` (default: `/app/uploads` in container).

### For Docker Compose:
```bash
docker run --rm \
  --volumes-from spars-backend \
  -v "$BACKUP_DIR":/backup \
  alpine tar -czf "/backup/spars_uploads_${TIMESTAMP}.tar.gz" -C /app uploads/

chmod 600 "$BACKUP_DIR/spars_uploads_${TIMESTAMP}.tar.gz"
find "$BACKUP_DIR" -name "spars_uploads_*.tar.gz" -mtime +7 -delete
```

---

## 3. Database Restoration Procedure

### Step 3.1: Containerized Restore into Docker MySQL
```bash
# Option 1: Using the automated restoration utility script
./scripts/restore.sh /var/backups/spars/spars_db_TARGET_TIMESTAMP.sql.gz

# Option 2: Manual pipe restore
TARGET_BACKUP="/var/backups/spars/spars_db_TARGET_TIMESTAMP.sql.gz"
ROOT_PASS=$(grep -E "^DB_ROOT_PASSWORD=" .env | head -n 1 | cut -d '=' -f2-)

gunzip -c "$TARGET_BACKUP" | docker compose exec -T mysql mysql -u root -p"$ROOT_PASS" spars_db
docker compose restart backend
```

### Step 3.2: Native Host MySQL Restore
```bash
gunzip -c /var/backups/spars/spars_db_YYYYMMDD_HHMMSS.sql.gz | mysql -u root -p spars_db
```

### Step 3.3: Post-Restore Verification
Run the SPARS health probe and admin data quality audit to confirm record integrity:
```bash
curl -f http://localhost:8080/api/health
```
Expected output:
```json
{
  "status": "UP",
  "service": "spars-backend",
  "components": {
    "database": "UP",
    "mlService": "UP"
  }
}
```

---

## 4. Scheduling & Retention Policy

1. **Automated Cron Scheduling**: Configure daily midnight backup in `/etc/cron.d/spars-backup`:
   ```cron
   0 2 * * * root cd /opt/spars && /opt/spars/scripts/backup.sh >> /var/log/spars-backup.log 2>&1
   ```
2. **Local Retention**: Keep 7 daily backups, 4 weekly backups, and 12 monthly archives on the host.
3. **Off-Site Sync**: Replicate compressed archives (`.sql.gz` and `.tar.gz`) to encrypted cloud object storage (e.g., AWS S3 with KMS SSE or Google Cloud Storage) with bucket versioning enabled.
4. **Drill Frequency**: Execute a test restore drill once per quarter on a disposable staging instance.

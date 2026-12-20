#!/usr/bin/env bash
# ==============================================================================
# SPARS Production Database & Uploads Backup Utility
# ==============================================================================
# Usage:
#   ./scripts/backup.sh [BACKUP_DIR]
#
# Default Backup Directory: /var/backups/spars
# ==============================================================================
set -euo pipefail

BACKUP_DIR="${1:-/var/backups/spars}"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
DB_BACKUP_FILE="${BACKUP_DIR}/spars_db_${TIMESTAMP}.sql.gz"
UPLOADS_BACKUP_FILE="${BACKUP_DIR}/spars_uploads_${TIMESTAMP}.tar.gz"

echo "=================================================================="
echo "SPARS Production Backup Drill - ${TIMESTAMP}"
echo "=================================================================="

# Ensure backup destination exists with restricted permissions
mkdir -p "${BACKUP_DIR}"
chmod 700 "${BACKUP_DIR}"

# Validate .env exists
if [ ! -f .env ]; then
  echo "[-] ERROR: .env file not found in current working directory ($(pwd))." >&2
  exit 1
fi

# Extract DB_ROOT_PASSWORD safely without printing to stdout
ROOT_PASS=$(grep -E "^DB_ROOT_PASSWORD=" .env | head -n 1 | cut -d '=' -f2-)
if [ -z "${ROOT_PASS}" ]; then
  echo "[-] ERROR: DB_ROOT_PASSWORD not found in .env." >&2
  exit 1
fi

echo "[+] 1. Performing consistent logical database dump (MySQL 8)..."
docker compose exec -T mysql mysqldump \
  -u root -p"${ROOT_PASS}" \
  --single-transaction \
  --quick \
  --routines \
  --triggers \
  --default-character-set=utf8mb4 \
  --databases spars_db | gzip > "${DB_BACKUP_FILE}"

chmod 600 "${DB_BACKUP_FILE}"
echo "[✓] Database backup created: ${DB_BACKUP_FILE} ($(du -h "${DB_BACKUP_FILE}" | cut -f1))"

echo "[+] 2. Archiving persistent certificate and avatar uploads..."
if docker ps --format '{{.Names}}' | grep -q "spars-backend"; then
  docker run --rm \
    --volumes-from spars-backend \
    -v "${BACKUP_DIR}":/backup \
    alpine tar -czf "/backup/spars_uploads_${TIMESTAMP}.tar.gz" -C /app uploads/
  chmod 600 "${UPLOADS_BACKUP_FILE}"
  echo "[✓] Uploads backup created: ${UPLOADS_BACKUP_FILE} ($(du -h "${UPLOADS_BACKUP_FILE}" | cut -f1))"
else
  echo "[!] Notice: spars-backend container not running; skipping uploads volume archive."
fi

echo "[+] 3. Pruning database backups older than 7 days in ${BACKUP_DIR}..."
find "${BACKUP_DIR}" -name "spars_db_*.sql.gz" -mtime +7 -delete || true
find "${BACKUP_DIR}" -name "spars_uploads_*.tar.gz" -mtime +7 -delete || true

echo "=================================================================="
echo "[✓] SPARS Backup Completed Successfully."
echo "=================================================================="

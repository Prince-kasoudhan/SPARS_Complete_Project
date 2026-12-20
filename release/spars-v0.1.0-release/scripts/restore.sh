#!/usr/bin/env bash
# ==============================================================================
# SPARS Production Database & Uploads Restoration Utility
# ==============================================================================
# Usage:
#   ./scripts/restore.sh <path_to_database_backup.sql.gz> [path_to_uploads_backup.tar.gz]
# ==============================================================================
set -euo pipefail

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <path_to_spars_db_archive.sql.gz> [path_to_uploads_archive.tar.gz]" >&2
  exit 1
fi

DB_BACKUP_FILE="$1"
UPLOADS_BACKUP_FILE="${2:-}"

if [ ! -f "${DB_BACKUP_FILE}" ]; then
  echo "[-] ERROR: Database backup archive not found: ${DB_BACKUP_FILE}" >&2
  exit 1
fi

if [ ! -f .env ]; then
  echo "[-] ERROR: .env file not found in current directory." >&2
  exit 1
fi

ROOT_PASS=$(grep -E "^DB_ROOT_PASSWORD=" .env | head -n 1 | cut -d '=' -f2-)
if [ -z "${ROOT_PASS}" ]; then
  echo "[-] ERROR: DB_ROOT_PASSWORD not found in .env." >&2
  exit 1
fi

echo "=================================================================="
echo "SPARS Production Database Restoration"
echo "Target Archive: ${DB_BACKUP_FILE}"
echo "=================================================================="

echo "[+] 1. Ingesting and executing database dump into spars-mysql..."
gunzip -c "${DB_BACKUP_FILE}" | docker compose exec -T mysql mysql -u root -p"${ROOT_PASS}" spars_db

echo "[+] 2. Restarting backend container to re-validate JPA entity state..."
docker compose restart backend

if [ -n "${UPLOADS_BACKUP_FILE}" ] && [ -f "${UPLOADS_BACKUP_FILE}" ]; then
  echo "[+] 3. Restoring uploads volume archive..."
  docker run --rm \
    --volumes-from spars-backend \
    -v "$(dirname "${UPLOADS_BACKUP_FILE}")":/backup \
    alpine tar -xzf "/backup/$(basename "${UPLOADS_BACKUP_FILE}")" -C /app
  echo "[✓] Uploads restored."
fi

echo "[+] 4. Verifying post-restoration health probe..."
sleep 5
docker compose exec -T backend curl -f http://localhost:8080/api/health || {
  echo "[-] Warning: Health probe returned non-200. Check docker compose logs backend." >&2
  exit 1
}

echo "=================================================================="
echo "[✓] SPARS Database Restoration Complete & Verified."
echo "=================================================================="

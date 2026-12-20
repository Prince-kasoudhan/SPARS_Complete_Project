# ==============================================================================
# SPARS Machine Learning Service - Production Dockerfile (FastAPI / Scikit-Learn)
# ==============================================================================

FROM python:3.11-slim
WORKDIR /app

# Install security updates and dependencies
COPY requirements.txt .
RUN pip install --no-cache-dir --upgrade pip && \
    pip install --no-cache-dir --default-timeout=120 --retries=5 -r requirements.txt

# Run as non-privileged service account
RUN groupadd -g 10002 sparsml && \
    useradd -u 10002 -g sparsml -m -s /bin/bash sparsml && \
    chown -R sparsml:sparsml /app

COPY --chown=sparsml:sparsml app/ ./app/
COPY --chown=sparsml:sparsml student_dataset_10000_rows.csv ./student_dataset_10000_rows.csv

USER sparsml:sparsml

EXPOSE 8000

# Health check probe against FastAPI /health endpoint
HEALTHCHECK --interval=20s --timeout=5s --start-period=15s --retries=3 \
  CMD python -c "import urllib.request; urllib.request.urlopen('http://localhost:8000/health')" || exit 1

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "1"]

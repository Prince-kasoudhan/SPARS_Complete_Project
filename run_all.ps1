# Run all SPARS services (ML, Backend, Frontend) on Windows PowerShell
# Usage: .\\run_all.ps1
# Each service starts in a new PowerShell window so logs stay visible.

# ---------------------------------------------------------------
# Ensure Java 21 (required by the backend) is on the PATH
$jdkPath = "C:\Program Files\Java\jdk-21"
if (Test-Path $jdkPath) {
    $env:JAVA_HOME = $jdkPath
    $env:PATH = "$jdkPath\bin;$env:PATH"
    Write-Host "JAVA_HOME set to $jdkPath"
} else {
    Write-Warning "JDK 21 not found at $jdkPath – install it or adjust the path in this script."
}
# ---------------------------------------------------------------

function Start-MLService {
    $mlDir = Join-Path $PSScriptRoot "ml-service"
    Write-Host "Starting ML service..."
    Start-Process powershell -ArgumentList "-NoExit","-Command","cd '$mlDir'; if (-not (Test-Path .venv)) { python -m venv .venv }; .\\.venv\\Scripts\\activate; pip install -r requirements.txt; uvicorn app.main:app --reload --port 8000" -WorkingDirectory $mlDir
}

function Start-Backend {
    $backendDir = Join-Path $PSScriptRoot "backend"
    Write-Host "Starting Spring Boot backend..."
    Start-Process powershell -ArgumentList "-NoExit","-Command","cd '$backendDir'; mvn.cmd spring-boot:run" -WorkingDirectory $backendDir
}

function Start-Frontend {
    $frontendDir = Join-Path $PSScriptRoot "frontend"
    Write-Host "Starting React frontend..."
    Start-Process powershell -ArgumentList "-NoExit","-Command","cd '$frontendDir'; npm install; npm run dev" -WorkingDirectory $frontendDir
}

# ---------- Optional MySQL via Docker (if Docker is installed) ----------
if (Get-Command docker -ErrorAction SilentlyContinue) {
    Write-Host "Docker detected. Starting MySQL container..."
    docker compose up -d mysql
    # Wait for MySQL healthcheck (simple loop)
    Write-Host "Waiting for MySQL to become healthy..."
    $maxAttempts = 30
    for ($i = 0; $i -lt $maxAttempts; $i++) {
        $status = docker inspect -f "{{.State.Health.Status}}" spars-mysql 2>$null
        if ($status -eq "healthy") { break }
        Start-Sleep -Seconds 2
    }
    if ($status -ne "healthy") {
        Write-Warning "MySQL did not become healthy in time. Check logs with 'docker logs spars-mysql'."
    } else {
        Write-Host "MySQL is healthy."
    }
} else {
    Write-Warning "Docker not found. Ensure a MySQL server is running locally and reachable on port 3306."
}

# Start application services (ML, Backend, Frontend)
Start-MLService
Start-Backend
Start-Frontend

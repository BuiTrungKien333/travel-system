param(
    [ValidateRange(1, 65535)][int]$Port = 18081,
    [switch]$WithoutAi,
    [switch]$UsePackagedJar,
    [uri]$WebUrl
)
$ErrorActionPreference = 'Stop'

if ($WebUrl -and (-not $WebUrl.IsAbsoluteUri -or $WebUrl.Scheme -notin @('http', 'https') -or
    $WebUrl.UserInfo -or $WebUrl.Query -or $WebUrl.Fragment -or $WebUrl.AbsolutePath -ne '/')) {
    throw 'WebUrl must be an HTTP(S) origin without credentials, path, query or fragment.'
}

$taskRoot = Split-Path -Parent $PSScriptRoot
$taskOccupied = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() |
    Where-Object { $_.Port -eq $Port }
if ($taskOccupied) {
    throw "Port $Port is already in use. Select another port: .\scripts\Start-Dev.ps1 -Port 18082"
}

# Docker and Spring share the same environment; backend-local values override root defaults.
$taskRootEnv = Join-Path $taskRoot '.env'
if (-not (Test-Path -LiteralPath $taskRootEnv)) {
    Copy-Item -LiteralPath (Join-Path $taskRoot '.env.example') -Destination $taskRootEnv
}
$taskJwtKeys = @('JWT_SECRET_KEY', 'JWT_REFRESH_KEY')
$taskBackendEnv = Join-Path $taskRoot 'backend/.env'
foreach ($taskEnvPath in @($taskRootEnv, $taskBackendEnv)) {
    if (Test-Path -LiteralPath $taskEnvPath) {
        foreach ($taskLine in Get-Content -LiteralPath $taskEnvPath) {
            if ($taskLine -match '^([A-Z_]+)=(.*)$') {
                if ($Matches[1] -in $taskJwtKeys -and [string]::IsNullOrWhiteSpace($Matches[2])) { continue }
                [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
            }
        }
    }
}
foreach ($taskKey in $taskJwtKeys) {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($taskKey, 'Process'))) {
        $taskSecret = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
        $taskConfig = [System.IO.File]::ReadAllText($taskRootEnv)
        $taskEntry = "$taskKey=$taskSecret"
        $taskPattern = "(?m)^${taskKey}=[^\r\n]*"
        if ($taskConfig -match $taskPattern) {
            $taskConfig = $taskConfig -replace $taskPattern, $taskEntry
        } else {
            $taskConfig = $taskConfig.TrimEnd() + [Environment]::NewLine + $taskEntry + [Environment]::NewLine
        }
        [System.IO.File]::WriteAllText($taskRootEnv, $taskConfig)
        [Environment]::SetEnvironmentVariable($taskKey, $taskSecret, 'Process')
    }
}
if ($env:MONGODB_ENABLED -eq 'true' -and [string]::IsNullOrWhiteSpace($env:MONGODB_URI)) {
    if (!$env:MONGO_ROOT_PASSWORD -or !$env:MONGO_APP_PASSWORD) {
        throw 'Set MONGO_ROOT_PASSWORD and MONGO_APP_PASSWORD in .env to enable local MongoDB.'
    }
    $taskMongoUser = [uri]::EscapeDataString($(if ($env:MONGO_APP_USER) { $env:MONGO_APP_USER } else { 'wego_telemetry' }))
    $taskMongoPassword = [uri]::EscapeDataString($env:MONGO_APP_PASSWORD)
    $taskMongoDatabase = [uri]::EscapeDataString($(if ($env:MONGODB_DATABASE) { $env:MONGODB_DATABASE } else { 'wego_telemetry' }))
    $taskMongoPort = if ($env:MONGO_PORT) { $env:MONGO_PORT } else { '27018' }
    $env:MONGODB_URI = "mongodb://${taskMongoUser}:${taskMongoPassword}@127.0.0.1:${taskMongoPort}/${taskMongoDatabase}?authSource=${taskMongoDatabase}&serverMonitoringMode=poll"
}
if ($WebUrl) {
    $taskWebOrigin = $WebUrl.GetLeftPart([System.UriPartial]::Authority)
    $env:AUTH_VERIFY_EMAIL_URL = "$taskWebOrigin/verify-email"
    $env:AUTH_RESET_PASSWORD_URL = "$taskWebOrigin/reset-password"
    $env:GOOGLE_LINK_URL = "$taskWebOrigin/google-link"
    $taskOrigins = if ($env:CORS_ALLOWED_ORIGINS) { $env:CORS_ALLOWED_ORIGINS } else {
        'http://localhost:3000,http://localhost:8081,http://localhost:8082'
    }
    $env:CORS_ALLOWED_ORIGINS = (@($taskOrigins.Split(',').Trim()) + $taskWebOrigin | Select-Object -Unique) -join ','
    Write-Host "Dev email links and CORS include $taskWebOrigin."
}
& docker compose --env-file $taskRootEnv -f (Join-Path $taskRoot 'docker-compose.yml') up -d --build --wait postgres
if ($LASTEXITCODE -ne 0) { throw 'Dev PostgreSQL with pgvector could not start.' }
if ($env:MONGODB_ENABLED -eq 'true') {
    & docker compose --env-file $taskRootEnv -f (Join-Path $taskRoot 'docker-compose.yml') up -d --wait mongodb
    if ($LASTEXITCODE -ne 0) { Write-Warning 'MongoDB is unavailable; starting core backend with PostgreSQL outbox buffering.' }
}

if ($WithoutAi) { $env:GEMINI_API_KEY = '' }
$env:SERVER_PORT = $Port.ToString()
Write-Host "Starting dev backend at http://localhost:$Port (database from the dev environment)."
Push-Location (Join-Path $taskRoot 'backend')
try {
    if ($UsePackagedJar) {
        $taskJar = Get-ChildItem -LiteralPath 'target' -Filter 'travel-backend-*.jar' | Sort-Object LastWriteTime -Descending | Select-Object -First 1
        if (-not $taskJar) { throw 'Build the backend first: .\mvnw.cmd -DskipTests package' }
        & java -Xmx768m -jar $taskJar.FullName '--spring.profiles.active=dev'
    } else {
        & .\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=dev'
    }
    if ($LASTEXITCODE -ne 0) { throw 'Dev backend failed.' }
} finally { Pop-Location }

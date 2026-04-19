param(
    [ValidateSet('start', 'stop', 'restart', 'status', 'logs', 'config', 'help')]
    [string]$Command = 'start',
    [string]$Service,
    [switch]$UseSafePorts
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ProjectRoot

function Write-Step {
    param([string]$Message)
    Write-Host "[>]" $Message -ForegroundColor Cyan
}

function Write-Info {
    param([string]$Message)
    Write-Host "[+]" $Message -ForegroundColor Green
}

function Write-WarnMessage {
    param([string]$Message)
    Write-Host "[!]" $Message -ForegroundColor Yellow
}

function Write-ErrorMessage {
    param([string]$Message)
    Write-Host "[x]" $Message -ForegroundColor Red
}

function Test-CommandAvailable {
    param([string]$Name)
    return $null -ne (Get-Command $Name -ErrorAction SilentlyContinue)
}

function Invoke-Compose {
    param([string[]]$ComposeArgs)
    & docker compose @ComposeArgs
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose $($ComposeArgs -join ' ') failed with exit code $LASTEXITCODE."
    }
}

function Test-DockerEngineRunning {
    & docker info *> $null
    return $LASTEXITCODE -eq 0
}

function Get-DockerDesktopPath {
    $candidates = @(
        'E:\Developer\Docker\Docker Desktop.exe',
        (Join-Path $env:ProgramFiles 'Docker\Docker\Docker Desktop.exe'),
        (Join-Path ${env:ProgramFiles(x86)} 'Docker\Docker\Docker Desktop.exe')
    ) | Where-Object { $_ -and (Test-Path $_) }

    if ($candidates.Count -gt 0) {
        return $candidates[0]
    }

    return $null
}

function Ensure-DockerReady {
    if (Test-DockerEngineRunning) {
        Write-Info "Docker engine is running."
        return
    }

    $dockerDesktopPath = Get-DockerDesktopPath
    if (-not $dockerDesktopPath) {
        throw "Docker Desktop was not found. Install Docker Desktop or start the Docker service first."
    }

    Write-WarnMessage "Docker engine is not running. Starting Docker Desktop..."
    Start-Process -FilePath $dockerDesktopPath | Out-Null

    $deadline = (Get-Date).AddMinutes(3)
    while ((Get-Date) -lt $deadline) {
        if (Test-DockerEngineRunning) {
            Write-Info "Docker engine is ready."
            return
        }

        Start-Sleep -Seconds 5
    }

    throw "Docker Desktop did not become ready within 3 minutes. Open Docker Desktop manually, confirm WSL/Linux engine is enabled, or start com.docker.service as Administrator."
}

function Initialize-EnvFile {
    $envPath = Join-Path $ProjectRoot '.env'
    $examplePath = Join-Path $ProjectRoot '.env.example'

    if (-not (Test-Path $envPath)) {
        if (-not (Test-Path $examplePath)) {
            throw ".env.example was not found."
        }

        Copy-Item $examplePath $envPath
        Write-Info "Created .env from .env.example."
    }
    else {
        Write-Info "Using existing .env file."
    }
}

function Get-EnvMap {
    $envPath = Join-Path $ProjectRoot '.env'
    $map = @{}

    if (-not (Test-Path $envPath)) {
        return $map
    }

    foreach ($line in Get-Content $envPath) {
        if ([string]::IsNullOrWhiteSpace($line)) {
            continue
        }

        if ($line.TrimStart().StartsWith('#')) {
            continue
        }

        $parts = $line -split '=', 2
        if ($parts.Count -eq 2) {
            $map[$parts[0]] = $parts[1]
        }
    }

    return $map
}

function Set-EnvValue {
    param(
        [string]$Key,
        [string]$Value
    )

    $envPath = Join-Path $ProjectRoot '.env'
    $lines = if (Test-Path $envPath) { [System.Collections.Generic.List[string]](Get-Content $envPath) } else { [System.Collections.Generic.List[string]]::new() }
    $updated = $false

    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match "^\Q$Key\E=") {
            $lines[$i] = "$Key=$Value"
            $updated = $true
            break
        }
    }

    if (-not $updated) {
        $lines.Add("$Key=$Value")
    }

    Set-Content -Path $envPath -Value $lines -Encoding UTF8
}

function Get-OccupiedPorts {
    $set = [System.Collections.Generic.HashSet[int]]::new()
    $connections = Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue

    foreach ($connection in $connections) {
        [void]$set.Add([int]$connection.LocalPort)
    }

    return $set
}

function Get-AvailablePort {
    param(
        [int]$PreferredPort,
        [System.Collections.Generic.HashSet[int]]$OccupiedPorts
    )

    $candidate = $PreferredPort
    while ($OccupiedPorts.Contains($candidate)) {
        $candidate++
    }

    return $candidate
}

function Apply-LocalPortStrategy {
    param([switch]$AlwaysUseSafePorts)

    $defaults = @(
        @{ Key = 'MYSQL_PORT'; Default = 3306; Safe = 13306; Label = 'MySQL' },
        @{ Key = 'REDIS_PORT'; Default = 6379; Safe = 16379; Label = 'Redis' },
        @{ Key = 'SERVER_PORT'; Default = 7100; Safe = 17100; Label = 'Server' },
        @{ Key = 'WEB_PORT'; Default = 7200; Safe = 17200; Label = 'Web' },
        @{ Key = 'TRIFLOW_AI_SERVICE_PORT'; Default = 8001; Safe = 18001; Label = 'AI service' },
        @{ Key = 'MINIO_API_PORT'; Default = 9000; Safe = 19000; Label = 'MinIO API' },
        @{ Key = 'MINIO_CONSOLE_PORT'; Default = 9001; Safe = 19001; Label = 'MinIO Console' }
    )

    $occupiedPorts = Get-OccupiedPorts
    $envMap = Get-EnvMap

    foreach ($item in $defaults) {
        $currentValue = if ($envMap.ContainsKey($item.Key)) { [int]$envMap[$item.Key] } else { $item.Default }
        $shouldAdjust = $AlwaysUseSafePorts.IsPresent -or ($currentValue -eq $item.Default -and $occupiedPorts.Contains($item.Default))

        if (-not $shouldAdjust) {
            continue
        }

        $targetPort = Get-AvailablePort -PreferredPort $item.Safe -OccupiedPorts $occupiedPorts
        Set-EnvValue -Key $item.Key -Value ([string]$targetPort)
        [void]$occupiedPorts.Add($targetPort)

        if ($AlwaysUseSafePorts.IsPresent) {
            Write-Info "$($item.Label) host port set to $targetPort."
        }
        else {
            Write-WarnMessage "$($item.Label) default port $($item.Default) is occupied. Using host port $targetPort instead."
        }
    }
}

function Wait-ForContainer {
    param(
        [string]$ContainerName,
        [string]$DisplayName,
        [int]$TimeoutSeconds
    )

    $elapsed = 0
    while ($elapsed -lt $TimeoutSeconds) {
        & docker inspect $ContainerName *> $null
        if ($LASTEXITCODE -ne 0) {
            Start-Sleep -Seconds 3
            $elapsed += 3
            continue
        }

        $hasHealth = & docker inspect --format '{{if .State.Health}}true{{else}}false{{end}}' $ContainerName
        if ($LASTEXITCODE -eq 0 -and $hasHealth -eq 'true') {
            $status = & docker inspect --format '{{.State.Health.Status}}' $ContainerName
            if ($status -eq 'healthy') {
                Write-Info "$DisplayName is ready."
                return
            }
            if ($status -eq 'unhealthy') {
                throw "$DisplayName reported unhealthy status. Run .\deploy.ps1 logs -Service $ContainerName to inspect logs."
            }
        }
        else {
            $isRunning = & docker inspect --format '{{.State.Running}}' $ContainerName
            if ($LASTEXITCODE -eq 0 -and $isRunning -eq 'true') {
                Write-Info "$DisplayName is running."
                return
            }
        }

        Start-Sleep -Seconds 3
        $elapsed += 3
    }

    throw "$DisplayName did not become ready within $TimeoutSeconds seconds."
}

function Show-Success {
    $envMap = Get-EnvMap
    $webPort = if ($envMap.ContainsKey('WEB_PORT')) { $envMap['WEB_PORT'] } else { '7200' }
    $serverPort = if ($envMap.ContainsKey('SERVER_PORT')) { $envMap['SERVER_PORT'] } else { '7100' }
    $aiPort = if ($envMap.ContainsKey('TRIFLOW_AI_SERVICE_PORT')) { $envMap['TRIFLOW_AI_SERVICE_PORT'] } else { '8001' }
    $minioConsolePort = if ($envMap.ContainsKey('MINIO_CONSOLE_PORT')) { $envMap['MINIO_CONSOLE_PORT'] } else { '9001' }

    Write-Host ""
    Write-Host "Triflow local services are up:" -ForegroundColor Green
    Write-Host "  Web:          http://localhost:$webPort"
    Write-Host "  Server API:   http://localhost:$serverPort"
    Write-Host "  AI Service:   http://localhost:$aiPort"
    Write-Host "  API Docs:     http://localhost:$serverPort/doc.html"
    Write-Host "  MinIO:        http://localhost:$minioConsolePort"
}

function Show-Help {
    Write-Host "Usage: .\deploy.ps1 <command> [-Service <name>] [-UseSafePorts]"
    Write-Host ""
    Write-Host "Commands:"
    Write-Host "  start    Build and start local services"
    Write-Host "  stop     Stop local services"
    Write-Host "  restart  Restart local services"
    Write-Host "  status   Show compose status"
    Write-Host "  logs     Follow logs for all services or one service"
    Write-Host "  config   Print merged compose config"
    Write-Host "  help     Show this help"
    Write-Host ""
    Write-Host "Examples:"
    Write-Host "  .\deploy.ps1 start"
    Write-Host "  .\deploy.ps1 start -UseSafePorts"
    Write-Host "  .\deploy.ps1 logs -Service server"
}

function Start-LocalStack {
    if (-not (Test-CommandAvailable -Name 'docker')) {
        throw "Docker CLI was not found."
    }

    Ensure-DockerReady
    Initialize-EnvFile
    Apply-LocalPortStrategy -AlwaysUseSafePorts:$UseSafePorts

    Write-Step "Starting Triflow containers..."
        Invoke-Compose -ComposeArgs @('up', '-d', '--build')

    Write-Step "Waiting for services..."
    Wait-ForContainer -ContainerName 'triflow-mysql' -DisplayName 'MySQL' -TimeoutSeconds 120
    Wait-ForContainer -ContainerName 'triflow-redis' -DisplayName 'Redis' -TimeoutSeconds 60
    Wait-ForContainer -ContainerName 'triflow-minio' -DisplayName 'MinIO' -TimeoutSeconds 60
    Wait-ForContainer -ContainerName 'triflow-ai-service' -DisplayName 'AI service' -TimeoutSeconds 90
    Wait-ForContainer -ContainerName 'triflow-server' -DisplayName 'Server' -TimeoutSeconds 300
    Wait-ForContainer -ContainerName 'triflow-web' -DisplayName 'Web' -TimeoutSeconds 90

    Show-Success
}

switch ($Command) {
    'start' {
        Start-LocalStack
    }
    'stop' {
        Invoke-Compose -ComposeArgs @('down')
    }
    'restart' {
        Invoke-Compose -ComposeArgs @('restart')
    }
    'status' {
        Invoke-Compose -ComposeArgs @('ps')
    }
    'logs' {
        if ($Service) {
            Invoke-Compose -ComposeArgs @('logs', '-f', $Service)
        }
        else {
            Invoke-Compose -ComposeArgs @('logs', '-f')
        }
    }
    'config' {
        Invoke-Compose -ComposeArgs @('config')
    }
    default {
        Show-Help
    }
}

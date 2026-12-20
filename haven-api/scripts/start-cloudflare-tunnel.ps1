<#
.SYNOPSIS
    Starts a Cloudflare Tunnel pointing to local haven-api (port 5555) and updates NewApp/.env
    with the active public HTTPS URL so HAVEN connects over the internet without USB or LAN IPs.
#>
param(
    [int]$Port = 5555,
    [string]$TunnelName = $env:CLOUDFLARED_TUNNEL_NAME,
    [string]$TunnelToken = $env:CLOUDFLARED_TUNNEL_TOKEN,
    [string]$NamedPublicUrl = $env:HAVEN_PUBLIC_API_URL
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$envPath = Join-Path $repoRoot "NewApp\.env"
$toolsDir = Join-Path $repoRoot ".tools\cloudflare-tunnel"
New-Item -ItemType Directory -Force -Path $toolsDir | Out-Null

$logFile = Join-Path $toolsDir "cloudflared.log"
$urlFile = Join-Path $toolsDir "tunnel-url.txt"
$pidFile = Join-Path $toolsDir "cloudflared.pid"

function Resolve-CloudflaredBinary {
    $cmd = Get-Command cloudflared -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $candidates = @(
        "C:\Program Files (x86)\cloudflared\cloudflared.exe",
        "C:\Program Files\cloudflared\cloudflared.exe"
    )
    foreach ($candidate in $candidates) {
        if (Test-Path $candidate) { return $candidate }
    }
    throw "cloudflared.exe not found. Install Cloudflare Tunnel (cloudflared) first."
}

function Update-NewAppEnv([string]$publicUrl) {
    $clean = $publicUrl.Trim().TrimEnd('/')
    $lines = @(
        "# Configuracion local para pruebas en debug (ignorado por Git).",
        "# URL publica HTTPS via Cloudflare Tunnel hacia haven-api (puerto $Port).",
        "PELIAPI_URL=$clean"
    )
    Set-Content -Path $envPath -Value $lines -Encoding UTF8
    Set-Content -Path $urlFile -Value $clean -Encoding UTF8
}

$cloudflared = Resolve-CloudflaredBinary
$namedConfig = Join-Path $env:USERPROFILE ".cloudflared\config.yml"

if ($TunnelToken) {
    Write-Host "Starting named Cloudflare Tunnel using CLOUDFLARED_TUNNEL_TOKEN..."
    if ($NamedPublicUrl) { Update-NewAppEnv $NamedPublicUrl }
    & $cloudflared tunnel --no-autoupdate run --token $TunnelToken
    exit $LASTEXITCODE
}

if ($TunnelName -and (Test-Path $namedConfig)) {
    Write-Host "Starting named Cloudflare Tunnel '$TunnelName' using $namedConfig..."
    if ($NamedPublicUrl) { Update-NewAppEnv $NamedPublicUrl }
    & $cloudflared tunnel --no-autoupdate --config $namedConfig run $TunnelName
    exit $LASTEXITCODE
}

Write-Host "Starting Cloudflare Quick Tunnel -> http://127.0.0.1:$Port ..."
if (Test-Path $logFile) { Remove-Item $logFile -Force -ErrorAction SilentlyContinue }

$proc = Start-Process -FilePath $cloudflared `
    -ArgumentList @("tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:$Port", "--loglevel", "info", "--logfile", $logFile) `
    -PassThru -WindowStyle Hidden

Set-Content -Path $pidFile -Value $proc.Id -Encoding ASCII

$deadline = (Get-Date).AddSeconds(30)
$detectedUrl = $null
while ((Get-Date) -lt $deadline) {
    if ($proc.HasExited) {
        $tail = if (Test-Path $logFile) { (Get-Content $logFile -Tail 20) -join "`n" } else { "" }
        throw "cloudflared exited unexpectedly (code $($proc.ExitCode)).`n$tail"
    }
    if (Test-Path $logFile) {
        $content = Get-Content $logFile -Raw -ErrorAction SilentlyContinue
        if ($content -match '(https://[a-z0-9-]+\.trycloudflare\.com)') {
            $detectedUrl = $Matches[1]
            break
        }
    }
    Start-Sleep -Milliseconds 400
}

if (-not $detectedUrl) {
    Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
    throw "Timed out waiting for trycloudflare.com URL. Check $logFile"
}

Update-NewAppEnv $detectedUrl
Write-Host "Cloudflare Tunnel active (PID $($proc.Id)): $detectedUrl -> http://127.0.0.1:$Port"
Write-Host "Updated $envPath and $urlFile"

# =============================================================================
# Monitor Platform - Windows local build & run helper
#   usage: .\build.ps1 [-SkipTests] [-Run]
# Requires: JDK 21, Maven 3.9+, Node 20+, MySQL 8.0
# =============================================================================
param(
    [switch]$SkipTests,
    [switch]$Run
)

$ErrorActionPreference = 'Stop'
$code = Split-Path -Parent (Split-Path -Parent $PSCommandPath)
$env:JAVA_HOME = 'D:\Programs\Java\jdk-21'
$mvn = 'D:\Programs\apache-maven-3.6.3\bin\mvn.cmd'

function Step($msg) { Write-Host "[build] $msg" -ForegroundColor Cyan }

Step 'packaging backend'
$mvnArgs = @('-B', '-q', '-DskipTests', 'clean', 'package')
if (-not $SkipTests) { $mvnArgs = @('-B', '-q', 'clean', 'package') }
& $mvn @mvnArgs -f (Join-Path $code 'pom.xml')
if ($LASTEXITCODE -ne 0) { throw 'maven build failed' }

Step 'building frontend'
Push-Location (Join-Path $code 'web')
try {
    if (-not (Test-Path 'node_modules')) { npm install --no-audit --no-fund }
    npm run build
    if ($LASTEXITCODE -ne 0) { throw 'npm build failed' }
} finally { Pop-Location }

Step 'building agent'
Push-Location (Join-Path $code 'agent')
try {
    $env:CGO_ENABLED = '0'
    go build -trimpath -ldflags '-s -w' -o monitor-agent.exe .
} finally { Pop-Location }

$jar = Join-Path $code 'monitor-bootstrap\target\monitor-bootstrap-1.0.0.jar'
Write-Host "[build] artifacts:" -ForegroundColor Green
Write-Host "  $jar"
Write-Host "  $(Join-Path $code 'web\dist')"
Write-Host "  $(Join-Path $code 'agent\monitor-agent.exe')"

if ($Run) {
    Step 'starting backend on http://127.0.0.1:18080/monitor'
    & $env:JAVA_HOME\bin\java -jar $jar --spring.profiles.active=dev
}
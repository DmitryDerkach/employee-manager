# 2026: the project in one command (Windows PowerShell 5.1+ / PowerShell 7) - the same steps as CI.
#
#   .\run.ps1           build the WAR, start PostgreSQL + Tomcat in Docker, show the API (the app keeps running)
#   .\run.ps1 test      backend unit tests + all aqa-framework tests (API, UI headless, WireMock) on Docker
#   .\run.ps1 api       only the API tests        .\run.ps1 ui     only the UI tests (headless Chrome)
#   .\run.ps1 unit      only the backend unit tests (no Docker)
#   .\run.ps1 stop      stop the containers and delete the data
#
# Needs: JDK 8+ (the code is Java 8) and Docker; Chrome for the UI tests. Maven: mvnw.cmd downloads it.
# Busy ports: $env:APP_PORT = "8090"; $env:DB_PORT = "5433"; .\run.ps1   (defaults 8080 / 5432)
param([string]$Mode = "up")

if (-not $env:APP_PORT) { $env:APP_PORT = "8080" }
if (-not $env:DB_PORT) { $env:DB_PORT = "5432" }
$baseUrl = "http://localhost:$($env:APP_PORT)"

function Invoke-Step([string]$what, [scriptblock]$block) {
    if ($what) { Write-Host ">>> $what" }
    & $block
    if ($LASTEXITCODE -ne 0) { throw ("failed (exit code $LASTEXITCODE)" + $(if ($what) { ": $what" } else { "" })) }
}

function Start-App {
    Invoke-Step "build: mvn package (backend-app/target/employee-app.war)" { & .\mvnw.cmd -q -B package -pl backend-app -am "-DskipTests" }
    Invoke-Step "docker compose up --build: PostgreSQL :$($env:DB_PORT), Tomcat :$($env:APP_PORT)" { docker compose up -d --build --wait | Out-Null }
}

function Invoke-Aqa([string[]]$extra) {
    Invoke-Step "aqa-framework on $baseUrl" { & .\mvnw.cmd -B test -pl aqa-framework "-Dbase.url=$baseUrl" "-Dselenide.headless=true" @extra }
}

function Show-Request([string]$title, [string]$method, [string]$url, [string]$body) {
    Write-Host ""
    Write-Host "### $title"
    try {
        $params = @{ Uri = $url; Method = $method; UseBasicParsing = $true }
        if ($body) { $params.Body = $body; $params.ContentType = "application/json" }
        $r = Invoke-WebRequest @params
        Write-Host $r.Content; Write-Host "[HTTP $($r.StatusCode)]"
    }
    catch {
        $resp = $_.Exception.Response
        $text = (New-Object System.IO.StreamReader($resp.GetResponseStream())).ReadToEnd()
        Write-Host $text; Write-Host "[HTTP $([int]$resp.StatusCode)]"
    }
}

function Show-Usage {
    Get-Content $PSCommandPath -TotalCount 10 | Select-Object -Skip 1 | ForEach-Object { $_ -replace '^# ?', '' }
}

Push-Location $PSScriptRoot
try {
    switch ($Mode) {
        "up" {
            Start-App
            $stamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
            Show-Request "POST $baseUrl/employees" "POST" "$baseUrl/employees" "{`"firstName`":`"Demo`",`"lastName`":`"User`",`"email`":`"demo_$stamp@example.com`",`"department`":`"QA`",`"salary`":1500}"
            Show-Request "POST without email (400)" "POST" "$baseUrl/employees" '{"firstName":"A","lastName":"B"}'
            Show-Request "GET $baseUrl/employees/999999 (404)" "GET" "$baseUrl/employees/999999" $null
            Write-Host ""
            Write-Host ">>> running: $baseUrl/  (UI)   $baseUrl/swagger-ui.html  (Swagger)   stop: .\run.ps1 stop"
        }
        "test" {
            Invoke-Step "backend unit tests" { & .\mvnw.cmd -B clean test -pl backend-app }
            Start-App
            Invoke-Aqa @()
        }
        "api" { Start-App; Invoke-Aqa @("-Dtest=EmployeeApiTest") }
        "ui" { Start-App; Invoke-Aqa @("-Dtest=EmployeeUiTest") }
        "unit" { Invoke-Step "backend unit tests" { & .\mvnw.cmd -B test -pl backend-app } }
        "stop" { Invoke-Step "" { docker compose down -v } }
        { $_ -in "help", "-h", "--help" } { Show-Usage }
        default {
            Write-Host "Unknown mode '$Mode'." -ForegroundColor Red
            Show-Usage
            exit 1
        }
    }
    exit 0
}
catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    exit 1
}
finally {
    Pop-Location
}

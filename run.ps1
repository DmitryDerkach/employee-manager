# 2026: the project in one command (Windows PowerShell 5.1+ / PowerShell 7) - the same steps as CI.
#
#   .\run.ps1           build and start the CRM (PostgreSQL + Tomcat in Docker): http://localhost:8080/
#   .\run.ps1 demo      start + three example API requests (201, 400, 404) - adds a "Demo" contact
#   .\run.ps1 stop      stop the containers, the contacts stay     .\run.ps1 reset   delete all the contacts
#   .\run.ps1 backup    dump the database to backups\      .\run.ps1 restore <file>   load such a dump back
#   .\run.ps1 test      backend unit tests + all aqa-framework tests on a separate test copy (8084 / 5441)
#   .\run.ps1 api       only the API tests        .\run.ps1 ui     only the UI tests (headless Chrome)
#   .\run.ps1 unit      only the backend unit tests (no Docker)
#
# Needs: JDK 8+ (the code is Java 8) and Docker; Chrome for the UI tests. Maven: mvnw.cmd downloads it.
# Busy ports: $env:APP_PORT = "8090"; $env:DB_PORT = "5433"; .\run.ps1   (defaults 8080 / 5440)
param([string]$Mode = "up", [string]$Arg = "")

# $env: changes the variables of the whole PowerShell window - the test copy puts the user's values back at the end
$savedEnv = @{ APP_PORT = $env:APP_PORT; DB_PORT = $env:DB_PORT; COMPOSE_PROJECT_NAME = $env:COMPOSE_PROJECT_NAME }
if (-not $env:APP_PORT) { $env:APP_PORT = "8080" }
if (-not $env:DB_PORT) { $env:DB_PORT = "5440" }
$script:baseUrl = "http://localhost:$($env:APP_PORT)"
$script:testStack = $false

function Invoke-Step([string]$what, [scriptblock]$block) {
    if ($what) { Write-Host ">>> $what" }
    & $block
    if ($LASTEXITCODE -ne 0) { throw ("failed (exit code $LASTEXITCODE)" + $(if ($what) { ": $what" } else { "" })) }
}

function Start-App {
    Invoke-Step "build: mvn package (backend-app/target/employee-app.war)" { & .\mvnw.cmd -q -B package -pl backend-app -am "-DskipTests" }
    Invoke-Step "docker compose up --build: PostgreSQL :$($env:DB_PORT), Tomcat :$($env:APP_PORT)" { docker compose up -d --build --wait | Out-Null }
}

# 2026 (CRM): the tests write contacts - they run against their own copy of the stack (another compose project,
# other ports, a fresh database), so the real contacts are never touched; the copy is removed at the end.
function Start-TestStack {
    $env:COMPOSE_PROJECT_NAME = "personal-crm-test"
    $env:APP_PORT = $(if ($env:TEST_APP_PORT) { $env:TEST_APP_PORT } else { "8084" })
    $env:DB_PORT = $(if ($env:TEST_DB_PORT) { $env:TEST_DB_PORT } else { "5441" })
    $script:baseUrl = "http://localhost:$($env:APP_PORT)"
    $script:testStack = $true
    docker compose down -v 2>$null | Out-Null
    Start-App
}

function Invoke-Aqa([string[]]$extra) {
    Invoke-Step "aqa-framework on $script:baseUrl" { & .\mvnw.cmd -B test -pl aqa-framework "-Dbase.url=$script:baseUrl" "-Dselenide.headless=true" @extra }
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

function Show-Running {
    Write-Host ""
    Write-Host ">>> running: $script:baseUrl/  (CRM)   $script:baseUrl/swagger-ui.html  (Swagger)   stop: .\run.ps1 stop"
}

function Show-Usage {
    Get-Content $PSCommandPath -TotalCount 12 | Select-Object -Skip 1 | ForEach-Object { $_ -replace '^# ?', '' }
}

$origDir = (Get-Location).Path
Push-Location $PSScriptRoot
try {
    switch ($Mode) {
        "up" {
            Start-App
            $contacts = Invoke-RestMethod -Uri "$script:baseUrl/contacts" -UseBasicParsing
            Write-Host ">>> $(@($contacts).Count) contact(s) in the database"
            Show-Running
        }
        "demo" {
            Start-App
            Show-Request "POST $script:baseUrl/contacts" "POST" "$script:baseUrl/contacts" '{"firstName":"Demo","lastName":"Contact","phone":"+1 555 0100","organization":"Example Inc","tags":["demo"]}'
            Show-Request "POST without a first name (400)" "POST" "$script:baseUrl/contacts" '{"lastName":"B"}'
            Show-Request "GET $script:baseUrl/contacts/999999 (404)" "GET" "$script:baseUrl/contacts/999999" $null
            Show-Running
        }
        "test" {
            Invoke-Step "backend unit tests" { & .\mvnw.cmd -B clean test -pl backend-app }
            Start-TestStack
            Invoke-Aqa @()
        }
        "api" { Start-TestStack; Invoke-Aqa @("-Dtest=ContactApiTest") }
        "ui" { Start-TestStack; Invoke-Aqa @("-Dtest=ContactUiTest") }
        "unit" { Invoke-Step "backend unit tests" { & .\mvnw.cmd -B test -pl backend-app } }
        "stop" { Invoke-Step "" { docker compose down } }
        "reset" {
            if ($Arg -ne "--yes") {
                $answer = Read-Host "Delete ALL the contacts (the database volume)? Type 'yes'"
                if ($answer -ne "yes") { Write-Host "Cancelled."; exit 1 }
            }
            Invoke-Step "" { docker compose down -v }
            Write-Host ">>> the database is deleted; .\run.ps1 starts with an empty one"
        }
        "backup" {
            New-Item -ItemType Directory -Force backups | Out-Null
            $file = "backups\crm-$(Get-Date -Format 'yyyy-MM-dd_HHmmss').sql"
            Invoke-Step "" { docker compose up -d --wait db | Out-Null }
            # cmd /c: PowerShell 5.1 would re-encode the dump (UTF-16) with ">"; cmd keeps the bytes as they are
            Invoke-Step "" { cmd /c "docker compose exec -T db pg_dump -U postgres -d crm --clean --if-exists > `"$file`"" }
            Write-Host ">>> saved $file ($((Get-Item $file).Length) bytes)"
        }
        "restore" {
            $file = $Arg
            if ($file -and -not [System.IO.Path]::IsPathRooted($file)) { $file = Join-Path $origDir $file }
            if (-not $Arg -or -not (Test-Path $file)) { Write-Host "usage: .\run.ps1 restore backups\crm-<date>.sql" -ForegroundColor Red; exit 1 }
            Invoke-Step "" { docker compose up -d --wait db | Out-Null }
            Invoke-Step "" { cmd /c "docker compose exec -T db psql -q -U postgres -d crm -v ON_ERROR_STOP=1 < `"$file`" > NUL" }
            Write-Host ">>> restored from $Arg"
        }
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
    if ($script:testStack) {
        Write-Host ">>> removing the test copy"
        docker compose down -v 2>$null | Out-Null
        foreach ($name in $savedEnv.Keys) {
            if ($null -eq $savedEnv[$name]) { Remove-Item "Env:$name" -ErrorAction SilentlyContinue }
            else { Set-Item "Env:$name" $savedEnv[$name] }
        }
    }
    Pop-Location
}

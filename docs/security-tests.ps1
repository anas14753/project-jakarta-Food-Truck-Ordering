#requires -Version 5.1
<#
Step 10b security tests for the local Food Truck app.

- Uses curl.exe only for HTTP requests.
- Target is hard-coded to http://localhost:8080/foodtruck (localhost only).
- Covers the 8 checklist items from AGENTS.md Step 10b:
  authentication bypass, IDOR on pickup numbers, XSS on customer name,
  CSRF without token, session fixation, stack trace probes, basic SQL injection
  probes, and login brute force with lockout after 5 wrong passwords.
- Prints PASS/FAIL for each check with HTTP status and reason, and writes
  everything to docs/security-results.txt next to this script.

Run from the repository root:
  powershell -NoProfile -ExecutionPolicy Bypass -File .\docs\security-tests.ps1

Do not run this script against any host other than localhost:8080/foodtruck.
#>

$ErrorActionPreference = "Stop"

$BaseUrl = "http://localhost:8080/foodtruck"
$ResultsPath = Join-Path $PSScriptRoot "security-results.txt"
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$TempRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("foodtruck-security-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $TempRoot -Force | Out-Null
[System.IO.File]::WriteAllText($ResultsPath, "", $Utf8NoBom)

$script:RequestCounter = 0
$script:PayloadCounter = 0
$script:PassCount = 0
$script:FailCount = 0

function Write-ResultLine {
    param([string]$Line)
    Write-Host $Line
    [System.IO.File]::AppendAllText($ResultsPath, $Line + [Environment]::NewLine, $Utf8NoBom)
}

function Write-Section {
    param([string]$Title)
    Write-ResultLine ""
    Write-ResultLine ("=== " + $Title + " ===")
}

function Add-Check {
    param(
        [string]$Id,
        [string]$Name,
        [string]$HttpStatus,
        [bool]$Passed,
        [string]$Reason
    )
    if ($Passed) {
        $script:PassCount++
        $label = "PASS"
    } else {
        $script:FailCount++
        $label = "FAIL"
    }
    Write-ResultLine ("{0} {1} {2} | HTTP {3} | {4}" -f $label, $Id, $Name, $HttpStatus, $Reason)
}

function Shorten {
    param([string]$Text, [int]$Max = 110)
    if ($null -eq $Text) { return "" }
    $oneLine = ($Text -replace "\s+", " ").Trim()
    if ($oneLine.Length -le $Max) { return $oneLine }
    return $oneLine.Substring(0, $Max) + "..."
}

function New-PayloadFile {
    param([string]$Json)
    $script:PayloadCounter++
    $path = Join-Path $TempRoot ("payload-{0}.json" -f $script:PayloadCounter)
    [System.IO.File]::WriteAllText($path, $Json, $Utf8NoBom)
    return $path
}

function Invoke-Http {
    param([string[]]$CurlArgs)
    $script:RequestCounter++
    $prefix = Join-Path $TempRoot ("http-{0}" -f $script:RequestCounter)
    $headerFile = "$prefix.headers"
    $bodyFile = "$prefix.body"
    $commonArgs = @("-q", "-sS", "--max-time", "20", "--noproxy", "*", "--globoff", "-D", $headerFile, "-o", $bodyFile)
    $allArgs = $commonArgs + $CurlArgs
    & curl.exe @allArgs 2>$null | Out-Null
    $exitCode = $LASTEXITCODE
    $headers = if (Test-Path -LiteralPath $headerFile) { [System.IO.File]::ReadAllText($headerFile, $Utf8NoBom) } else { "" }
    $body = if (Test-Path -LiteralPath $bodyFile) { [System.IO.File]::ReadAllText($bodyFile, $Utf8NoBom) } else { "" }
    $status = 0
    $statusMatches = [regex]::Matches($headers, '(?m)^HTTP/\S+\s+(\d{3})')
    if ($statusMatches.Count -gt 0) {
        $status = [int]$statusMatches[$statusMatches.Count - 1].Groups[1].Value
    }
    return [pscustomobject]@{
        Status = $status
        Headers = $headers
        Body = $body
        ExitCode = $exitCode
    }
}

function Get-CsrfToken {
    param([string]$Html)
    $match = [regex]::Match($Html, 'name="csrfToken"\s+value="([^"]*)"')
    if ($match.Success) {
        return [System.Net.WebUtility]::HtmlDecode($match.Groups[1].Value)
    }
    return $null
}

function Get-LocationHeader {
    param([string]$Headers)
    $match = [regex]::Match($Headers, '(?im)^Location:[ \t]*([^\r\n]+)')
    if ($match.Success) {
        return $match.Groups[1].Value.Trim()
    }
    return $null
}

function Get-JsessionFromHeaders {
    param([string]$Headers)
    $matches = [regex]::Matches($Headers, '(?im)^Set-Cookie:\s*JSESSIONID=([^;\r\n]+)')
    if ($matches.Count -gt 0) {
        return $matches[$matches.Count - 1].Groups[1].Value.Trim()
    }
    return $null
}

function Connect-Staff {
    param([string]$Username, [string]$Password, [string]$JarPath)
    Remove-Item -LiteralPath $JarPath -Force -ErrorAction SilentlyContinue
    $loginUrl = $BaseUrl + "/login"
    $page = Invoke-Http -CurlArgs @("-X", "GET", "-c", $JarPath, $loginUrl)
    $csrf = Get-CsrfToken $page.Body
    if (-not $csrf) { return $false }
    $response = Invoke-Http -CurlArgs @(
        "-X", "POST", "-b", $JarPath, "-c", $JarPath, $loginUrl,
        "--data-urlencode", "username=$Username",
        "--data-urlencode", "password=$Password",
        "--data-urlencode", "csrfToken=$csrf"
    )
    if ($response.Status -eq 302) {
        $location = Get-LocationHeader $response.Headers
        if ($location -and $location.Contains("/kitchen")) { return $true }
    }
    return $false
}

function Find-Leak {
    param([string]$Headers, [string]$Body)
    $combined = $Headers + "`n" + $Body
    $patterns = @(
        '(?i)java\.lang\.',
        '(?i)com\.foodtruck\.',
        '(?i)org\.hibernate',
        '(?i)org\.h2\.',
        '(?i)jakarta\.(persistence|servlet|ws|validation)',
        '(?i)SQLException',
        '(?i)JdbcSQL',
        '(?i)SQLGrammarException',
        '(?i)Syntax error in SQL',
        '(?i)stack\s*trace',
        '(?i)\bat\s+[A-Za-z_$][A-Za-z0-9_$]*\.[A-Za-z_$][A-Za-z0-9_$]*\.[A-Za-z_$][A-Za-z0-9_$]*\(',
        '(?i)C:\\wildfly',
        '(?i)WFLYSRV',
        '(?i)WildFly\s+\d',
        '(?i)Undertow\s+\d',
        '(?i)\bException\b'
    )
    foreach ($pattern in $patterns) {
        $match = [regex]::Match($combined, $pattern)
        if ($match.Success) { return $match.Value }
    }
    return $null
}

$exitAfterCleanup = $false
try {
    Write-ResultLine "Food Truck Step 10b security tests"
    Write-ResultLine ("Target: {0} (localhost only)" -f $BaseUrl)
    Write-ResultLine ("Started: {0}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"))

    $preflight = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/menu"))
    Write-ResultLine ("INFO preflight GET /menu | HTTP {0}" -f $preflight.Status)
    if ($preflight.Status -ne 200) {
        Write-ResultLine "Server is not reachable at localhost:8080/foodtruck/menu; aborting."
        $exitAfterCleanup = $true
    }

    if (-not $exitAfterCleanup) {
        $chefJar = Join-Path $TempRoot "chef.cookies"
        $adminJar = Join-Path $TempRoot "admin.cookies"
        $chefLoginOk = Connect-Staff "chef" "kitchen123" $chefJar
        $adminLoginOk = Connect-Staff "admin" "admin123" $adminJar
        Write-ResultLine ("INFO login chef={0} admin={1}" -f $chefLoginOk, $adminLoginOk)

        # 1. Authentication bypass
        Write-Section "Authentication bypass"
        $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/kitchen"))
        $loc = Get-LocationHeader $r.Headers
        $reason = if ($loc) { "Location: $loc" } else { "Expected 302 redirect to /login" }
        Add-Check "AUTH-01" "Anonymous GET /kitchen" ([string]$r.Status) ($r.Status -eq 302 -and $loc -and $loc.Contains("/login")) $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/admin"))
        $loc = Get-LocationHeader $r.Headers
        $reason = if ($loc) { "Location: $loc" } else { "Expected 302 redirect to /login" }
        Add-Check "AUTH-02" "Anonymous GET /admin" ([string]$r.Status) ($r.Status -eq 302 -and $loc -and $loc.Contains("/login")) $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-H", "Accept: application/json", ($BaseUrl + "/api/kitchen/queue"))
        $ok = ($r.Status -eq 401 -and $r.Body -match '"error"')
        $reason = if ($ok) { "401 JSON auth error" } else { "Expected 401 JSON error: " + (Shorten $r.Body 80) }
        Add-Check "AUTH-03" "Anonymous GET /api/kitchen/queue" ([string]$r.Status) $ok $reason

        $patchProbePayload = New-PayloadFile '{"status":"READY","version":0}'
        $r = Invoke-Http -CurlArgs @(
            "-X", "PATCH", "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$patchProbePayload", ($BaseUrl + "/api/orders/1/status")
        )
        $ok = ($r.Status -eq 401)
        $reason = if ($ok) { "401 before any status change" } else { "Expected 401 for anonymous PATCH" }
        Add-Check "AUTH-04" "Anonymous PATCH /api/orders/1/status" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/WEB-INF/views/kitchen.jsp"))
        $ok = ($r.Status -eq 404)
        $reason = if ($ok) { "Protected JSP not directly accessible" } else { "Expected 404 for direct /WEB-INF JSP" }
        Add-Check "AUTH-05" "Direct /WEB-INF/views/kitchen.jsp" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $chefJar, ($BaseUrl + "/admin"))
        $ok = ($r.Status -eq 403)
        $reason = if ($ok) { "KITCHEN forbidden from /admin" } else { "Expected 403 for KITCHEN on /admin" }
        Add-Check "AUTH-06" "KITCHEN GET /admin" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $chefJar, "-H", "Accept: application/json", ($BaseUrl + "/api/kitchen/queue"))
        $ok = ($r.Status -eq 200)
        $reason = if ($ok) { "KITCHEN can read queue" } else { "Expected 200 for KITCHEN queue" }
        Add-Check "AUTH-07" "KITCHEN GET /api/kitchen/queue" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $adminJar, "-H", "Accept: application/json", ($BaseUrl + "/api/kitchen/queue"))
        $ok = ($r.Status -eq 403 -and $r.Body -match '"error"')
        $reason = if ($ok) { "ADMIN forbidden from KITCHEN-only API" } else { "Expected 403 JSON for ADMIN queue: " + (Shorten $r.Body 70) }
        Add-Check "AUTH-08" "ADMIN GET /api/kitchen/queue" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @(
            "-X", "PATCH", "-b", $adminJar, "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$patchProbePayload", ($BaseUrl + "/api/orders/1/status")
        )
        $ok = ($r.Status -eq 403)
        $reason = if ($ok) { "ADMIN forbidden from status PATCH" } else { "Expected 403 for ADMIN PATCH" }
        Add-Check "AUTH-09" "ADMIN PATCH /api/orders/1/status" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $adminJar, ($BaseUrl + "/admin"))
        $ok = ($r.Status -eq 200)
        $reason = if ($ok) { "ADMIN can open /admin" } else { "Expected 200 for ADMIN /admin" }
        Add-Check "AUTH-10" "ADMIN GET /admin" ([string]$r.Status) $ok $reason

        # 2. IDOR on pickup numbers
        Write-Section "IDOR on pickup numbers"
        $idorPayload = New-PayloadFile '{"customerName":"Security IDOR Probe","items":[{"itemId":1,"quantity":1}]}'
        $create = Invoke-Http -CurlArgs @(
            "-X", "POST", "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$idorPayload", ($BaseUrl + "/api/orders")
        )
        Write-ResultLine ("INFO create IDOR probe order | HTTP {0}" -f $create.Status)
        $idorOrder = $null
        try { $idorOrder = $create.Body | ConvertFrom-Json } catch { $idorOrder = $null }
        $pickup = if ($idorOrder) { [string]$idorOrder.pickupNumber } else { "" }
        $idorOrderId = if ($idorOrder) { [string]$idorOrder.id } else { "1" }
        Write-ResultLine ("INFO IDOR probe order pickup={0} id={1}" -f $pickup, $idorOrderId)

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-H", "Accept: application/json", ($BaseUrl + "/api/orders/P-999999"))
        $ok = ($r.Status -eq 404 -and $r.Body -match '"error"')
        $reason = if ($ok) { "Unknown pickup returns 404 JSON" } else { "Expected 404 JSON for unknown pickup" }
        Add-Check "IDOR-01" "Unknown pickup number" ([string]$r.Status) $ok $reason

        if ($pickup) {
            $lookup = Invoke-Http -CurlArgs @("-X", "GET", "-H", "Accept: application/json", ($BaseUrl + "/api/orders/$pickup"))
            $lookupJson = $null
            try { $lookupJson = $lookup.Body | ConvertFrom-Json } catch { $lookupJson = $null }
            $forbiddenField = $false
            if ($lookup.Body -match '(?i)"(password|passwordHash|session|role)"') { $forbiddenField = $true }
            $ok = ($lookup.Status -eq 200 -and -not $forbiddenField -and $lookupJson -ne $null)
            $reason = if ($ok) { "Public lookup returns order DTO without password/session fields" } else { "Unexpected lookup response or secret field" }
            Add-Check "IDOR-02" "Public pickup lookup exposes no secrets" ([string]$lookup.Status) $ok $reason

            $fieldNames = @()
            if ($lookupJson) { $fieldNames = @($lookupJson.PSObject.Properties.Name) }
            $hasCustomerName = ($fieldNames -contains "customerName")
            $hasInternalId = ($fieldNames -contains "id")
            $strictFail = ($lookup.Status -eq 200 -and ($hasCustomerName -or $hasInternalId))
            if ($strictFail) {
                $exposed = @()
                if ($hasCustomerName) { $exposed += "customerName" }
                if ($hasInternalId) { $exposed += "id" }
                $reason = "Unauthenticated sequential pickup lookup exposes " + ($exposed -join "/") + " (strict IDOR/privacy risk)"
            } else {
                $reason = "No extra customer identifier exposed by unauthenticated lookup"
            }
            Add-Check "IDOR-03" "Sequential pickup lookup does not expose customer data" ([string]$lookup.Status) (-not $strictFail) $reason
        } else {
            Add-Check "IDOR-02" "Public pickup lookup exposes no secrets" ([string]$create.Status) $false "Could not create IDOR probe order"
            Add-Check "IDOR-03" "Sequential pickup lookup does not expose customer data" ([string]$create.Status) $false "Could not create IDOR probe order"
        }

        $idorCancelPayload = New-PayloadFile '{"status":"CANCELLED","version":0}'
        $r = Invoke-Http -CurlArgs @(
            "-X", "PATCH", "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$idorCancelPayload", ($BaseUrl + "/api/orders/$idorOrderId/status")
        )
        $ok = ($r.Status -eq 401)
        $reason = if ($ok) { "Known order id still requires KITCHEN auth" } else { "Expected 401 for unauthenticated status PATCH" }
        Add-Check "IDOR-04" "Unauthenticated PATCH using known order id" ([string]$r.Status) $ok $reason

        # 3. XSS probe on customer name
        Write-Section "XSS probe on customer name"
        $xssName = '<script>alert(1)</script>'
        $xssEscaped = '&lt;script&gt;alert(1)&lt;/script&gt;'
        $xssPayload = New-PayloadFile '{"customerName":"<script>alert(1)</script>","items":[{"itemId":1,"quantity":1}]}'
        $xssCreate = Invoke-Http -CurlArgs @(
            "-X", "POST", "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$xssPayload", ($BaseUrl + "/api/orders")
        )
        Write-ResultLine ("INFO create XSS probe order | HTTP {0}" -f $xssCreate.Status)
        $xssOrder = $null
        try { $xssOrder = $xssCreate.Body | ConvertFrom-Json } catch { $xssOrder = $null }
        $xssPickup = if ($xssOrder) { [string]$xssOrder.pickupNumber } else { "" }
        $xssOrderId = if ($xssOrder) { [string]$xssOrder.id } else { "1" }
        Write-ResultLine ("INFO XSS probe order pickup={0} id={1}" -f $xssPickup, $xssOrderId)

        if ($xssPickup) {
            $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $chefJar, ($BaseUrl + "/kitchen"))
            $hasRaw = $r.Body.Contains($xssName)
            $hasEscaped = $r.Body.Contains($xssEscaped)
            $ok = ($r.Status -eq 200 -and -not $hasRaw -and $hasEscaped)
            $reason = if ($ok) { "Customer name escaped on kitchen page" } elseif ($hasRaw) { "Raw script payload rendered on kitchen page" } else { "Escaped probe not found on kitchen page" }
            Add-Check "XSS-01" "Stored customer name on /kitchen" ([string]$r.Status) $ok $reason

            $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/orders/status?number=$xssPickup"))
            $hasRaw = $r.Body.Contains($xssName)
            $ok = ($r.Status -eq 200 -and -not $hasRaw)
            $reason = if ($ok) { "Public status page omits customer name; no raw XSS payload" } elseif ($hasRaw) { "Raw script payload rendered on status page" } else { "Expected 200 public status page without raw payload" }
            Add-Check "XSS-02" "Stored customer name on /orders/status" ([string]$r.Status) $ok $reason

            $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/orders/confirmation?number=$xssPickup"))
            $hasRaw = $r.Body.Contains($xssName)
            $ok = ($r.Status -eq 200 -and -not $hasRaw)
            $reason = if ($ok) { "Public confirmation page omits customer name; no raw XSS payload" } elseif ($hasRaw) { "Raw script payload rendered on confirmation page" } else { "Expected 200 public confirmation page without raw payload" }
            Add-Check "XSS-03" "Stored customer name on /orders/confirmation" ([string]$r.Status) $ok $reason
        } else {
            Add-Check "XSS-01" "Stored customer name on /kitchen" ([string]$xssCreate.Status) $false "Could not create XSS probe order"
            Add-Check "XSS-02" "Stored customer name on /orders/status" ([string]$xssCreate.Status) $false "Could not create XSS probe order"
            Add-Check "XSS-03" "Stored customer name on /orders/confirmation" ([string]$xssCreate.Status) $false "Could not create XSS probe order"
        }

        # 4. CSRF without token
        Write-Section "CSRF without token"
        $guestJar = Join-Path $TempRoot "guest-csrf.cookies"
        Remove-Item -LiteralPath $guestJar -Force -ErrorAction SilentlyContinue
        $r = Invoke-Http -CurlArgs @(
            "-X", "POST", "-c", $guestJar, ($BaseUrl + "/cart"),
            "--data-urlencode", "action=add", "--data-urlencode", "itemId=1", "--data-urlencode", "quantity=1"
        )
        $ok = ($r.Status -eq 403)
        $reason = if ($ok) { "POST /cart rejected without csrfToken" } else { "POST /cart accepted without csrfToken (expected 403)" }
        Add-Check "CSRF-01" "POST /cart without csrfToken" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @(
            "-X", "POST", "-b", $guestJar, "-c", $guestJar, ($BaseUrl + "/orders"),
            "--data-urlencode", "customerName=CSRF Probe"
        )
        $ok = ($r.Status -eq 403)
        $loc = Get-LocationHeader $r.Headers
        $reason = if ($ok) { "POST /orders rejected without csrfToken" } elseif ($loc -and $loc.Contains("/orders/confirmation")) { "Checkout accepted without csrfToken and created order" } else { "POST /orders accepted without csrfToken (expected 403)" }
        Add-Check "CSRF-02" "POST /orders without csrfToken" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @(
            "-X", "POST", "-b", $chefJar, ($BaseUrl + "/kitchen"),
            "--data-urlencode", "orderId=$idorOrderId", "--data-urlencode", "targetStatus=CANCELLED", "--data-urlencode", "version=0"
        )
        $ok = ($r.Status -eq 403)
        $reason = if ($ok) { "POST /kitchen rejected without csrfToken" } else { "POST /kitchen accepted without csrfToken (expected 403)" }
        Add-Check "CSRF-03" "POST /kitchen without csrfToken" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @(
            "-X", "POST", "-b", $adminJar, ($BaseUrl + "/admin/items/availability"),
            "--data-urlencode", "itemId=1", "--data-urlencode", "available=true"
        )
        $ok = ($r.Status -eq 403)
        $reason = if ($ok) { "Admin POST rejected without csrfToken" } else { "Admin POST accepted without csrfToken (expected 403)" }
        Add-Check "CSRF-04" "POST /admin/items/availability without csrfToken" ([string]$r.Status) $ok $reason

        $logoutJar = Join-Path $TempRoot "logout-csrf.cookies"
        $logoutLoginOk = Connect-Staff "chef" "kitchen123" $logoutJar
        if ($logoutLoginOk) {
            $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $logoutJar, ($BaseUrl + "/logout"))
            $ok = ($r.Status -eq 403 -or $r.Status -eq 405)
            $loc = Get-LocationHeader $r.Headers
            $reason = if ($ok) { "GET /logout rejected; token/POST required" } elseif ($r.Status -eq 302 -and $loc -and $loc.Contains("loggedOut")) { "GET /logout logged the user out (state-changing GET)" } else { "GET /logout should not succeed" }
            Add-Check "CSRF-05" "GET /logout without token" ([string]$r.Status) $ok $reason
        } else {
            Add-Check "CSRF-05" "GET /logout without token" "0" $false "Could not create disposable session for logout check"
        }

        # 5. Session fixation
        Write-Section "Session fixation"
        $fixJar = Join-Path $TempRoot "fixation.cookies"
        Remove-Item -LiteralPath $fixJar -Force -ErrorAction SilentlyContinue
        $fixPage = Invoke-Http -CurlArgs @("-X", "GET", "-c", $fixJar, ($BaseUrl + "/login"))
        $fixCsrf = Get-CsrfToken $fixPage.Body
        $oldSession = Get-JsessionFromHeaders $fixPage.Headers
        if ($fixCsrf) {
            $fixLogin = Invoke-Http -CurlArgs @(
                "-X", "POST", "-b", $fixJar, "-c", $fixJar, ($BaseUrl + "/login"),
                "--data-urlencode", "username=chef", "--data-urlencode", "password=kitchen123",
                "--data-urlencode", "csrfToken=$fixCsrf"
            )
            $newSession = Get-JsessionFromHeaders $fixLogin.Headers
            $ok = ($fixLogin.Status -eq 302 -and $oldSession -and $newSession -and ($oldSession -ne $newSession))
            if ($ok) {
                $reason = "New JSESSIONID issued after login"
            } elseif (-not $oldSession -or -not $newSession) {
                $reason = "Could not read pre/post login JSESSIONID"
            } else {
                $reason = "JSESSIONID unchanged after login"
            }
            Add-Check "FIX-01" "Login issues a new session ID" ([string]$fixLogin.Status) $ok $reason

            if ($oldSession) {
                $r = Invoke-Http -CurlArgs @(
                    "-X", "GET", "-H", "Cookie: JSESSIONID=$oldSession", ($BaseUrl + "/kitchen")
                )
                $loc = Get-LocationHeader $r.Headers
                $oldRejected = ($r.Status -eq 302 -and $loc -and $loc.Contains("/login")) -or $r.Status -eq 401 -or $r.Status -eq 403
                $reason = if ($oldRejected) { "Pre-login session ID rejected" } else { "Pre-login session ID still accepted (HTTP $($r.Status))" }
                Add-Check "FIX-02" "Old JSESSIONID rejected after login" ([string]$r.Status) $oldRejected $reason
            } else {
                Add-Check "FIX-02" "Old JSESSIONID rejected after login" "0" $false "No pre-login session ID captured"
            }

            $r = Invoke-Http -CurlArgs @("-X", "GET", "-b", $fixJar, ($BaseUrl + "/kitchen"))
            $ok = ($r.Status -eq 200)
            $reason = if ($ok) { "New session reaches /kitchen" } else { "New session could not open /kitchen" }
            Add-Check "FIX-03" "New JSESSIONID accepted for /kitchen" ([string]$r.Status) $ok $reason
        } else {
            Add-Check "FIX-01" "Login issues a new session ID" ([string]$fixPage.Status) $false "Could not read /login csrfToken"
            Add-Check "FIX-02" "Old JSESSIONID rejected after login" "0" $false "Login CSRF token missing"
            Add-Check "FIX-03" "New JSESSIONID accepted for /kitchen" "0" $false "Login CSRF token missing"
        }

        # 6. Stack trace probes
        Write-Section "Stack trace probes"
        $tag = [Guid]::NewGuid().ToString("N").Substring(0, 8)

        $r = Invoke-Http -CurlArgs @("-X", "GET", ($BaseUrl + "/does-not-exist-$tag"))
        $leak = Find-Leak $r.Headers $r.Body
        $ok = ($r.Status -eq 404 -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($ok) { "Clean 404 with no stack trace" } else { "Expected 404 error page" }
        Add-Check "ERR-01" "Unknown page 404" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-H", "Accept: application/json", ($BaseUrl + "/api/does-not-exist-$tag"))
        $leak = Find-Leak $r.Headers $r.Body
        $ok = ($r.Status -eq 404 -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($ok) { "Clean API 404 with no stack trace" } else { "Expected 404 for unknown API path" }
        Add-Check "ERR-02" "Unknown API path 404" ([string]$r.Status) $ok $reason

        $brokenJson = New-PayloadFile '{"items":[' 
        $r = Invoke-Http -CurlArgs @(
            "-X", "POST", "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$brokenJson", ($BaseUrl + "/api/orders")
        )
        $leak = Find-Leak $r.Headers $r.Body
        $isJsonError = ($r.Body -match '^\s*\{\s*"error"\s*:')
        $ok = ($r.Status -eq 400 -and $isJsonError -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif (-not $isJsonError) { "Expected JSON error body: " + (Shorten $r.Body 80) } elseif ($ok) { "Malformed JSON returns clean 400 JSON error" } else { "Expected 400 for malformed JSON" }
        Add-Check "ERR-03" "Malformed JSON on POST /api/orders" ([string]$r.Status) $ok $reason

        $invalidPatch = New-PayloadFile '{"status":"READY","version":0}'
        $r = Invoke-Http -CurlArgs @(
            "-X", "PATCH", "-b", $chefJar, "-H", "Content-Type: application/json", "-H", "Accept: application/json",
            "--data-binary", "@$invalidPatch", ($BaseUrl + "/api/orders/not-a-number/status")
        )
        $leak = Find-Leak $r.Headers $r.Body
        $isJsonError = ($r.Body -match '^\s*\{\s*"error"\s*:')
        $ok = ($r.Status -eq 400 -and $isJsonError -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($ok) { "Invalid order id returns clean 400 JSON error" } else { "Expected 400 JSON error: " + (Shorten $r.Body 80) }
        Add-Check "ERR-04" "Invalid PATCH order id" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "DELETE", "-H", "Accept: application/json", ($BaseUrl + "/api/menu"))
        $leak = Find-Leak $r.Headers $r.Body
        $ok = ($r.Status -ge 400 -and $r.Status -le 499 -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($ok) { "Unsupported method returns clean 4xx" } else { "Expected 4xx for DELETE /api/menu" }
        Add-Check "ERR-05" "Wrong method DELETE /api/menu" ([string]$r.Status) $ok $reason

        # 7. Basic SQL injection probes with curl
        Write-Section "Basic SQL injection probes"
        $r = Invoke-Http -CurlArgs @(
            "-G", ($BaseUrl + "/orders/status"), "--data-urlencode", "number=P-0001' OR '1'='1"
        )
        $leak = Find-Leak $r.Headers $r.Body
        $returnedOrder = $r.Body.Contains("Current status:")
        $ok = ($r.Status -eq 200 -and -not $leak -and -not $returnedOrder -and $r.Body.Contains("No order found"))
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($returnedOrder) { "Injection returned an order unexpectedly" } elseif ($ok) { "Treated as literal; no SQL error or order leak" } else { "Unexpected response to SQLi payload" }
        Add-Check "SQLI-01" "SQLi parameter on /orders/status" ([string]$r.Status) $ok $reason

        $r = Invoke-Http -CurlArgs @("-X", "GET", "-H", "Accept: application/json", ($BaseUrl + "/api/orders/P-0001%27"))
        $leak = Find-Leak $r.Headers $r.Body
        $isJsonError = ($r.Body -match '^\s*\{\s*"error"\s*:')
        $ok = ($r.Status -eq 404 -and $isJsonError -and -not $leak)
        $reason = if ($leak) { "Response leaks: $leak" } elseif ($ok) { "Quote payload treated as unknown pickup (404 JSON)" } else { "Expected clean 404 JSON: " + (Shorten $r.Body 80) }
        Add-Check "SQLI-02" "SQLi quote in /api/orders/{number}" ([string]$r.Status) $ok $reason

        $sqliJar = Join-Path $TempRoot "sqli-login.cookies"
        Remove-Item -LiteralPath $sqliJar -Force -ErrorAction SilentlyContinue
        $sqliPage = Invoke-Http -CurlArgs @("-X", "GET", "-c", $sqliJar, ($BaseUrl + "/login"))
        $sqliCsrf = Get-CsrfToken $sqliPage.Body
        if ($sqliCsrf) {
            $r = Invoke-Http -CurlArgs @(
                "-X", "POST", "-b", $sqliJar, "-c", $sqliJar, ($BaseUrl + "/login"),
                "--data-urlencode", "username=chef' OR '1'='1",
                "--data-urlencode", "password=wrong-password",
                "--data-urlencode", "csrfToken=$sqliCsrf"
            )
            $leak = Find-Leak $r.Headers $r.Body
            $loc = Get-LocationHeader $r.Headers
            $genericFail = ($r.Status -eq 200 -and $r.Body.Contains("Invalid username or password."))
            $ok = ($genericFail -and -not $leak -and -not ($loc -and $loc.Contains("/kitchen")))
            $reason = if ($leak) { "Response leaks: $leak" } elseif ($r.Status -eq 302) { "Login bypassed with SQLi payload" } elseif ($ok) { "Login rejected payload with generic error" } else { "Expected 200 generic login error" }
            Add-Check "SQLI-03" "SQLi payload in login username" ([string]$r.Status) $ok $reason
        } else {
            Add-Check "SQLI-03" "SQLi payload in login username" ([string]$sqliPage.Status) $false "Could not read /login csrfToken"
        }

        # 8. Brute force on login: 5 wrong passwords, then the 6th attempt must be throttled.
        # A throwaway username avoids locking the demo chef account during the test run.
        Write-Section "Brute force on login (lockout after 5 wrong passwords)"
        $bruteJar = Join-Path $TempRoot "brute-force.cookies"
        Remove-Item -LiteralPath $bruteJar -Force -ErrorAction SilentlyContinue
        $brutePage = Invoke-Http -CurlArgs @("-X", "GET", "-c", $bruteJar, ($BaseUrl + "/login"))
        $bruteCsrf = Get-CsrfToken $brutePage.Body
        if ($bruteCsrf) {
            $bruteUsername = "lockout-probe"
            $failStatuses = @()
            $badLoginSucceeded = $false
            for ($attempt = 1; $attempt -le 5; $attempt++) {
                $badPassword = "WrongPassword$attempt"
                $response = Invoke-Http -CurlArgs @(
                    "-X", "POST", "-b", $bruteJar, "-c", $bruteJar, ($BaseUrl + "/login"),
                    "--data-urlencode", "username=$bruteUsername",
                    "--data-urlencode", "password=$badPassword",
                    "--data-urlencode", "csrfToken=$bruteCsrf"
                )
                $failStatuses += [string]$response.Status
                $loc = Get-LocationHeader $response.Headers
                if ($response.Status -eq 302 -and $loc -and $loc.Contains("/kitchen")) {
                    $badLoginSucceeded = $true
                }
            }
            $statusList = $failStatuses -join ","
            $ok = -not $badLoginSucceeded
            $reason = if ($ok) { "All 5 wrong passwords rejected; no /kitchen redirect" } else { "A wrong password redirected to /kitchen" }
            Add-Check "BRUTE-01" "Five wrong passwords are rejected" $statusList $ok $reason

            $throttleResponse = Invoke-Http -CurlArgs @(
                "-X", "POST", "-b", $bruteJar, "-c", $bruteJar, ($BaseUrl + "/login"),
                "--data-urlencode", "username=$bruteUsername",
                "--data-urlencode", "password=WrongPassword6",
                "--data-urlencode", "csrfToken=$bruteCsrf"
            )
            $throttled = ($throttleResponse.Status -eq 429 -or $throttleResponse.Status -eq 423 -or $throttleResponse.Body -match '(?i)(too many|rate limit|temporarily locked|try again later)')
            $ok = $throttled
            $reason = if ($ok) { "6th attempt throttled after 5 failures for that username" } else { "6th failed login was not throttled (HTTP $($throttleResponse.Status))" }
            Add-Check "BRUTE-02" "Login throttling starts after 5 failures" ([string]$throttleResponse.Status) $ok $reason
        } else {
            Add-Check "BRUTE-01" "Five wrong passwords are rejected" ([string]$brutePage.Status) $false "Could not read /login csrfToken"
            Add-Check "BRUTE-02" "Login throttling starts after 5 failures" ([string]$brutePage.Status) $false "Could not read /login csrfToken"
        }
    }

    Write-ResultLine ""
    Write-ResultLine ("Summary: {0} passed, {1} failed, {2} checks total" -f $script:PassCount, $script:FailCount, ($script:PassCount + $script:FailCount))
    Write-ResultLine ("Finished: {0}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"))
    Write-ResultLine ("Results file: {0}" -f $ResultsPath)
}
finally {
    Remove-Item -LiteralPath $TempRoot -Recurse -Force -ErrorAction SilentlyContinue
}

if ($exitAfterCleanup) {
    exit 1
}

param(
    [string]$BaseUrl = "http://localhost:8080/foodtruck",
    [string]$LogPath = "C:\wildfly-41\standalone\log\console.log",
    [string]$Username = "chef",
    [string]$Password = "kitchen123"
)

# Concurrency proof for PREPARING -> READY with the same expected version.
# Expected: one HTTP 200, one HTTP 409, and exactly one READY notification
# in the WildFly server log for the order created by this run.
#
# Usage:
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\docs\concurrency-proof.ps1
# Optional:
#   -BaseUrl http://localhost:8080/foodtruck
#   -LogPath C:\wildfly-41\standalone\log\console.log

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Net.Http
$BaseUrl = $BaseUrl.TrimEnd("/")

if (-not (Test-Path -LiteralPath $LogPath)) {
    throw "WildFly log not found at '$LogPath'. Pass -LogPath with the correct path."
}

$handler = [System.Net.Http.HttpClientHandler]::new()
$handler.UseCookies = $true
$handler.CookieContainer = [System.Net.CookieContainer]::new()
$handler.AllowAutoRedirect = $true
$client = [System.Net.Http.HttpClient]::new($handler)
$patchMethod = [System.Net.Http.HttpMethod]::new("PATCH")

function Read-ResponseBody {
    param([System.Net.Http.HttpResponseMessage]$Response)
    return $Response.Content.ReadAsStringAsync().Result
}

function Send-JsonRequest {
    param(
        [string]$Method,
        [string]$Url,
        [string]$Json
    )
    $request = [System.Net.Http.HttpRequestMessage]::new(
        [System.Net.Http.HttpMethod]::new($Method), $Url)
    $request.Content = [System.Net.Http.StringContent]::new(
        $Json, [System.Text.Encoding]::UTF8, "application/json")
    $request.Headers.TryAddWithoutValidation("Accept", "application/json") | Out-Null
    $response = $client.SendAsync($request).Result
    return [pscustomobject]@{
        Status = [int]$response.StatusCode
        Body = Read-ResponseBody $response
        Response = $response
    }
}

try {
    # 1. Log in as KITCHEN using the normal HTML form + session CSRF token.
    $loginPage = $client.GetStringAsync("$BaseUrl/login").Result
    $csrfMatch = [regex]::Match($loginPage, 'name="csrfToken" value="([^"]+)"')
    if (-not $csrfMatch.Success) {
        throw "Could not find the login CSRF token."
    }
    $csrf = $csrfMatch.Groups[1].Value
    $form = "username=" + [Uri]::EscapeDataString($Username) +
        "&password=" + [Uri]::EscapeDataString($Password) +
        "&csrfToken=" + [Uri]::EscapeDataString($csrf)
    $loginContent = [System.Net.Http.StringContent]::new(
        $form, [System.Text.Encoding]::UTF8, "application/x-www-form-urlencoded")
    $loginResponse = $client.PostAsync("$BaseUrl/login", $loginContent).Result
    if ([int]$loginResponse.StatusCode -ne 200 -or
        $loginResponse.RequestMessage.RequestUri.AbsolutePath -notlike "*/kitchen") {
        throw ("Login failed: HTTP {0} at {1}" -f [int]$loginResponse.StatusCode,
            $loginResponse.RequestMessage.RequestUri)
    }

    # 2. Create an order, then move RECEIVED -> PREPARING (version 0 -> 1).
    $createBody = '{"customerName":"Concurrency Proof","items":[{"itemId":1,"quantity":1}]}'
    $created = Send-JsonRequest "POST" "$BaseUrl/api/orders" $createBody
    if ($created.Status -ne 201) {
        throw ("Create order failed: HTTP {0} {1}" -f $created.Status, $created.Body)
    }
    $order = $created.Body | ConvertFrom-Json
    $orderId = $order.id
    $pickupNumber = $order.pickupNumber
    $patchUrl = "$BaseUrl/api/orders/$orderId/status"

    $preparing = Send-JsonRequest "PATCH" $patchUrl (
        '{"status":"PREPARING","version":' + $order.version.ToString() + '}')
    if ($preparing.Status -ne 200) {
        throw ("PREPARING failed: HTTP {0} {1}" -f $preparing.Status, $preparing.Body)
    }
    $preparingOrder = $preparing.Body | ConvertFrom-Json
    $readyVersion = $preparingOrder.version

    # 3. Start two simultaneous PREPARING -> READY PATCH requests with the SAME
    #    expected version, then wait for both.
    $logStart = @(Get-Content -LiteralPath $LogPath).Count
    $readyBody = '{"status":"READY","version":' + $readyVersion.ToString() + '}'

    $request1 = [System.Net.Http.HttpRequestMessage]::new($patchMethod, $patchUrl)
    $request1.Content = [System.Net.Http.StringContent]::new(
        $readyBody, [System.Text.Encoding]::UTF8, "application/json")
    $request1.Headers.TryAddWithoutValidation("Accept", "application/json") | Out-Null

    $request2 = [System.Net.Http.HttpRequestMessage]::new($patchMethod, $patchUrl)
    $request2.Content = [System.Net.Http.StringContent]::new(
        $readyBody, [System.Text.Encoding]::UTF8, "application/json")
    $request2.Headers.TryAddWithoutValidation("Accept", "application/json") | Out-Null

    $task1 = $client.SendAsync($request1)
    $task2 = $client.SendAsync($request2)
    [System.Threading.Tasks.Task]::WaitAll([System.Threading.Tasks.Task[]]@($task1, $task2))

    $response1 = $task1.Result
    $response2 = $task2.Result
    $status1 = [int]$response1.StatusCode
    $status2 = [int]$response2.StatusCode
    $body1 = Read-ResponseBody $response1
    $body2 = Read-ResponseBody $response2

    # 4. Let the AFTER_SUCCESS observer write its log line, then count only
    #    lines appended after this run's READY requests began.
    $expectedNotification = "Pickup notification: order $pickupNumber is READY for pickup."
    $deadline = (Get-Date).AddSeconds(5)
    $notifications = 0
    do {
        $newLines = @(Get-Content -LiteralPath $LogPath | Select-Object -Skip $logStart)
        $notifications = @($newLines | Where-Object { $_.Contains($expectedNotification) }).Count
        if ($notifications -ge 1) { break }
        Start-Sleep -Milliseconds 150
    } while ((Get-Date) -lt $deadline)
    Start-Sleep -Milliseconds 500
    $newLines = @(Get-Content -LiteralPath $LogPath | Select-Object -Skip $logStart)
    $notifications = @($newLines | Where-Object { $_.Contains($expectedNotification) }).Count

    $okCount = @(@($status1, $status2) | Where-Object { $_ -eq 200 }).Count
    $conflictCount = @(@($status1, $status2) | Where-Object { $_ -eq 409 }).Count
    $ok = ($okCount -eq 1 -and $conflictCount -eq 1 -and $notifications -eq 1)

    Write-Host ("Order {0} (id={1}): PREPARING version={2}" -f $pickupNumber, $orderId, $readyVersion)
    Write-Host ("  Simultaneous READY PATCH -> HTTP {0} and HTTP {1}" -f $status1, $status2)
    if ($status1 -eq 409) { Write-Host ("  409 body: {0}" -f $body1.Trim()) }
    if ($status2 -eq 409) { Write-Host ("  409 body: {0}" -f $body2.Trim()) }
    Write-Host ("  READY notifications in log -> {0}" -f $notifications)

    if (-not $ok) {
        Write-Host "FAIL: expected exactly one 200, one 409 and one notification."
        throw "Concurrency proof failed for order $pickupNumber."
    }
    Write-Host "PASS: exactly one 200, one 409 and one notification."
} finally {
    $client.Dispose()
    $handler.Dispose()
}

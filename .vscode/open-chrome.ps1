param(
    [string]$Url = "http://localhost:8080",
    [int]$TimeoutSeconds = 60
)

# Wait briefly so Maven fails fast before opening a tab if port 8080 is already occupied.
Start-Sleep -Seconds 2

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
$ready = $false

while ((Get-Date) -lt $deadline) {
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop
        if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 500) {
            $ready = $true
            break
        }
    } catch {
        Start-Sleep -Seconds 1
    }
}

if (-not $ready) {
    exit 0
}

$chromeCandidates = @(
    (Get-Command "chrome.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source -ErrorAction SilentlyContinue),
    (Join-Path $env:ProgramFiles "Google\Chrome\Application\chrome.exe"),
    (Join-Path ${env:ProgramFiles(x86)} "Google\Chrome\Application\chrome.exe"),
    (Join-Path $env:LOCALAPPDATA "Google\Chrome\Application\chrome.exe")
) | Where-Object { $_ -and (Test-Path $_) }

$chromePath = $chromeCandidates | Select-Object -First 1

if ($chromePath) {
    Start-Process -FilePath $chromePath -ArgumentList $Url
} else {
    Start-Process -FilePath $Url
}

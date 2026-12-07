$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$port = if ($env:PORT) { $env:PORT } else { "4173" }
$appUrl = "http://127.0.0.1:$port"

if (Get-Command node -ErrorAction SilentlyContinue) {
    Start-Process -WindowStyle Minimized -FilePath "node" -ArgumentList "server.mjs"
} elseif (Get-Command python -ErrorAction SilentlyContinue) {
    Start-Process -WindowStyle Minimized -FilePath "python" -ArgumentList "-m http.server $port --bind 127.0.0.1"
} else {
    Write-Error "Node.js or Python 3 is required to serve Super Service."
    exit 1
}

Start-Sleep -Seconds 2

$candidates = @(
    "$env:ProgramFiles(x86)\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe",
    "$env:ProgramFiles\Google\Chrome\Application\chrome.exe",
    "$env:ProgramFiles(x86)\Google\Chrome\Application\chrome.exe"
)

$browser = $candidates | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if ($browser) {
    Start-Process -FilePath $browser -ArgumentList "--app=$appUrl"
} else {
    Start-Process $appUrl
}

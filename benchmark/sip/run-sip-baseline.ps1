param(
    [int]$Calls = 100,
    [int]$Rate = 20,
    [int]$Concurrent = 30,
    [int]$HoldMs = 1000
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "docker not found"
}

Write-Host "SIP baseline: calls=$Calls rate=$Rate cps concurrency=$Concurrent hold=${HoldMs}ms"

docker run --rm --add-host=host.docker.internal:host-gateway `
    ctaloi/sipp host.docker.internal:5060 `
    -sn uac -s 3001 -m $Calls -r $Rate -l $Concurrent -d $HoldMs

Write-Host ""
Write-Host "Look for: Successful call / Failed call / Response Time 1"

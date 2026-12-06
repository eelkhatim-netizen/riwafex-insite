# Riwafex InSite - local server for Windows (no installation needed).
# Serves the ..\web folder on http://localhost only; nothing is reachable from other devices.
param([switch]$App)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\web'))
if (-not $root.EndsWith('\')) { $root += '\' }
if (-not (Test-Path (Join-Path $root 'index.html'))) { Write-Host "web\index.html not found next to this folder." -ForegroundColor Red; exit 1 }
$mime = @{ '.html'='text/html; charset=utf-8'; '.js'='text/javascript; charset=utf-8'; '.json'='application/json';
  '.svg'='image/svg+xml'; '.wasm'='application/wasm'; '.woff2'='application/octet-stream'; '.css'='text/css';
  '.png'='image/png'; '.ico'='image/x-icon'; '.jpg'='image/jpeg'; '.txt'='text/plain; charset=utf-8'; '.webmanifest'='application/manifest+json' }
function Open-InSite([string]$u) {
  # -App: open in its own window (no tabs or address bar) so it feels like a desktop program.
  if ($App) {
    foreach ($b in 'msedge','chrome') {
      try { Start-Process $b -ArgumentList "--app=$u","--window-size=1400,900" -ErrorAction Stop; return } catch { }
    }
  }
  Start-Process $u
}
# Already running? Reuse it only if it serves THIS folder with the same files; an older copy
# (another folder, or a server started before an update) is stopped so the new version opens.
$stamp = (Get-Item (Join-Path $root 'index.html')).LastWriteTimeUtc.Ticks
$me = "$root|$stamp"
$free = $null
foreach ($p in 8080..8089) {
  $isOurs = $false
  try {
    $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 1 "http://localhost:$p/manifest.json"
    $isOurs = $r.Content -match 'Riwafex InSite'
  } catch { }
  if (-not $isOurs) { continue }
  $id = ''
  try { $id = (Invoke-WebRequest -UseBasicParsing -TimeoutSec 1 "http://localhost:$p/__insite").Content } catch { }
  if ($id -eq $me) { Open-InSite "http://localhost:$p/"; exit 0 }
  Write-Host "  Stopping an older Riwafex InSite server on port $p ..." -ForegroundColor Yellow
  try { Invoke-WebRequest -UseBasicParsing -TimeoutSec 1 "http://localhost:$p/__insite_quit" | Out-Null } catch { }
  Get-CimInstance Win32_Process -Filter "Name='powershell.exe' OR Name='pwsh.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.ProcessId -ne $PID -and $_.CommandLine -like '*serve.ps1*' } |
    ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction Stop } catch { } }
  Start-Sleep -Milliseconds 800
  if (-not $free) { $free = $p }
}
$listener = $null; $port = 0
$order = @(); if ($free) { $order += $free }; $order += (8080..8099)
foreach ($p in $order) {
  try { $l = New-Object System.Net.HttpListener; $l.Prefixes.Add("http://localhost:$p/"); $l.Start(); $listener = $l; $port = $p; break } catch { }
}
if (-not $listener) { Write-Host "No free port between 8080 and 8099." -ForegroundColor Red; exit 1 }
$url = "http://localhost:$port/"
Write-Host ""
Write-Host "  Riwafex InSite is running at $url" -ForegroundColor Cyan
Write-Host "  Keep this window open (minimised is fine) while you work. Close it to stop."
Write-Host ""
Open-InSite $url
while ($listener.IsListening) {
  try {
    $ctx = $listener.GetContext()
    $rel = [Uri]::UnescapeDataString($ctx.Request.Url.AbsolutePath.TrimStart('/'))
    if ($rel -eq '__insite') { $b = [Text.Encoding]::UTF8.GetBytes($me); $ctx.Response.ContentType = 'text/plain; charset=utf-8'; $ctx.Response.OutputStream.Write($b, 0, $b.Length); $ctx.Response.Close(); continue }
    if ($rel -eq '__insite_quit') { $ctx.Response.Close(); $listener.Stop(); break }
    if ($rel -eq '' -or $rel.EndsWith('/')) { $rel += 'index.html' }
    $file = [IO.Path]::GetFullPath((Join-Path $root ($rel -replace '/', '\')))
    if (-not $file.StartsWith($root, [StringComparison]::OrdinalIgnoreCase) -or -not (Test-Path -LiteralPath $file -PathType Leaf)) {
      $ctx.Response.StatusCode = 404; $ctx.Response.Close(); continue
    }
    $bytes = [IO.File]::ReadAllBytes($file)
    $ext = [IO.Path]::GetExtension($file).ToLower()
    if ($mime.ContainsKey($ext)) { $ctx.Response.ContentType = $mime[$ext] } else { $ctx.Response.ContentType = 'application/octet-stream' }
    $ctx.Response.Headers.Add('Cache-Control', 'no-cache')
    $ctx.Response.ContentLength64 = $bytes.Length
    $ctx.Response.OutputStream.Write($bytes, 0, $bytes.Length)
    $ctx.Response.Close()
  } catch { try { $ctx.Response.Abort() } catch { } }
}

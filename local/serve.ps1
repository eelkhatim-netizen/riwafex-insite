# Riwafex InSite - local server for Windows (no installation needed).
# Serves the ..\web folder on http://localhost only; nothing is reachable from other devices.
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\web'))
if (-not $root.EndsWith('\')) { $root += '\' }
if (-not (Test-Path (Join-Path $root 'index.html'))) { Write-Host "web\index.html not found next to this folder." -ForegroundColor Red; exit 1 }
$mime = @{ '.html'='text/html; charset=utf-8'; '.js'='text/javascript; charset=utf-8'; '.json'='application/json';
  '.svg'='image/svg+xml'; '.wasm'='application/wasm'; '.woff2'='application/octet-stream'; '.css'='text/css';
  '.png'='image/png'; '.jpg'='image/jpeg'; '.txt'='text/plain; charset=utf-8'; '.webmanifest'='application/manifest+json' }
$listener = $null; $port = 0
foreach ($p in 8080..8099) {
  try { $l = New-Object System.Net.HttpListener; $l.Prefixes.Add("http://localhost:$p/"); $l.Start(); $listener = $l; $port = $p; break } catch { }
}
if (-not $listener) { Write-Host "No free port between 8080 and 8099." -ForegroundColor Red; exit 1 }
$url = "http://localhost:$port/"
Write-Host ""
Write-Host "  Riwafex InSite is running at $url" -ForegroundColor Cyan
Write-Host "  Keep this window open while you work. Close it to stop."
Write-Host ""
Start-Process $url
while ($listener.IsListening) {
  try {
    $ctx = $listener.GetContext()
    $rel = [Uri]::UnescapeDataString($ctx.Request.Url.AbsolutePath.TrimStart('/'))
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

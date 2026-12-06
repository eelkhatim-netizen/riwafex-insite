# Riwafex InSite - creates "Riwafex InSite" shortcuts (Desktop + Start menu) with the app icon.
$ErrorActionPreference = 'Stop'
$d = $PSScriptRoot
$ws = New-Object -ComObject WScript.Shell
$ps = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
foreach ($dir in @([Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('Programs'))) {
  $s = $ws.CreateShortcut((Join-Path $dir 'Riwafex InSite.lnk'))
  $s.TargetPath = $ps
  $s.Arguments = '-NoProfile -ExecutionPolicy Bypass -WindowStyle Minimized -File "' + (Join-Path $d 'serve.ps1') + '" -App'
  $s.WorkingDirectory = $d
  $s.IconLocation = (Join-Path $d 'insite.ico') + ',0'
  $s.WindowStyle = 7
  $s.Description = 'Riwafex InSite - indoor coverage survey and design'
  $s.Save()
}

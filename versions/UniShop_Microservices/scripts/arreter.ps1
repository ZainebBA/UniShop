# Arrêt sous Windows : .\scripts\arreter.ps1   (ou .\scripts\arreter.ps1 service-notification)
param([string]$service)
Set-Location (Join-Path $PSScriptRoot "..")
$cibles = if ($service) { @($service) } else { Get-ChildItem .pids | ForEach-Object Name }
foreach ($s in $cibles) {
  if (Test-Path ".pids\$s") { Stop-Process -Id (Get-Content ".pids\$s") -ErrorAction SilentlyContinue; Remove-Item ".pids\$s"; Write-Host "• $s arrêté" }
}

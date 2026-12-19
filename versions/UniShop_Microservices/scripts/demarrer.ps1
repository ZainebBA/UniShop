# Démarrage local sous Windows (PowerShell) : .\scripts\demarrer.ps1
# Prérequis : mvn -DskipTests package à la racine.
Set-Location (Join-Path $PSScriptRoot "..")
New-Item -ItemType Directory -Force logs, .pids | Out-Null
$services = [ordered]@{ "bus-evenements"=8090; "service-catalogue"=8101; "service-client"=8102;
                        "service-commande"=8103; "service-notification"=8104; "passerelle-api"=8080 }
foreach ($s in $services.Keys) {
  $port = $services[$s]
  $p = Start-Process java -ArgumentList "-jar", "target\$s.jar" -WorkingDirectory $s -PassThru -WindowStyle Hidden `
       -RedirectStandardOutput "logs\$s.log" -RedirectStandardError "logs\$s.err.log"
  $p.Id | Out-File ".pids\$s"
  Write-Host -NoNewline "• $s (port $port) "
  for ($i = 0; $i -lt 60; $i++) {
    try { Invoke-WebRequest "http://localhost:$port/actuator/health" -UseBasicParsing -TimeoutSec 2 | Out-Null; Write-Host "OK"; break }
    catch { if ($_.Exception.Response) { Write-Host "OK"; break }; Start-Sleep 1; Write-Host -NoNewline "." }
  }
}
Write-Host "`nInterface web : http://localhost:8080  —  arrêt : .\scripts\arreter.ps1"

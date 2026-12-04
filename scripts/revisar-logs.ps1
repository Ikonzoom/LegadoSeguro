# Revisión de errores de LegadoSeguro: resume los ERROR y WARN del log de la aplicación (Logback) y el estado del servicio.
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\revisar-logs.ps1 [-Horas 24] [-Url http://localhost:8080]

param([int]$Horas = 24, [string]$Url = 'http://localhost:8080')

$raiz = Split-Path -Parent $PSScriptRoot
$logs = Join-Path $raiz 'logs'
$desde = (Get-Date).AddHours(-$Horas)

Write-Host "=== Estado del servicio ($Url/actuator/health) ===" -ForegroundColor Cyan
try {
    $salud = Invoke-RestMethod "$Url/actuator/health" -TimeoutSec 10
    Write-Host "Estado: $($salud.status)" -ForegroundColor Green
} catch {
    Write-Host "La aplicación NO responde: $($_.Exception.Message)" -ForegroundColor Red
}

Write-Host "`n=== Errores y advertencias de las últimas $Horas h ===" -ForegroundColor Cyan
$archivos = Get-ChildItem $logs -Filter 'legadoseguro*.log*' -ErrorAction SilentlyContinue | Where-Object { $_.LastWriteTime -ge $desde }
if (-not $archivos) { Write-Host 'No hay logs recientes.'; exit 0 }

$eventos = foreach ($a in $archivos) {
    Select-String -Path $a.FullName -Pattern '^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})\S*\s+(ERROR|WARN)\s+.*?---\s+\[.*?\]\s+\[.*?\]\s+(\S+)\s+:\s+(.*)$' |
        ForEach-Object {
            $fecha = [datetime]::Parse($_.Matches[0].Groups[1].Value)
            if ($fecha -ge $desde) {
                [pscustomobject]@{ Fecha = $fecha; Nivel = $_.Matches[0].Groups[2].Value
                    Clase = ($_.Matches[0].Groups[3].Value -split '\.')[-1]; Mensaje = $_.Matches[0].Groups[4].Value }
            }
        }
}
if (-not $eventos) { Write-Host 'Sin errores ni advertencias. ✓' -ForegroundColor Green; exit 0 }

$eventos | Group-Object Nivel | ForEach-Object { Write-Host ("{0}: {1}" -f $_.Name, $_.Count) -ForegroundColor ($(if ($_.Name -eq 'ERROR') { 'Red' } else { 'Yellow' })) }
Write-Host "`nMás frecuentes:" -ForegroundColor Cyan
$eventos | Group-Object Clase, Mensaje | Sort-Object Count -Descending | Select-Object -First 10 |
    ForEach-Object { Write-Host ("{0,4} x  {1}" -f $_.Count, $_.Name) }
Write-Host "`nÚltimos 5:" -ForegroundColor Cyan
$eventos | Sort-Object Fecha -Descending | Select-Object -First 5 | Format-Table Fecha, Nivel, Clase, Mensaje -AutoSize -Wrap

exit 0

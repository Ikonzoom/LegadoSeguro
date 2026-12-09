# Programa el respaldo automático de LegadoSeguro con el Programador de tareas de Windows (el "cron job" de Windows).
# Crea la tarea "LegadoSeguro - Respaldo diario" (base local) o "LegadoSeguro - Respaldo Render", que ejecuta respaldo-bd.ps1:
#   - por defecto, todos los días a la hora indicada (-Hora);
#   - con -CadaHoras N, cada N horas a partir de -Hora (útil para la base de Render, que en el plan gratuito no tiene respaldos).
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 [-Origen local|render] [-Hora 02:00] [-CadaHoras 12]
# Quitarla:  Unregister-ScheduledTask -TaskName "LegadoSeguro - Respaldo Render" -Confirm:$false

param(
    [ValidateSet('local', 'render')][string]$Origen = 'local',
    [string]$Hora = '02:00',
    [int]$CadaHoras = 0
)

$script = Join-Path $PSScriptRoot 'respaldo-bd.ps1'
# La tarea local conserva su nombre de siempre para no duplicarla si ya estaba programada
$nombre = if ($Origen -eq 'local') { 'LegadoSeguro - Respaldo diario' } else { 'LegadoSeguro - Respaldo Render' }
$accion = New-ScheduledTaskAction -Execute 'powershell.exe' `
    -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$script`" -Origen $Origen" -WorkingDirectory (Split-Path -Parent $PSScriptRoot)
if ($CadaHoras -gt 0) {
    $disparador = New-ScheduledTaskTrigger -Once -At $Hora -RepetitionInterval (New-TimeSpan -Hours $CadaHoras) `
        -RepetitionDuration (New-TimeSpan -Days 3650)
    $frecuencia = "cada $CadaHoras horas desde las $Hora"
} else {
    $disparador = New-ScheduledTaskTrigger -Daily -At $Hora
    $frecuencia = "todos los días a las $Hora"
}
# Si la laptop estaba apagada a esa hora, el respaldo se hace apenas se encienda
$opciones = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 30)

Register-ScheduledTask -TaskName $nombre -Action $accion -Trigger $disparador -Settings $opciones `
    -Description "Respaldo de la base de datos de LegadoSeguro ($Origen) con pg_dump, retención de 30 días" -Force | Out-Null
Write-Host "Listo: tarea '$nombre' programada $frecuencia. Revísala en el Programador de tareas." -ForegroundColor Green

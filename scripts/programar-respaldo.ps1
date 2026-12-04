# Programa el respaldo diario de LegadoSeguro con el Programador de tareas de Windows (el "cron job" de Windows).
# Crea la tarea "LegadoSeguro - Respaldo diario" que ejecuta respaldo-bd.ps1 todos los días a la hora indicada.
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 [-Hora 02:00]
# Quitarla:  Unregister-ScheduledTask -TaskName "LegadoSeguro - Respaldo diario" -Confirm:$false

param([string]$Hora = '02:00')

$script = Join-Path $PSScriptRoot 'respaldo-bd.ps1'
$accion = New-ScheduledTaskAction -Execute 'powershell.exe' `
    -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$script`"" -WorkingDirectory (Split-Path -Parent $PSScriptRoot)
$disparador = New-ScheduledTaskTrigger -Daily -At $Hora
# Si la laptop estaba apagada a esa hora, el respaldo se hace apenas se encienda
$opciones = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 30)

Register-ScheduledTask -TaskName 'LegadoSeguro - Respaldo diario' -Action $accion -Trigger $disparador -Settings $opciones `
    -Description 'Respaldo diario de la base de datos de LegadoSeguro (pg_dump, retención de 30 días)' -Force | Out-Null
Write-Host "Listo: respaldo diario programado a las $Hora. Revísalo en el Programador de tareas." -ForegroundColor Green

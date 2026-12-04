# Restaura un respaldo de LegadoSeguro hecho con respaldo-bd.ps1.
# Por seguridad restaura en una base DISTINTA (por defecto "legadoseguro_restaurada") para revisarla antes de usarla.
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\legadoseguro_2026-12-03_0200.dump [-Destino legadoseguro_restaurada]
# Para reemplazar la base real: detener la aplicación y usar -Destino legadoseguro (pedirá confirmación).

param(
    [Parameter(Mandatory = $true)][string]$Archivo,
    [string]$Destino = 'legadoseguro_restaurada'
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path $Archivo)) { $Archivo = Join-Path $raiz $Archivo }
if (-not (Test-Path $Archivo)) { throw "No existe el respaldo $Archivo" }

$cfg = @{}
foreach ($linea in Get-Content (Join-Path $raiz '.env')) {
    if ($linea -match '^\s*([A-Z_]+)\s*=\s*(.*)$') { $cfg[$Matches[1]] = $Matches[2].Trim('"', "'", ' ') }
}
$hostBd = if ($cfg.DB_HOST) { $cfg.DB_HOST } else { 'localhost' }
$puerto = if ($cfg.DB_PORT) { $cfg.DB_PORT } else { '5432' }
$usuario = if ($cfg.DB_USER) { $cfg.DB_USER } else { 'postgres' }
$bin = 'C:\Program Files\PostgreSQL\17\bin'

if ($Destino -eq 'legadoseguro') {
    $ok = Read-Host 'Vas a REEMPLAZAR la base real legadoseguro. ¿La aplicación está detenida? Escribe SI para continuar'
    if ($ok -ne 'SI') { Write-Host 'Cancelado.'; exit 0 }
}

$env:PGPASSWORD = $cfg.DB_PASSWORD
try {
    & "$bin\psql.exe" -h $hostBd -p $puerto -U $usuario -d postgres -c "DROP DATABASE IF EXISTS $Destino;" | Out-Null
    & "$bin\psql.exe" -h $hostBd -p $puerto -U $usuario -d postgres -c "CREATE DATABASE $Destino;" | Out-Null
    & "$bin\pg_restore.exe" -h $hostBd -p $puerto -U $usuario -d $Destino --no-owner $Archivo
    if ($LASTEXITCODE -ne 0) { throw "pg_restore terminó con código $LASTEXITCODE" }
    $tablas = & "$bin\psql.exe" -h $hostBd -p $puerto -U $usuario -d $Destino -tAc "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'"
    $usuarios = & "$bin\psql.exe" -h $hostBd -p $puerto -U $usuario -d $Destino -tAc "SELECT count(*) FROM usuario"
    Write-Host "Restaurado en '$Destino': $tablas tablas, $usuarios usuarios." -ForegroundColor Green
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

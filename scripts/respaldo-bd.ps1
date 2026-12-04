# Respaldo de la base de datos de LegadoSeguro (PostgreSQL) con pg_dump.
# - Formato "custom" (-Fc): comprimido y se restaura tabla por tabla con pg_restore.
# - Guarda en respaldos\legadoseguro_AAAA-MM-DD_HHmm.dump y borra los de más de $Dias días.
# - Lee la conexión del .env (DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD); la clave nunca se escribe en pantalla.
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 [-Dias 30]

param([int]$Dias = 30)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
$carpeta = Join-Path $raiz 'respaldos'
$bitacora = Join-Path $raiz 'logs\respaldos.log'
New-Item -ItemType Directory -Force -Path $carpeta, (Split-Path $bitacora) | Out-Null

function Leer-Env {
    $valores = @{}
    $archivo = Join-Path $raiz '.env'
    if (Test-Path $archivo) {
        foreach ($linea in Get-Content $archivo) {
            if ($linea -match '^\s*([A-Z_]+)\s*=\s*(.*)$') { $valores[$Matches[1]] = $Matches[2].Trim('"', "'", ' ') }
        }
    }
    return $valores
}

function Anotar([string]$texto) {
    $linea = "{0:yyyy-MM-dd HH:mm:ss} {1}" -f (Get-Date), $texto
    Add-Content -Path $bitacora -Value $linea
    Write-Host $linea
}

$cfg = Leer-Env
$hostBd = if ($cfg.DB_HOST) { $cfg.DB_HOST } else { 'localhost' }
$puerto = if ($cfg.DB_PORT) { $cfg.DB_PORT } else { '5432' }
$base = if ($cfg.DB_NAME) { $cfg.DB_NAME } else { 'legadoseguro' }
$usuario = if ($cfg.DB_USER) { $cfg.DB_USER } else { 'postgres' }
if (-not $cfg.DB_PASSWORD) { Anotar 'ERROR: falta DB_PASSWORD en el .env'; exit 1 }

$pgDump = 'C:\Program Files\PostgreSQL\17\bin\pg_dump.exe'
if (-not (Test-Path $pgDump)) { $pgDump = (Get-Command pg_dump -ErrorAction Stop).Source }

$destino = Join-Path $carpeta ("{0}_{1:yyyy-MM-dd_HHmm}.dump" -f $base, (Get-Date))
$env:PGPASSWORD = $cfg.DB_PASSWORD
try {
    & $pgDump -h $hostBd -p $puerto -U $usuario -d $base -Fc -f $destino
    if ($LASTEXITCODE -ne 0) { throw "pg_dump terminó con código $LASTEXITCODE" }
    $tamano = [math]::Round((Get-Item $destino).Length / 1KB, 1)
    Anotar "OK: respaldo $([IO.Path]::GetFileName($destino)) ($tamano KB)"
} catch {
    Anotar "ERROR: no se pudo respaldar: $($_.Exception.Message)"
    if (Test-Path $destino) { Remove-Item $destino }
    exit 1
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

# Retención: se conservan los últimos $Dias días
$viejos = Get-ChildItem $carpeta -Filter '*.dump' | Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$Dias) }
foreach ($v in $viejos) { Remove-Item $v.FullName; Anotar "Retención: se borró $($v.Name) (más de $Dias días)" }

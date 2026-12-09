# Respaldo de la base de datos de LegadoSeguro (PostgreSQL) con pg_dump.
# - Formato "custom" (-Fc): comprimido y se restaura tabla por tabla con pg_restore.
# - Guarda en respaldos\ y borra los respaldos de más de $Dias días.
# - Origen "local": la base de la laptop. Lee DB_HOST, DB_PORT, DB_NAME, DB_USER y DB_PASSWORD del .env.
#   Archivo: respaldos\legadoseguro_AAAA-MM-DD_HHmm.dump
# - Origen "render": la base publicada en Render (legadoseguro-bd). Lee RENDER_DATABASE_URL del .env
#   (Render -> legadoseguro-bd -> Connect -> External Database URL). Archivo: respaldos\render_legadoseguro_AAAA-MM-DD_HHmm.dump
# - La clave nunca se escribe en pantalla ni en la bitácora.
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 [-Origen local|render] [-Dias 30]

param(
    [ValidateSet('local', 'render')][string]$Origen = 'local',
    [int]$Dias = 30
)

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
    $linea = "{0:yyyy-MM-dd HH:mm:ss} [{1}] {2}" -f (Get-Date), $Origen, $texto
    Add-Content -Path $bitacora -Value $linea
    Write-Host $linea
}

$cfg = Leer-Env
if ($Origen -eq 'render') {
    # postgresql://usuario:clave@host:puerto/base  (Render exige conexión cifrada: sslmode=require)
    if (-not $cfg.RENDER_DATABASE_URL) { Anotar 'ERROR: falta RENDER_DATABASE_URL en el .env (External Database URL de legadoseguro-bd)'; exit 1 }
    try { $uri = [Uri]$cfg.RENDER_DATABASE_URL } catch { Anotar 'ERROR: RENDER_DATABASE_URL no tiene el formato postgresql://usuario:clave@host/base'; exit 1 }
    $credenciales = $uri.UserInfo.Split(':', 2)
    $hostBd = $uri.Host
    $puerto = if ($uri.Port -gt 0) { "$($uri.Port)" } else { '5432' }
    $base = $uri.AbsolutePath.TrimStart('/')
    $usuario = [Uri]::UnescapeDataString($credenciales[0])
    $clave = if ($credenciales.Count -gt 1) { [Uri]::UnescapeDataString($credenciales[1]) } else { '' }
    $prefijo = 'render_legadoseguro'
    $env:PGSSLMODE = 'require'
} else {
    $hostBd = if ($cfg.DB_HOST) { $cfg.DB_HOST } else { 'localhost' }
    $puerto = if ($cfg.DB_PORT) { $cfg.DB_PORT } else { '5432' }
    $base = if ($cfg.DB_NAME) { $cfg.DB_NAME } else { 'legadoseguro' }
    $usuario = if ($cfg.DB_USER) { $cfg.DB_USER } else { 'postgres' }
    $clave = $cfg.DB_PASSWORD
    $prefijo = $base
}
if (-not $clave) { Anotar 'ERROR: falta la clave de la base (DB_PASSWORD o RENDER_DATABASE_URL en el .env)'; exit 1 }

# pg_dump de la versión más nueva instalada (debe ser igual o mayor que la del servidor).
# Se busca en "Program Files", "Program_Files" y la raíz (PostgreSQL\<versión>) de cualquier disco
# (por ejemplo E:\Program_Files\PostgreSQL\18 si se instaló fuera de C: por falta de espacio).
$rutas = foreach ($unidad in (Get-PSDrive -PSProvider FileSystem).Root) {
    Join-Path $unidad 'Program Files\PostgreSQL\*\bin\pg_dump.exe'
    Join-Path $unidad 'Program_Files\PostgreSQL\*\bin\pg_dump.exe'
    Join-Path $unidad 'PostgreSQL\*\bin\pg_dump.exe'
}
$pgDump = Get-ChildItem $rutas -ErrorAction SilentlyContinue |
    Where-Object { $_.Directory.Parent.Name -match '^\d+$' } |
    Sort-Object { [int]$_.Directory.Parent.Name } -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $pgDump) { $pgDump = (Get-Command pg_dump -ErrorAction Stop).Source }

$destino = Join-Path $carpeta ("{0}_{1:yyyy-MM-dd_HHmm}.dump" -f $prefijo, (Get-Date))
$env:PGPASSWORD = $clave
try {
    & $pgDump -h $hostBd -p $puerto -U $usuario -d $base -Fc --no-owner --no-privileges -f $destino
    if ($LASTEXITCODE -ne 0) { throw "pg_dump terminó con código $LASTEXITCODE (si dice 'server version mismatch', instale la misma versión de PostgreSQL que usa Render)" }
    $tamano = [math]::Round((Get-Item $destino).Length / 1KB, 1)
    Anotar "OK: respaldo $([IO.Path]::GetFileName($destino)) ($tamano KB)"
} catch {
    Anotar "ERROR: no se pudo respaldar: $($_.Exception.Message)"
    if (Test-Path $destino) { Remove-Item $destino }
    exit 1
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:PGSSLMODE -ErrorAction SilentlyContinue
}

# Retención: se conservan los últimos $Dias días (de este origen)
$viejos = Get-ChildItem $carpeta -Filter "$prefijo`_*.dump" | Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-$Dias) }
foreach ($v in $viejos) { Remove-Item $v.FullName; Anotar "Retención: se borró $($v.Name) (más de $Dias días)" }

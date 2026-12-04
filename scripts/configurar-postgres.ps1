# Prepara PostgreSQL para LegadoSeguro: crea la base "legadoseguro" (si no existe) y guarda la clave en el .env.
# La clave se escribe oculta y solo queda en el .env local (que está en .gitignore: nunca se sube a GitHub).
# Uso, desde la raíz del repositorio:   powershell -ExecutionPolicy Bypass -File scripts\configurar-postgres.ps1

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
$envArchivo = Join-Path $raiz '.env'
$psql = 'C:\Program Files\PostgreSQL\17\bin\psql.exe'
if (-not (Test-Path $psql)) { $psql = (Get-Command psql -ErrorAction Stop).Source }

$segura = Read-Host 'Clave del usuario postgres' -AsSecureString
$clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura))
$env:PGPASSWORD = $clave

try {
    $existe = & $psql -w -U postgres -h localhost -tAc "SELECT 1 FROM pg_database WHERE datname = 'legadoseguro'"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo conectar: revisa la clave de postgres.' }
    if ($existe -eq '1') {
        Write-Host 'La base legadoseguro ya existe.' -ForegroundColor Yellow
    } else {
        & $psql -w -U postgres -h localhost -c 'CREATE DATABASE legadoseguro;' | Out-Null
        Write-Host 'Base legadoseguro creada.' -ForegroundColor Green
    }

    # Guarda (o reemplaza) DB_PASSWORD en el .env sin tocar las demás claves
    $lineas = @()
    if (Test-Path $envArchivo) { $lineas = Get-Content $envArchivo | Where-Object { $_ -notmatch '^DB_PASSWORD=' } }
    $lineas += "DB_PASSWORD=$clave"
    # UTF-8 sin BOM: así la primera clave del .env se lee bien
    [IO.File]::WriteAllLines($envArchivo, [string[]]$lineas, (New-Object Text.UTF8Encoding($false)))
    Write-Host 'Clave guardada en el .env (archivo local, no se sube a GitHub).' -ForegroundColor Green
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    $clave = $null
}

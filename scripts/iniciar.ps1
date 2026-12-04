# Arranca LegadoSeguro con PostgreSQL, fuera del IDE (despliegue local con el Tomcat incluido en el .jar).
# Uso:  powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1 [-Puerto 8080] [-Compilar]
#   -Compilar : vuelve a generar el .jar (mvnw package) antes de arrancar.

param([int]$Puerto = 8080, [switch]$Compilar)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

# 1. Requisitos: clave de la base en el .env y el servicio de PostgreSQL encendido
if (-not (Select-String -Path (Join-Path $raiz '.env') -Pattern '^DB_PASSWORD=.+' -Quiet)) {
    Write-Host 'Falta DB_PASSWORD en el .env. Ejecuta primero: scripts\configurar-postgres.ps1' -ForegroundColor Red
    exit 1
}
$servicio = Get-Service -Name 'postgresql*' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($servicio -and $servicio.Status -ne 'Running') {
    Write-Host "Iniciando el servicio $($servicio.Name)..." -ForegroundColor Yellow
    Start-Service $servicio.Name
}

# 2. El .jar (Tomcat incluido)
$jar = Get-ChildItem (Join-Path $raiz 'target') -Filter 'legadoseguro-*.jar' -ErrorAction SilentlyContinue | Select-Object -First 1
if ($Compilar -or -not $jar) {
    Write-Host 'Generando el .jar con Maven (incluye las pruebas)...' -ForegroundColor Cyan
    & (Join-Path $raiz 'mvnw.cmd') -q -B clean package
    if ($LASTEXITCODE -ne 0) { Write-Host 'Fallaron la compilación o las pruebas: no se arranca.' -ForegroundColor Red; exit 1 }
    $jar = Get-ChildItem (Join-Path $raiz 'target') -Filter 'legadoseguro-*.jar' | Select-Object -First 1
}

# 3. Arranque con el perfil postgres
Write-Host "Arrancando LegadoSeguro en http://localhost:$Puerto (Ctrl+C para detener)..." -ForegroundColor Green
java -jar $jar.FullName --spring.profiles.active=postgres --server.port=$Puerto

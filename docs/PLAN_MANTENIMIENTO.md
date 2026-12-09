# Plan de mantenimiento y monitoreo — LegadoSeguro

Curso Integrador I (UTP, 2026-II) · Responsables: Katheryn Pardo Acosta y Kiara Ángeles Méndez.

Este plan dice **qué** se revisa, **cada cuánto**, **quién** lo hace y **con qué herramienta** del propio proyecto.
Se apoya en tres pilares que pide la rúbrica: **respaldos de la base de datos**, **actualizaciones** y **revisión de
errores (logs)**, más el monitoreo que el sistema ya hace solo.

| Pilar | Herramienta del proyecto | Frecuencia |
|---|---|---|
| Respaldos | `scripts/respaldo-bd.ps1` + Programador de tareas de Windows | Diario 02:00, retención 30 días |
| Respaldos de la base de Render | `scripts/respaldo-bd.ps1 -Origen render` + Programador de tareas | Cada 12 horas (sección 1.4) |
| Prueba de restauración | `scripts/restaurar-bd.ps1` | Mensual |
| Revisión de errores | `scripts/revisar-logs.ps1` (lee `logs/legadoseguro.log`) | Diaria (5 min) y semanal (detalle) |
| Salud del servicio | `/actuator/health` y `/actuator/metrics` | En cada revisión diaria |
| Auditoría | Panel **Administración → Auditoría** (exportable a Excel) | Semanal |
| Monitoreo de negocio | Tarea programada interna (`MonitoreoService`, cada hora) | Automático |
| Actualizaciones | `mvnw versions:display-dependency-updates` + pruebas JUnit | Mensual (seguridad: en 72 h) |

---

## 1. Respaldos de la base de datos

### 1.1 Qué se respalda

La base **PostgreSQL `legadoseguro`** completa (39 tablas): usuarios, activos (con descripción y montos **cifrados**
con AES-256-GCM), herederos, procesos, pagos, auditoría, etc. Se usa `pg_dump` en formato *custom* (`-Fc`):
comprimido y restaurable tabla por tabla.

> **Importante:** los datos cifrados solo se pueden leer con la misma `ENCRYPTION_KEY`. Un respaldo sin esa clave
> no sirve. La clave se guarda **aparte** del respaldo (gestor de contraseñas de las responsables), nunca en el
> mismo disco ni en GitHub.

### 1.2 Cómo se hace

| Paso | Comando (PowerShell, desde la raíz del repositorio) |
|---|---|
| Respaldo manual | `powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1` |
| Programar el respaldo diario (una sola vez) | `powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 -Hora 02:00` |
| Ver el historial de respaldos | `Get-Content logs\respaldos.log -Tail 20` |

- El respaldo queda en `respaldos\legadoseguro_AAAA-MM-DD_HHmm.dump` (carpeta en `.gitignore`).
- Se conservan **30 días**; los más antiguos se borran solos (`-Dias` para cambiarlo).
- Cada ejecución deja una línea `OK` o `ERROR` en `logs\respaldos.log`.
- Si la laptop estaba apagada a las 02:00, la tarea se ejecuta apenas se enciende (`StartWhenAvailable`).
- **Regla 3-2-1:** además, una vez por semana se copia el último `.dump` a una unidad externa o a Google Drive.

### 1.3 Restauración

```powershell
powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\legadoseguro_2026-12-03_0200.dump
```

- Por seguridad restaura en **otra base** (`legadoseguro_restaurada`) e informa cuántas tablas y usuarios recuperó.
- Para reemplazar la base real: detener la aplicación y usar `-Destino legadoseguro` (pide escribir `SI`).
- **Simulacro mensual:** restaurar el último respaldo en `legadoseguro_restaurada` y comprobar que tiene 39 tablas
  y los usuarios esperados. Un respaldo que nunca se probó no es un respaldo.

### 1.4 Base publicada en Render (`legadoseguro-bd`)

La aplicación está publicada en **https://legadoseguro.onrender.com** con su base PostgreSQL en Render. El plan gratuito
de Render **no hace respaldos** y la base **vence a los 30 días**, así que se respalda desde la laptop:

| Paso | Comando (PowerShell, desde la raíz del repositorio) |
|---|---|
| Copiar la conexión (una vez) | En el `.env`: `RENDER_DATABASE_URL=` + la **External Database URL** (Render → legadoseguro-bd → Connect) |
| Respaldo manual | `powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 -Origen render` |
| Programarlo cada 12 horas | `powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 -Origen render -Hora 08:00 -CadaHoras 12` |
| Probar el respaldo | `powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\render_legadoseguro_<fecha>.dump` |

- Los archivos se llaman `render_legadoseguro_AAAA-MM-DD_HHmm.dump` y comparten la carpeta `respaldos\` y la bitácora
  `logs\respaldos.log` (las líneas llevan `[render]` o `[local]`).
- La conexión es cifrada (`sslmode=require`) y la clave nunca se muestra.
- Render usa **PostgreSQL 18**: hace falta el `pg_dump` 18 (instalador Windows de PostgreSQL 18 con solo
  *Command Line Tools*; puede ir en otro disco, por ejemplo `E:\Program_Files\PostgreSQL\18`). El script usa el
  `pg_dump` más nuevo que encuentre.
- Primer respaldo real: `render_legadoseguro_2026-12-09_1549.dump` (99.5 KB), restaurado en una base de prueba con
  39 tablas y 2 usuarios.
- Antes de que la base gratuita venza, el último respaldo permite crear la base nueva y restaurar los datos.
- En Render, los **logs** se revisan en el panel del servicio (**Logs**), porque el archivo `logs/legadoseguro.log` del
  contenedor se borra en cada reinicio; la salud se comprueba con
  `scripts\revisar-logs.ps1 -Url https://legadoseguro.onrender.com` y con el *Health Check* de Render.
- Las **actualizaciones** se publican solas: cada cambio en la rama `main` de GitHub dispara un nuevo despliegue.

### 1.5 Si la base está en Supabase

No se depende de los respaldos del proveedor (varían según el plan contratado): se hace el mismo respaldo propio con
`pg_dump`, poniendo los datos `SUPABASE_*` del `.env` en `DB_HOST`, `DB_USER` y `DB_PASSWORD`.

---

## 2. Actualizaciones

### 2.1 Qué se actualiza y cada cuánto

| Componente | Versión actual | Política |
|---|---|---|
| Java (JDK) | 21 LTS | Parches de la 21 cada trimestre; no cambiar de versión mayor durante el ciclo |
| Spring Boot (y Spring Security) | 4.1.2 | Versiones de parche (4.1.x) cada mes; **avisos de seguridad en 72 h** |
| Dependencias Maven (POI, Guava, Commons, web-push, PostgreSQL JDBC…) | ver `pom.xml` | Revisión mensual |
| PostgreSQL | 17 | Versiones menores (17.x) cada trimestre |
| Bootstrap (CDN) | 5.3.3 | Semestral |
| Librerías del navegador (MediaPipe 1.2.3, shamir-secret-sharing 0.0.4) | fijadas por versión | Solo si hay aviso de seguridad |

### 2.2 Procedimiento (siempre igual)

1. Ver qué hay nuevo: `.\mvnw.cmd versions:display-dependency-updates`
2. Crear una rama: `git checkout -b mantenimiento/actualizacion-AAAA-MM`
3. Cambiar las versiones en `pom.xml`.
4. Correr **todas las pruebas**: `.\mvnw.cmd clean test` (seguridad con JWT, flujo de liberación de punta a punta,
   servicios). Si alguna falla, no se publica.
5. Probar a mano el guion de demostración de `docs/INSTALACION.md` (sección 8).
6. Hacer un **respaldo** antes de desplegar (`scripts\respaldo-bd.ps1`).
7. Generar el `.jar` (`.\mvnw.cmd clean package`), detener la versión anterior y arrancar la nueva.
8. Pull request a `main` con la lista de versiones cambiadas.

**Volver atrás:** se conserva el `.jar` anterior; si algo falla, se arranca el anterior y, si la base cambió,
se restaura el respaldo del paso 6.

### 2.3 Claves (secretos)

| Clave (`.env`) | Rotación | Efecto |
|---|---|---|
| `JWT_SECRET` | Cada 6 meses o si se filtra | Todas las sesiones (tokens) dejan de valer: los usuarios vuelven a iniciar sesión |
| `DB_PASSWORD`, `SMTP_PASS`, `DNI_API_TOKEN`, `NIUBIZ_*` | Si se filtra o cambia el proveedor | Actualizar el `.env` y reiniciar |
| `ENCRYPTION_KEY` | **No se cambia** sin volver a cifrar los datos | Cambiarla sin migrar deja ilegibles los datos cifrados |

---

## 3. Revisión de errores (logs)

### 3.1 Dónde están los registros

| Registro | Ubicación | Qué contiene |
|---|---|---|
| Log de la aplicación (Logback) | `logs/legadoseguro.log` | Arranque, errores, avisos, monitoreo horario. Rotación diaria o a los 10 MB, **30 días** |
| Log de respaldos | `logs/respaldos.log` | Una línea `OK`/`ERROR` por respaldo |
| Auditoría (base de datos) | tabla `auditoria` → **Administración → Auditoría** | Quién hizo qué, cuándo y desde qué IP (inicio de sesión, pagos, procesos, cambios de cuentas…) |
| Salud | `GET /actuator/health` | `UP` si la aplicación y la base responden |
| Métricas | `GET /actuator/metrics` (solo administrador) | Memoria, CPU, peticiones HTTP, conexiones a la base |

### 3.2 Revisión diaria (5 minutos)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\revisar-logs.ps1 -Horas 24
```

Muestra el estado del servicio, cuántos `ERROR` y `WARN` hubo, los 10 más frecuentes y los 5 últimos.
Meta: **0 ERROR**. Cada `ERROR` nuevo se investiga con el procedimiento 3.4.

### 3.3 Revisión semanal

- Auditoría filtrada por acción: `RECHAZAR_REPORTE`, `CANCELAR_PROCESO_ADMIN`, `DESACTIVAR_USUARIO`, `PAGO_PLAN`
  (exportar a Excel y archivar).
- Muchos `/login?error` desde una misma IP → posible ataque de fuerza bruta (las rutas públicas ya tienen límite por
  minuto con Guava).
- Monitoreo: en **Administración → Monitoreo** revisar alertas `ENVIADA` antiguas y procesos `EN_ESPERA` vencidos.

### 3.4 Qué hacer ante cada error

| Síntoma en el log | Causa probable | Acción |
|---|---|---|
| `Connection refused` / `FATAL: password authentication failed` | PostgreSQL detenido o clave incorrecta | Iniciar el servicio `postgresql-x64-17`; revisar `DB_PASSWORD` |
| `No se pudo enviar el correo` | SMTP caído o clave de aplicación de Gmail vencida | Revisar `SMTP_*`; la notificación igual queda en la bandeja de la app |
| `El token del servicio de consulta no es válido` | Token de apiperu.dev vencido o sin saldo | Renovar `DNI_API_TOKEN`; el registro acepta los datos escritos mientras tanto |
| `Niubiz rechazó las credenciales` / pago en `REVISAR` | Credenciales Niubiz o caída de la pasarela | Revisar `NIUBIZ_*`; revisar el pedido en **Planes y pagos** antes de reintentar |
| `Notificaciones push desactivadas, claves VAPID inválidas` | `VAPID_*` mal copiadas | Volver a copiar las claves; la app sigue funcionando sin push |
| `Unexpected error occurred in scheduled task` | Falla del monitoreo horario | Leer la traza (`Caused by`), corregir y agregar una prueba |
| `Falta legadoseguro.cifrado.clave` | Arrancó sin `ENCRYPTION_KEY` | **Detener**: con otra clave no se leen los datos cifrados |

**Ejemplo real (03/12/2026):** la primera revisión con `revisar-logs.ps1` mostró
`Unexpected error occurred in scheduled task` (`LazyInitializationException`). El monitoreo automático de cada hora
fallaba porque se llamaba a sí mismo sin abrir la transacción, aunque el botón del administrador funcionaba.
Se corrigió en `MonitoreoService.programado()` (transacción explícita) y se agregó la prueba de regresión
`FlujoCompletoTest.elMonitoreoProgramadoAbreElProcesoSinErrores`.

---

## 4. Monitoreo

### 4.1 Lo que el sistema vigila solo (cron interno)

`MonitoreoService` corre **un minuto después de arrancar y luego cada hora** (`@Scheduled`):

1. Resuelve las alertas de los usuarios que volvieron a entrar.
2. Abre el proceso de liberación cuando venció el plazo de gracia de una alerta.
3. Envía la alerta «¿sigues ahí?» a quien superó sus días de inactividad.
4. Libera los procesos cuya espera final terminó (sin objeciones abiertas).
5. Revisa las membresías mensuales (avisos de vencimiento, fin de la gracia).

Cada pasada deja en el log una línea `Monitoreo programado: N usuario(s) revisados, ...`. Si en una revisión diaria no
aparece ninguna línea de las últimas horas, el monitoreo está detenido: reiniciar la aplicación.

### 4.2 Indicadores

| Indicador | Dónde se ve | Umbral de alerta |
|---|---|---|
| Disponibilidad | `/actuator/health` | Distinto de `UP` |
| Errores por día | `revisar-logs.ps1` | Más de 0 `ERROR` |
| Respaldos | `logs/respaldos.log` | Un día sin `OK` |
| Procesos abiertos y reportes pendientes | Panel de administración | Reportes de fallecimiento sin revisar > 3 días |
| Reclamos | Administración → Reclamos | Cerca de los 15 días hábiles del plazo legal |
| Memoria JVM | `/actuator/metrics/jvm.memory.used` | > 80 % de la memoria asignada |

---

## 5. Calendario y responsables

| Frecuencia | Tarea | Responsable |
|---|---|---|
| Diaria (automática) | Respaldo 02:00 · monitoreo cada hora | Sistema |
| Diaria | `revisar-logs.ps1` | Katheryn |
| Semanal | Auditoría y reportes pendientes · copia externa del respaldo | Kiara |
| Mensual | Simulacro de restauración · revisión de dependencias | Katheryn y Kiara |
| Trimestral | Parches de Java y PostgreSQL | Katheryn |
| Semestral | Rotación de `JWT_SECRET` · revisión de este plan | Katheryn y Kiara |

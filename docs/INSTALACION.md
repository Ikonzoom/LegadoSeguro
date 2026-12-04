# Instalación y despliegue de LegadoSeguro

La aplicación se despliega como un **`.jar` ejecutable con Tomcat embebido** (Spring Boot) y usa **PostgreSQL 17**.
Funciona en `localhost` fuera del IDE; no necesita nube ni dominio.

## 1. Requisitos

| Programa | Versión | Comprobar |
|---|---|---|
| JDK | 21 | `java -version` |
| PostgreSQL | 17 (también sirve 15 o 16) | `psql --version` |
| Maven | No hace falta instalarlo: se usa el Maven Wrapper (`mvnw.cmd`) | — |

> La variable `JAVA_HOME` debe apuntar al JDK 21 (por ejemplo `C:\Program Files\Java\jdk-21`).

## 2. Crear la base de datos

En PowerShell (pedirá la contraseña del usuario `postgres`):

```powershell
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE legadoseguro;"
```

No hace falta ejecutar ningún script de tablas: al arrancar, la aplicación crea o actualiza las **39 tablas**
desde las entidades JPA (`spring.jpa.hibernate.ddl-auto=update`, nunca borra datos) y carga los datos semilla
(roles, tipos de activo, bancos, documentos, planes, guías legales y series de comprobantes).

## 3. Compilar y empaquetar

Desde la raíz del repositorio:

```powershell
.\mvnw.cmd clean package
```

Ejecuta las pruebas (JUnit) y genera `target\legadoseguro-0.0.1-SNAPSHOT.jar`.

## 4. Configurar y ejecutar

```powershell
$env:DB_PASSWORD = "la-clave-de-postgres"
$env:ENCRYPTION_KEY = "una-frase-larga-y-secreta"
java -jar target\legadoseguro-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres
```

Abrir <http://localhost:8080>. Para otro puerto: `--server.port=8081`.

### Archivo `.env` (claves)

La aplicación lee un archivo **`.env`** en la raíz del repositorio (las mismas variables de LegadoSeguro JS).
Está en `.gitignore`: **nunca se sube a GitHub**. También se pueden definir como variables de entorno.

| Variable | Obligatoria | Para qué |
|---|---|---|
| `DB_PASSWORD` | Sí (perfil `postgres`) | Contraseña de PostgreSQL |
| `DB_USER`, `DB_HOST`, `DB_PORT`, `DB_NAME` | No | Por defecto `postgres`, `localhost`, `5432`, `legadoseguro` |
| `JWT_SECRET` | Recomendada | Clave (mínimo 32 caracteres) con la que se firman los JWT |
| `ENCRYPTION_KEY` | Recomendada | Clave del cifrado AES-256-GCM. **No cambiarla** después de guardar datos |
| `DNI_PROVIDER`, `DNI_API_TOKEN` | No | Consulta de DNI (RENIEC) y RUC (SUNAT) con apiperu.dev (`apiperu`) o apis.net.pe |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM` | No | Correo SMTP (códigos y avisos) |
| `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD`, `NIUBIZ_ENV` | No | Pasarela Niubiz (`test` = sandbox). Sin ellas, el pago se simula |
| `COMERCIO_RUC` | No | RUC que aparece en las boletas y facturas |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | No | Notificaciones push |
| `CORS_ORIGENES` | No | Orígenes que pueden llamar a la API desde un navegador (separados por comas) |
| `URL_BASE` | No | Dirección pública para el enlace «sigo aquí» del correo |

Con `legadoseguro.demo.mostrar-codigos=true` los códigos de 6 dígitos también se muestran en pantalla (para las cuentas de
prueba, que no tienen buzón). En una instalación real se pone en `false`.

### Probar la API con Postman (JWT)

1. Importar `docs/postman/LegadoSeguro.postman_collection.json`.
2. Ejecutar «Login propietario» y «Login administrador»: guardan el token en `{{token}}` y `{{tokenAdmin}}`.
3. Las demás peticiones envían `Authorization: Bearer {{token}}`. La carpeta «Pruebas de seguridad» comprueba
   el 401 sin token, el 403 de un rol sin permiso y el 401 con un token alterado.
4. También se puede probar en Swagger (`/swagger-ui.html`, como administrador) con el botón **Authorize**.

## 5. Comprobar que funciona

| Comprobación | Resultado esperado |
|---|---|
| <http://localhost:8080/actuator/health> | `{"status":"UP"}` |
| <http://localhost:8080/login> | Pantalla de inicio de sesión |
| Entrar con `admin@legadoseguro.pe` | Panel de administración |
| Entrar con `propietario@legadoseguro.pe` | Dashboard con 3 activos y 2 herederos |
| Archivo `logs\legadoseguro.log` | Registro de la aplicación (Logback) |

Las cuentas de demostración solo se crean si la base está vacía y `legadoseguro.demo.habilitado=true`.
En una instalación real se pone en `false` y el primer administrador se crea en la base.

## 6. Despliegue en la nube con Docker (opcional)

La rúbrica no lo exige (basta `localhost`), pero el repositorio trae un `Dockerfile` para Render, Railway u otro
servicio con Docker. **No hace falta instalar Docker en la computadora**: el servicio construye la imagen.

**Render + PostgreSQL (recomendado):** el archivo `render.yaml` crea la aplicación y su base PostgreSQL juntas.

1. Subir el código a GitHub (Render despliega desde el repositorio, no desde la laptop).
2. En Render: *New → Blueprint* → elegir el repositorio. Render lee `render.yaml`, crea la base `legadoseguro-bd`
   y la aplicación, y conecta una con otra (`DB_HOST`, `DB_USER`, `DB_PASSWORD`… se llenan solas).
3. Completar en el panel las variables marcadas para llenar a mano (`URL_BASE`, `DNI_*`, `SMTP_*`, `NIUBIZ_*`,
   `VAPID_*`, `COMERCIO_RUC`). `JWT_SECRET` y `ENCRYPTION_KEY` las genera Render.
4. Al terminar el primer despliegue, abrir la dirección `https://legadoseguro-xxxx.onrender.com`: las 39 tablas y los
   datos semilla se crean solos.

El PostgreSQL de la laptop **no** sirve para Render: no está publicado en internet. En la nube la base es la de Render
(o Supabase, con el perfil `supabase`).

**Alternativa manual (sin blueprint):**

1. En Render: *New → Web Service* → conectar el repositorio de GitHub → *Runtime: Docker*.
2. *Environment Variables*: `SPRING_PROFILES_ACTIVE=supabase`, `SUPABASE_DB_HOST`, `SUPABASE_DB_USER`,
   `SUPABASE_DB_PASSWORD`, `JWT_SECRET`, `ENCRYPTION_KEY`, `URL_BASE` (la dirección que da Render) y, si se usan,
   `DNI_*`, `SMTP_*`, `NIUBIZ_*`, `VAPID_*`, `COMERCIO_RUC`. El `.env` nunca se sube.
3. *Health Check Path*: `/actuator/health`.
4. Render asigna el puerto con la variable `PORT`; la aplicación ya la lee (`server.port=${PORT:8080}`).

En el plan gratuito el servicio se duerme sin visitas y la primera petición tarda en despertarlo: para la demo en
clase es más seguro el `.jar` en la laptop.

## 7. Modo desarrollo (sin PostgreSQL)

```powershell
.\mvnw.cmd spring-boot:run
```

Usa H2 en memoria (modo PostgreSQL): los datos se pierden al detener la aplicación.

## 8. Probar el flujo completo en la demostración

1. Entra como **administrador** → Usuarios → «Simular inactividad» en el propietario.
2. Monitoreo → «Vencer plazo» de la alerta → «Ejecutar monitoreo ahora»: se abre el proceso.
3. En otra ventana privada entra al **portal del heredero** con `rosa@legadoseguro.pe` (código en pantalla),
   valida el DNI `07889900`, toma la selfie y confirma.
4. Como administrador: Monitoreo → «Terminar espera» → «Ejecutar monitoreo ahora»: el legado se libera.
5. Entra como **validador** (`validador@legadoseguro.pe`) y aprueba la cuenta bancaria.
6. Vuelve al portal de Rosa: ve la cuenta, sus indicaciones descifradas y el **paquete de orientación legal**.

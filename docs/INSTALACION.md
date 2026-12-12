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

Copia `.env.example` como `.env` y escribe al menos `DB_PASSWORD` (ver la tabla de abajo). Luego:

```powershell
java -jar target\legadoseguro-0.0.1-SNAPSHOT.jar
```

La aplicación usa PostgreSQL por defecto (`spring.profiles.default=postgres`); en la consola aparece
`Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`. Desde IntelliJ basta con ▶ en
`LegadoSeguroApplication`, sin configurar perfiles. Abrir <http://localhost:8080>. Para otro puerto: `--server.port=8081`.

### Archivo `.env` (claves)

La aplicación lee un archivo **`.env`** en la raíz del repositorio. La plantilla con todas las variables es
**`.env.example`**: cópiala como `.env` y reemplaza los valores `<...>`.
Está en `.gitignore`: **nunca se sube a GitHub**. También se pueden definir como variables de entorno.

| Variable | Obligatoria | Para qué |
|---|---|---|
| `DB_PASSWORD` | **Sí** | Contraseña de PostgreSQL |
| `DB_USER`, `DB_HOST`, `DB_PORT`, `DB_NAME` | No | Por defecto `postgres`, `localhost`, `5432`, `legadoseguro` |
| `JWT_SECRET` | Recomendada | Clave (mínimo 32 caracteres) con la que se firman los JWT |
| `ENCRYPTION_KEY` | Recomendada | Clave del cifrado AES-256-GCM. **No cambiarla** después de guardar datos |
| `DNI_PROVIDER`, `DNI_API_TOKEN` | No | Consulta de DNI (RENIEC) y RUC (SUNAT) con apiperu.dev (`apiperu`) o apis.net.pe |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM` | **Sí, para registrar cuentas** | Correo SMTP (códigos de verificación y avisos) |
| `BREVO_API_KEY` | **Sí en Render** | Envía el correo por la API web de Brevo (HTTPS). Si tiene valor, se usa en lugar de SMTP; el remitente sigue siendo `SMTP_FROM` |
| `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD`, `NIUBIZ_ENV` | No | Pasarela Niubiz (`test` = sandbox). Sin ellas, el pago se simula |
| `COMERCIO_RUC` | No | RUC que aparece en las boletas y facturas |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | No | Notificaciones push |
| `CORS_ORIGENES` | No | Orígenes que pueden llamar a la API desde un navegador (separados por comas) |
| `URL_BASE` | No | Dirección pública para el enlace «sigo aquí» del correo |

Los códigos de 6 dígitos llegan **solo por correo** (flujo real; nunca se muestran en pantalla). Por eso **SMTP es
necesario** para confirmar cuentas nuevas, recuperar la contraseña y entrar al portal del heredero o del validador.
Las cuentas de prueba `@legadoseguro.pe` no tienen buzón: para probar esos portales, poner un correo real.

**En Render el correo va por Brevo, no por SMTP.** El plan gratuito de Render bloquea los puertos 25, 465 y 587,
así que con solo `SMTP_*` el código nunca sale (en el log: «Couldn't connect to host … timeout»). Pasos:
crear una cuenta gratuita en brevo.com (300 correos al día), verificar como remitente el correo de `SMTP_FROM`
(*Senders, Domains & Dedicated IPs → Senders*), crear una clave en *SMTP & API → API keys* y ponerla en Render como
`BREVO_API_KEY`. En la laptop puede quedar vacía: ahí SMTP funciona.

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

**Publicada en:** https://legadoseguro.onrender.com (desde el 08/12/2026).

1. Subir el código a GitHub (Render despliega desde el repositorio, no desde la laptop). Render se instala en GitHub
   desde la cuenta **dueña** del repositorio; una colaboradora no puede autorizarlo.
2. En Render: *New → Blueprint* → elegir el repositorio y la rama `main`. Render lee `render.yaml`, crea la base
   `legadoseguro-bd` y la aplicación, y conecta una con otra (`DB_HOST`, `DB_USER`, `DB_PASSWORD`… se llenan solas).
3. Completar en el panel las variables marcadas para llenar a mano. Sin dejar vacías: `URL_BASE`
   (`https://legadoseguro.onrender.com`), `DNI_PROVIDER=apiperu`, `SMTP_PORT=587`, `NIUBIZ_ENV=test` y
   `VAPID_SUBJECT=mailto:<correo>`. `BREVO_API_KEY` y `SMTP_FROM` (necesarios: los códigos llegan solo por correo y Render bloquea SMTP). Opcionales: `DNI_API_TOKEN`, `NIUBIZ_*`, `VAPID_*`, `COMERCIO_RUC`.
   `JWT_SECRET` y `ENCRYPTION_KEY` las genera Render.
4. Agregar `LEGADOSEGURO_DEMO_PASSWORD` con una contraseña propia **antes del primer arranque**: la contraseña de
   `application.properties` es pública en GitHub. Las cuentas de demostración se crean una sola vez, con la base vacía.
5. Al terminar el primer despliegue (unos 7 minutos), abrir la dirección: las 39 tablas y los datos semilla se crean
   solos. `https://legadoseguro.onrender.com/actuator/health` debe responder `{"status":"UP"}`.
6. Respaldar la base de Render desde la laptop: `scripts\respaldo-bd.ps1 -Origen render` (ver
   `docs/PLAN_MANTENIMIENTO.md`, sección 1.4).

El PostgreSQL de la laptop **no** sirve para Render: no está publicado en internet. En la nube la base es la de Render
(o Supabase, con el perfil `supabase`).

**Alternativa manual (sin blueprint):**

1. En Render: *New → Web Service* → conectar el repositorio de GitHub → *Runtime: Docker*.
2. *Environment Variables*: `SPRING_PROFILES_ACTIVE=supabase`, `SUPABASE_DB_HOST`, `SUPABASE_DB_USER`,
   `SUPABASE_DB_PASSWORD`, `JWT_SECRET`, `ENCRYPTION_KEY`, `URL_BASE` (la dirección que da Render) y, si se usan,
   `DNI_*`, `SMTP_*`, `BREVO_API_KEY`, `NIUBIZ_*`, `VAPID_*`, `COMERCIO_RUC`. El `.env` nunca se sube.
3. *Health Check Path*: `/actuator/health`.
4. Render asigna el puerto con la variable `PORT`; la aplicación ya la lee (`server.port=${PORT:8080}`).

En el plan gratuito el servicio se duerme sin visitas y la primera petición tarda en despertarlo: para la demo en
clase es más seguro el `.jar` en la laptop.

## 7. Desde IntelliJ IDEA o con Maven

Abre la carpeta del proyecto en IntelliJ y ejecuta `LegadoSeguroApplication` con ▶ (o `.\mvnw.cmd spring-boot:run`
en la consola). Usa la misma base PostgreSQL del `.env`, así que lo registrado se conserva al reiniciar.

Las pruebas automáticas (`.\mvnw.cmd test`, 36 pruebas JUnit) usan su propia base H2 en memoria: no necesitan
PostgreSQL ni tocan los datos reales.

## 8. Probar el flujo completo en la demostración

1. Entra como **administrador** → Usuarios → «Simular inactividad» en el propietario.
2. Monitoreo → «Vencer plazo» de la alerta → «Ejecutar monitoreo ahora»: se abre el proceso.
3. Antes, como propietario, cambia el correo de Rosa (Mis herederos → Editar) y el del validador (Reglas) por correos
   reales tuyos. En otra ventana privada entra al **portal del heredero** con el correo de Rosa (el código llega a ese
   correo), valida el DNI `07889900`, toma la selfie y confirma.
4. Como administrador: Monitoreo → «Terminar espera» → «Ejecutar monitoreo ahora»: el legado se libera.
5. Entra como **validador** con su correo real (el código llega al correo) y aprueba la cuenta bancaria.
6. Vuelve al portal de Rosa: ve la cuenta, sus indicaciones descifradas y el **paquete de orientación legal**.

### Otras funciones para mostrar

| Función | Dónde | Qué comprobar |
|---|---|---|
| Portada pública | `http://localhost:8080/` sin sesión | Cómo funciona, seguridad, planes y contacto; «Ingresar» lleva al login y el logo del login vuelve a la portada |
| Notificaciones y app | Dashboard (o Notificaciones / portal del heredero) | «Activar notificaciones» → aceptar el permiso → «Enviar prueba»: llega una notificación al dispositivo |
| Mensaje póstumo en audio | Mensajes póstumos → 🎙 Audio | Grabar (máx. 1:30), escucharlo y guardarlo cifrado; el heredero lo escucha cuando se libera el legado |
| Caja con llave compartida | Mensajes póstumos → Caja con llave | El secreto se cifra en el navegador y la llave se reparte con Shamir (p. ej. 2 de 3) |
| Accesibilidad | Botón azul con la figura de persona (abajo a la derecha) | Tema oscuro, letra A+ / A−, alto contraste y «Escuchar esta pantalla» |
| Asistente virtual | Botón dorado con el globo de chat | Elegir un tema o escribir una pregunta (por ejemplo «herederos») |
| Ver contraseña | Cualquier campo de contraseña | El ojo muestra u oculta lo escrito |
| Planes | Portada y Suscripción | Básico (gratis, 1 heredero), Premium (S/ 9.90, 2) y Familiar (S/ 19.90, ilimitado) |
| Tarjeta de emergencia | Mis Herederos → «Tarjeta de emergencia» | Tarjeta imprimible con QR al portal del heredero |
| Comprobante en PDF | Suscripción → pagar → comprobante → «Descargar PDF» (y Admin → Planes y pagos) | Ticket de 80 mm; también llega adjunto al correo del pago |
| Textos legales | Pie de la portada: Términos (ES/EN) y Privacidad | También se leen dentro de la compra del plan |
| Saltar al contenido | Presionar Tab al abrir cualquier pantalla | Aparece el enlace «Saltar al contenido» |

> **IntelliJ IDEA 2024.1:** si todo el código aparece en rojo («Cannot resolve symbol 'springframework'»), el proyecto
> no se importó con el Maven del wrapper (3.10). En *Settings → Build Tools → Maven → Maven home path* elige
> **Bundled (Maven 3)** y luego *Reload All Maven Projects*. Desde la consola, `mvnw.cmd` funciona igual.

> **Los datos se conservan:** la aplicación siempre arranca con PostgreSQL (`spring.profiles.default=postgres`), también
> desde IntelliJ sin configurar perfiles. Si en la consola no aparece «Base de datos persistente», revisa `DB_PASSWORD`
> en el `.env` y que el servicio de PostgreSQL esté iniciado.

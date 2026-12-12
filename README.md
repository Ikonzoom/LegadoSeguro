# LegadoSeguro

**Plataforma de Gestión de Legado y Testamento Digital**

LegadoSeguro es una aplicación web que permite a una persona registrar sus activos digitales, designar a sus beneficiarios y definir las condiciones bajo las cuales esa información será liberada cuando ya no pueda gestionarla. La plataforma verifica la actividad del propietario, coordina el proceso de liberación con notificaciones y confirmaciones, y mantiene un registro de auditoría de cada acción.

> LegadoSeguro no ejecuta operaciones financieras ni entrega credenciales bancarias. Para activos financieros genera un **Paquete de Orientación Legal** que indica al beneficiario el procedimiento a seguir ante las entidades competentes.

---

## Información académica

| | |
|---|---|
| **Universidad** | Universidad Tecnológica del Perú (UTP) |
| **Carrera** | Ingeniería de Sistemas e Informática |
| **Curso** | Curso Integrador I: Sistemas - Software |
| **Docente** | Dr. Johan Max Alexander Lopez Heredia |
| **Período** | 2026-II |

### Integrantes

| Integrante | GitHub |
|---|---|
| Angeles Méndez, Kiara Delina | [@aakiaradelina-boop](https://github.com/aakiaradelina-boop) |
| Pardo Acosta, Katheryn Stephany | [@KatherynPardo](https://github.com/KatherynPardo) |

---

## Módulos del sistema

| Módulo | Propósito |
|---|---|
| **M1.** Autenticación, Roles y Verificación de Identidad | Gestionar el acceso y la verificación de identidad |
| **M2.** Gestión de Activos Digitales | Registrar, clasificar y administrar activos digitales |
| **M3.** Gestión de Herederos y Validador Externo | Designar beneficiarios y un validador externo |
| **M4.** Reglas de Liberación y Monitoreo de Inactividad | Establecer condiciones de liberación y verificar la actividad del propietario |
| **M5.** Proceso de Liberación (Orquestación BPM) | Coordinar las etapas del proceso de liberación |
| **M6.** Orientación Legal | Generar orientación para procedimientos con activos financieros |
| **M7.** Notificaciones | Comunicar las acciones y cambios relevantes del proceso |
| **M8.** Auditoría y Reportes | Registrar acciones y brindar información administrativa |
| **M9.** Suscripciones y Pagos | Gestionar planes y pagos dentro del alcance académico |
| **M10.** Administración y Gestión de Disputas | Gestionar tareas administrativas, objeciones y reportes |

---

## Tecnologías

| Capa | Tecnología |
|---|---|
| Modelo (M) | Entidades JPA de las 39 tablas, Spring Data JPA (patrón DAO) y servicios con las reglas de negocio |
| Vista (V) | Thymeleaf + HTML5, CSS3, Bootstrap 5 y JavaScript: 42 vistas con un mismo sistema de diseño, portada pública (landing) y diseño adaptable al celular |
| Controlador (C) | Spring MVC (`@Controller`) — Java 21, Spring Boot 4 |
| Base de datos | PostgreSQL 17 (persistente, siempre por defecto); H2 en memoria solo para las pruebas JUnit |
| Seguridad | Spring Security con **JWT y sin sesiones** (`STATELESS`): token HS256 con el rol, en cookie HttpOnly (páginas) o `Authorization: Bearer` (API); BCrypt, 4 roles, CSRF con cookie, CORS (`config/CorsConfig`), logout que revoca el token; datos sensibles cifrados con AES-256-GCM |
| Integraciones | RENIEC y SUNAT (apiperu.dev), Niubiz (pasarela de pago, sandbox), correo (SMTP o la API de Brevo en Render), notificaciones push (VAPID) y app instalable (PWA) |
| En el navegador | Detector de rostros de la selfie (MediaPipe); caja con llave compartida (AES-GCM + Shamir); mensajes póstumos en carta o audio (grabación con el micrófono); asistente virtual; accesibilidad (tema claro u oscuro, tamaño de letra, alto contraste y lectura en voz alta); tarjeta «Notificaciones y app» (activar, enviar prueba, instalar); botón para mostrar u ocultar contraseñas; tarjeta de emergencia con código QR |
| Librerías del sílabo | Apache POI (Excel), Google Guava (límite de intentos por minuto), Apache Commons Lang, Logback (logs), OpenPDF (comprobante en PDF) |
| Documentación de la API | Swagger (springdoc-openapi), solo administrador |
| Pruebas | JUnit 5, Mockito, Spring Security Test (MockMvc) |
| Despliegue | Maven → `.jar` ejecutable con Tomcat embebido |
| Control de versiones | Git y GitHub |

La aplicación sigue el patrón **Modelo-Vista-Controlador (MVC)**: `model/` + `dao/` + `service/` (Modelo), `templates/` (Vista) y `controller/` (Controlador).

### Roles

| Rol | Qué hace | Cómo entra |
|---|---|---|
| PROPIETARIO | Registra activos, herederos, regla y mensajes; ve procesos, plan y reportes | Correo y contraseña (`/login`) |
| ADMINISTRADOR | Usuarios, auditoría, planes, documentos, fallecimientos, objeciones, reclamos y monitoreo | Correo y contraseña (`/login`) |
| BENEFICIARIO (heredero) | Valida su identidad, confirma u objeta, reúne documentos y recibe el legado | Código de 6 dígitos a su correo (`/portal/ingreso`) |
| VALIDADOR externo | Aprueba o rechaza la entrega de los activos financieros | Código de 6 dígitos a su correo (`/validador/ingreso`) |

### Cómo ejecutarlo en tu computadora

Requisitos: **Java 21 (JDK)**, **PostgreSQL 17** e **IntelliJ IDEA** (o solo la consola). La aplicación siempre usa PostgreSQL:
lo que se registra se conserva al reiniciar.

1. **Clonar** el repositorio y abrir la carpeta (la que tiene `pom.xml`) en IntelliJ.
2. **Crear la base de datos** (pide la contraseña del usuario `postgres`):
   ```powershell
   & "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE legadoseguro;"
   ```
   Las 39 tablas y los datos de demostración se crean solos al primer arranque.
3. **Poner las claves:** copiar [`.env.example`](.env.example) como **`.env`** (misma carpeta) y reemplazar los valores `<...>`.
   Solo **`DB_PASSWORD`** (la contraseña de tu PostgreSQL) es obligatoria; las demás activan correo, consulta de DNI,
   notificaciones push y Niubiz. El `.env` no se sube a GitHub.
4. **Ejecutar** `LegadoSeguroApplication` con ▶ en IntelliJ (o `.\mvnw.cmd spring-boot:run`) y abrir <http://localhost:8080>.
   En la consola debe aparecer `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.

> **IntelliJ 2024.1:** si el código aparece en rojo («Cannot resolve symbol 'springframework'»), en
> *Settings → Build Tools → Maven → Maven home path* elige **Bundled (Maven 3)** y pulsa *Reload All Maven Projects*.

Cuentas de demostración: `admin@legadoseguro.pe` y `propietario@legadoseguro.pe` (contraseña en `legadoseguro.demo.password`
de `application.properties`). Herederos de prueba: `lucia@legadoseguro.pe` y `rosa@legadoseguro.pe`; validador:
`validador@legadoseguro.pe`. Los códigos de 6 dígitos llegan solo por correo: para entrar a esos portales, poner antes
un correo real (y configurar SMTP en el `.env`; en Render, `BREVO_API_KEY`).

Más detalle: [docs/INSTALACION.md](docs/INSTALACION.md) (`.jar` fuera del IDE, variables, demo) ·
Postman: [docs/postman/LegadoSeguro.postman_collection.json](docs/postman/LegadoSeguro.postman_collection.json) ·
Mantenimiento: [docs/PLAN_MANTENIMIENTO.md](docs/PLAN_MANTENIMIENTO.md) · Pruebas automáticas (JUnit): `.\mvnw.cmd test`.

---

## Estructura del repositorio

```
LegadoSeguro/
├── README.md
├── pom.xml, mvnw, mvnw.cmd                     → Maven (dependencias, pruebas y empaquetado)
├── Dockerfile, render.yaml                     → Despliegue opcional en la nube (Render)
├── scripts/                                    → Respaldo, restauración, revisión de logs e inicio (PowerShell)
├── docs/
│   ├── U1-planificacion/                       → Lean Canvas, requerimientos, informe PMBOK y Gantt
│   ├── U2-diseno/                              → BPMN, base de datos (MER, script) y UX/UI (Figma)
│   ├── U3-arquitectura/                        → Diagrama de arquitectura MVC
│   ├── informe/                                → Informe del Integrador (Markdown) y capturas
│   ├── postman/                                → Colección de la API con JWT
│   ├── INSTALACION.md                          → Instalación, despliegue y guion de la demo
│   └── PLAN_MANTENIMIENTO.md                   → Respaldos, actualizaciones, logs y monitoreo
└── src/
    ├── main/java/com/legadoseguro/
    │   ├── config/       → SecurityConfig, CorsConfig, correo, Swagger y datos iniciales
    │   ├── security/     → Emisión, lectura y revocación del JWT
    │   ├── controller/   → Controladores de páginas (Spring MVC) y api/ (REST con JWT)
    │   ├── dao/          → Repositorios Spring Data JPA (patrón DAO)
    │   ├── dto/          → Objetos de entrada y salida
    │   ├── model/        → Entidades JPA
    │   ├── service/      → Reglas de negocio de los 10 módulos
    │   └── util/         → Cifrado AES-256-GCM, IP y límite de intentos
    ├── main/resources/
    │   ├── templates/    → Vistas Thymeleaf (la V del MVC)
    │   ├── static/       → CSS (app.css + paginas/), JavaScript, iconos y PWA
    │   └── application*.properties → PostgreSQL (por defecto), Supabase y SQL Server
    └── test/java/        → 34 pruebas JUnit 5 + Mockito + MockMvc
```

Para más detalle de la documentación, ver [docs/README.md](docs/README.md).

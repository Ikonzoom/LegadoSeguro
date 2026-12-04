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
| Vista (V) | Thymeleaf + HTML5, CSS3, Bootstrap 5 y JavaScript (selfie con la cámara) |
| Controlador (C) | Spring MVC (`@Controller`) — Java 21, Spring Boot 4 |
| Base de datos | PostgreSQL 17 (H2 en memoria para desarrollo y pruebas) |
| Seguridad | Spring Security con **JWT y sin sesiones** (`STATELESS`): token HS256 con el rol, en cookie HttpOnly (páginas) o `Authorization: Bearer` (API); BCrypt, 4 roles, CSRF con cookie, CORS (`config/CorsConfig`), logout que revoca el token; datos sensibles cifrados con AES-256-GCM |
| Integraciones | RENIEC y SUNAT (apiperu.dev), Niubiz (pasarela de pago, sandbox), correo SMTP, notificaciones push (VAPID) y app instalable (PWA) |
| En el navegador | Validación de rostro de la selfie con MediaPipe; caja con llave compartida (AES-GCM + Shamir); asistente virtual |
| Librerías del sílabo | Apache POI (Excel), Google Guava (límite de intentos por minuto), Apache Commons Lang, Logback (logs) |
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

### Cómo ejecutarlo

Guía completa (PostgreSQL, `.jar`, archivo `.env`): [docs/INSTALACION.md](docs/INSTALACION.md).
Pruebas de la API con JWT en Postman: importar [docs/postman/LegadoSeguro.postman_collection.json](docs/postman/LegadoSeguro.postman_collection.json).
Plan de mantenimiento y monitoreo (respaldos, actualizaciones, revisión de errores): [docs/PLAN_MANTENIMIENTO.md](docs/PLAN_MANTENIMIENTO.md),
con los scripts de `scripts/`. Despliegue opcional en la nube con el `Dockerfile` (Render/Railway). Rápido, con H2 en memoria y sin instalar nada:

```powershell
.\mvnw.cmd spring-boot:run
```

Cuentas de demostración: `admin@legadoseguro.pe` y `propietario@legadoseguro.pe` (contraseña en `legadoseguro.demo.password`). Herederos de prueba: `lucia@legadoseguro.pe` y `rosa@legadoseguro.pe`; validador: `validador@legadoseguro.pe`. Pruebas: `.\mvnw.cmd test`.

---

## Estructura del repositorio

```
LegadoSeguro/
├── README.md
├── docs/
│   ├── U1-planificacion/
│   │   ├── Modelo-Canvas/                      → Lean Canvas
│   │   ├── Req.-Funcionales-y-no-funcionales/  → Requerimientos por módulo
│   │   └── PMBOK/                              → Informe de gestión y Diagrama de Gantt
│   ├── U2-diseno/
│   │   ├── BPM/                                → Diagramas BPMN
│   │   ├── Base-de-Datos/                      → MER, modelo relacional y script SQL
│   │   └── UX-UI/                              → Boceto y prototipos en Figma
│   └── U3-arquitectura/
│       └── diagrama-mvc.pdf                    → Arquitectura MVC
├── pom.xml                                     → Dependencias Maven
└── src/
    ├── main/java/com/legadoseguro/
    │   ├── config/       → Configuración (BCrypt, datos iniciales)
    │   ├── controller/   → Controladores REST
    │   ├── dao/          → Repositorios de acceso a datos
    │   ├── dto/          → Objetos de entrada y salida de la API
    │   ├── model/        → Entidades del sistema
    │   ├── service/      → Reglas de negocio
    │   └── view/         → (la vista vive en Angular)
    ├── main/resources/   → application.properties (H2 y SQL Server)
    └── test/java/        → Pruebas JUnit
```

Para más detalle de la documentación, ver [docs/README.md](docs/README.md).

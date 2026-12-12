[[CARATULA]]

[[INDICE]]

# CAPÍTULO I. INICIO

## 1.1. Introducción

LegadoSeguro es una plataforma web para la gestión del legado digital de una persona. Permite que el propietario organice sus activos digitales, designe a sus beneficiarios y establezca las condiciones bajo las cuales esa información será entregada cuando ya no pueda gestionarla. La literatura sobre sucesión digital reconoce desafíos relacionados con el acceso, la privacidad, la sucesión y la regulación de estos bienes (McKinnon, 2011; Szwajdler, 2023), así como con el uso de los datos de personas fallecidas (Matsui, 2022; Zaldívar Martínez et al., 2026).

En el Curso Integrador I la solución se construyó como una aplicación web con arquitectura Modelo-Vista-Controlador (MVC) sobre Spring Boot, con autenticación mediante JSON Web Token (JWT), autorización por roles y base de datos PostgreSQL. El presente informe describe la planificación, la ejecución, el monitoreo, el cierre, los recursos y el plan de postventa del proyecto, e incluye en los anexos las evidencias del sistema en funcionamiento.

El propósito de LegadoSeguro es facilitar una gestión organizada y segura del legado digital, sin sustituir los procedimientos legales que correspondan a cada tipo de activo.

## 1.2. Problemática

Las personas administran cada vez más información mediante medios digitales, como fotografías, documentos, cuentas y otros recursos. Sin una planificación previa, esta información puede quedar inaccesible o generar dificultades para familiares o personas designadas.

El análisis inicial identificó tres problemas principales: la ausencia de planificación para la vida digital, el uso de medios poco seguros para compartir información sensible y el desconocimiento de los procedimientos que corresponden a determinados activos, especialmente los financieros.

## 1.3. Objetivos

**Objetivo general.** Desarrollar una aplicación web que permita al propietario organizar su legado digital y que coordine, de forma segura y auditable, su entrega a los beneficiarios designados.

**Objetivos específicos.**

- Implementar el registro de activos digitales, beneficiarios, validador externo y reglas de liberación, con la información sensible cifrada.
- Proteger el acceso mediante autenticación con JWT, contraseñas con BCrypt y autorización por cuatro roles.
- Automatizar el monitoreo de inactividad del propietario y el proceso de liberación con sus etapas de confirmación, espera, objeción y entrega.
- Generar orientación legal para los activos financieros, sin entregar credenciales ni ejecutar operaciones financieras.
- Desplegar la aplicación fuera del entorno de desarrollo y documentar un plan de mantenimiento con respaldos, actualizaciones y revisión de errores.

# CAPÍTULO II. PLANIFICACIÓN

## 2.1. Planificación del proyecto

La planificación de LegadoSeguro tomó como referencia los contenidos del curso y el enfoque de dirección de proyectos del PMBOK (Project Management Institute [PMI], 2021). Se consideraron el Modelo Canvas, la identificación del problema y de los usuarios, el levantamiento de requerimientos, la definición del alcance, el Diagrama de Gantt y la estimación de costos. El proyecto se organizó de manera progresiva:

**Problema → usuarios y necesidades → solución → alcance → requerimientos → diseño → desarrollo → pruebas → despliegue → mantenimiento.**

El **Modelo Canvas** sintetiza el problema, la solución, la propuesta de valor, los segmentos, los canales, los recursos, los socios, los costos y los ingresos; se presenta en el **Anexo A**. La planificación temporal de las 18 semanas se presenta en el **Diagrama de Gantt** del **Anexo B**.

### Levantamiento de necesidades

Los requerimientos funcionales y no funcionales del **Anexo C** se formularon a partir de las necesidades identificadas en el análisis inicial y sirvieron de base para el diseño de procesos (BPMN), del modelo de datos y de la interfaz. La validación de los requerimientos con usuarios potenciales y la revisión de las consideraciones jurídicas por un profesional del derecho forman parte del seguimiento del proyecto.

## 2.2. Alcance

### Alcance incluido

El proyecto comprende una plataforma web para registrar y administrar usuarios, activos digitales y beneficiarios; configurar condiciones de liberación; verificar la actividad del propietario; gestionar notificaciones y confirmaciones; ejecutar el proceso de liberación; mantener registros de auditoría; administrar objeciones y reportes de fallecimiento; gestionar suscripciones y pagos en ambiente de prueba; y generar orientación legal para los activos financieros.

### Alcance no incluido

El proyecto no contempla acceso directo a cuentas bancarias, transferencia de fondos, almacenamiento de credenciales bancarias para su entrega, validación notarial o judicial real de una declaratoria de herederos, aplicación móvil nativa ni conexión institucional directa con los sistemas del RENIEC. La consulta de datos de DNI y RUC se realiza mediante un servicio de terceros (apiperu.dev) y la aplicación puede instalarse en el celular como aplicación web progresiva (PWA), sin ser una aplicación nativa.

### Principio de seguridad y alcance financiero

LegadoSeguro no ejecuta operaciones financieras ni entrega credenciales bancarias. Para los activos financieros, la plataforma gestiona la información declarada y genera un **Paquete de Orientación Legal** que indica al beneficiario el procedimiento a seguir ante la entidad competente, con referencia a la información pública de la Superintendencia de Banca, Seguros y AFP (SBS, 2026). Este alcance deberá revisarse con un profesional legal antes de usar la solución en un entorno real.

## 2.3. Equipo del proyecto

El proyecto fue desarrollado por:

- **Ángeles Méndez Kiara Delina**
- **Pardo Acosta Katheryn Stephany**

Ambas integrantes participaron en las actividades de análisis, diseño, desarrollo, pruebas, documentación y seguimiento, según las necesidades de cada etapa.

## 2.4. Costos

Los costos son referenciales y tienen finalidad académica. Los valores reales dependen del proveedor, del consumo, de las características del servicio y de las condiciones de contratación. La Tabla 1 muestra los servicios que finalmente utiliza la aplicación.

Tabla: Costos referenciales de los servicios utilizados
| Categoría | Servicio utilizado | Referencia de costo |
|---|---|---|
| Servidor de aplicación | Equipo propio (local) o Render | S/ 0 en el entorno local; Render ofrece un plan gratuito para pruebas y planes pagados según capacidad |
| Base de datos | PostgreSQL 17 | S/ 0 (software libre); en la nube, según el plan del proveedor |
| Dominio y SSL/TLS | Dominio web y certificado | Dominio con costo anual según el registrador; certificado S/ 0 con Let's Encrypt |
| Correo | SMTP en la laptop y API de Brevo en Render (plan gratuito: 300 correos al día) | S/ 0 dentro de los límites de envío |
| Identidad (DNI y RUC) | apiperu.dev | Según el plan contratado y el número de consultas |
| Pagos | Niubiz (botón de pago web) | Ambiente de pruebas sin costo; en producción, comisión por transacción según contrato |
| Validación de rostro | MediaPipe (en el navegador) | S/ 0 (biblioteca de código abierto) |
| Notificaciones push | Web Push con claves VAPID | S/ 0 |
| Mantenimiento | Soporte y actualizaciones | Según las horas dedicadas |
| Recursos propios | Laptops, internet y conectividad | Recursos del equipo |

El costo humano se considera **costo de oportunidad**, debido al carácter académico del proyecto.

## 2.5. Módulos del sistema

LegadoSeguro se organiza en diez módulos funcionales. Los requerimientos de cada módulo se presentan en el **Anexo C** y lo implementado en cada uno se resume en la sección 3.7.

Tabla: Módulos del sistema
| Módulo | Propósito |
|---|---|
| **M1. Autenticación, Roles y Verificación de Identidad** | Gestionar el acceso y la verificación de identidad. |
| **M2. Gestión de Activos Digitales** | Registrar, clasificar y administrar activos digitales. |
| **M3. Gestión de Herederos y Validador Externo** | Designar beneficiarios y, cuando corresponda, un validador externo. |
| **M4. Reglas de Liberación y Monitoreo de Inactividad** | Establecer condiciones de liberación y verificar la actividad del propietario. |
| **M5. Proceso de Liberación (Orquestación BPM)** | Coordinar las etapas del proceso de liberación. |
| **M6. Orientación Legal** | Generar orientación para procedimientos externos relacionados con activos financieros. |
| **M7. Notificaciones** | Comunicar las acciones y cambios relevantes del proceso. |
| **M8. Auditoría y Reportes** | Registrar acciones relevantes y proporcionar información administrativa. |
| **M9. Suscripciones y Pagos** | Gestionar los planes y pagos dentro del alcance académico. |
| **M10. Administración y Gestión de Disputas** | Gestionar tareas administrativas, objeciones y reportes sujetos a revisión. |

## 2.6. Consideraciones y restricciones

La información administrada es sensible, por lo que la aplicación aplica control de acceso por roles (International Business Machines [IBM], 2025; Kuhn, 1997), almacenamiento seguro de contraseñas, cifrado de la información sensible que necesita recuperarse y registro de las acciones críticas, en línea con la Ley N.° 29733 de Protección de Datos Personales y su reglamento (Congreso de la República del Perú, 2011; Ministerio de Justicia y Derechos Humanos del Perú, 2024).

El proyecto tiene carácter académico. Las integraciones externas usan ambientes de prueba (Niubiz) o servicios disponibles para fines académicos. No se asume acceso directo a sistemas institucionales ni convenios con entidades.

# CAPÍTULO III. EJECUCIÓN

## 3.1. Enfoque de ejecución

La ejecución se desarrolló de manera progresiva, a partir de los requerimientos, los diagramas BPMN y el modelo de datos de la etapa de diseño. El desarrollo se organizó por módulos y dependencias, con pruebas durante el proceso. Se aplicaron los conceptos del sílabo: arquitectura MVC, patrón DAO, principios SOLID, pruebas unitarias con JUnit y uso de librerías Java (Apache POI, Google Guava, Apache Commons y Logback).

## 3.2. Arquitectura implementada

La aplicación sigue el patrón **Modelo-Vista-Controlador (MVC)** de Spring MVC, organizado en capas (Figura 1). El navegador solicita una página; el **controlador** recibe la petición, invoca a los **servicios** con las reglas de negocio, estos usan los **repositorios DAO** (Spring Data JPA) para leer o guardar las **entidades** en PostgreSQL, y el controlador devuelve una **vista** Thymeleaf con los datos. Además, la aplicación expone una API REST en `/api/**`, protegida con JWT, para probarla desde Postman.

[[ARQUITECTURA]]

Tabla: Correspondencia entre el patrón MVC y los paquetes del proyecto
| Capa MVC | Paquete o carpeta | Contenido |
|---|---|---|
| Modelo | `model/` | 38 entidades JPA que representan las tablas de la base de datos |
| Modelo (acceso a datos) | `dao/` | 38 repositorios Spring Data JPA (patrón DAO) |
| Modelo (negocio) | `service/` | 29 servicios con las reglas de negocio (activos, herederos, reglas, liberación, pagos, etc.) |
| Vista | `templates/` | 42 vistas Thymeleaf con Bootstrap 5, organizadas por rol (incluye la portada pública) |
| Controlador | `controller/` y `controller/api/` | 22 controladores de páginas y 4 controladores de la API REST |
| Configuración | `config/` | `SecurityConfig`, `CorsConfig` y la configuración de correo, Swagger y datos iniciales |
| Seguridad | `security/` | Emisión, lectura y revocación del JWT |

El detalle de la estructura del código se presenta en el **Anexo D**.

## 3.3. Tecnologías utilizadas

Tabla: Tecnologías utilizadas
| Tecnología | Uso |
|---|---|
| Java 21 (LTS) | Lenguaje de la aplicación |
| Spring Boot 4.1 y Spring MVC (VMware Tanzu, 2026a) | Estructura de la aplicación, controladores y servidor Tomcat embebido |
| Thymeleaf 3.1, HTML5, CSS3, Bootstrap 5.3 y JavaScript | Vistas e interfaz adaptable |
| Spring Data JPA (Hibernate) | Repositorios DAO y persistencia |
| PostgreSQL 17 | Base de datos del sistema |
| H2 (modo PostgreSQL) | Base de datos en memoria para desarrollo y pruebas |
| Spring Security (VMware Tanzu, 2026b), OAuth2 Resource Server y JWT (HS256) | Autenticación sin sesiones y autorización por roles |
| BCrypt y AES-256-GCM | Contraseñas y cifrado de datos sensibles |
| Maven (Maven Wrapper) | Dependencias, pruebas y empaquetado del `.jar` |
| JUnit 5, Mockito y Spring Security Test | Pruebas unitarias y de integración |
| Apache POI | Reportes en Excel |
| Google Guava | Límite de intentos por minuto y caché de tokens revocados |
| Apache Commons Lang | Utilidades de texto |
| Logback | Registro de eventos en archivo con rotación de 30 días |
| Spring Boot Actuator | Salud y métricas del sistema |
| Swagger (springdoc-openapi) y Postman | Documentación y pruebas de la API |
| Git y GitHub | Control de versiones y trabajo en equipo |
| Docker y Render | Despliegue opcional en la nube (`Dockerfile` y `render.yaml`) |

## 3.4. Base de datos

La aplicación usa **PostgreSQL 17** como gestor relacional (PostgreSQL Global Development Group, 2026). El modelo comprende **39 tablas**: usuarios, roles, activos digitales, tipos de activo, entidades financieras, beneficiarios, validadores externos, reglas de liberación, procesos de liberación, confirmaciones, documentos de herederos, orientación legal, notificaciones, auditoría, planes, suscripciones, pagos, comprobantes, objeciones, reportes de fallecimiento y reclamos, entre otras.

Java se conecta mediante JDBC a través de Spring Data JPA. Las tablas se crean y actualizan desde las entidades (`ddl-auto=update`) y, al iniciar por primera vez, la clase `DatosIniciales` carga los catálogos (roles, tipos de activo, bancos, requisitos documentales, planes, series de comprobantes y guías legales). Las contraseñas se guardan con BCrypt y los datos sensibles (como los datos de acceso de un activo) se cifran con AES-256-GCM (Dworkin, 2007). Para el desarrollo y las pruebas automáticas se usa H2 en memoria en modo PostgreSQL, sin necesidad de instalar el gestor.

## 3.5. Autenticación y autorización

El acceso se protege con **Spring Security** y **JSON Web Token** (Jones et al., 2015), **sin sesiones** en el servidor (`SessionCreationPolicy.STATELESS`):

- Al iniciar sesión, el servidor valida el correo y la contraseña (BCrypt) y emite un token firmado con HS256 que contiene el correo, el rol y la fecha de expiración (8 horas para las cuentas y 4 horas para los portales).
- En las páginas, el token viaja en una cookie `HttpOnly`; en la API, en la cabecera `Authorization: Bearer`. La API no acepta la cookie.
- Al cerrar sesión, el token se revoca por su identificador (`jti`), por lo que ya no puede reutilizarse.
- Los formularios se protegen contra CSRF y la API admite orígenes configurados en `config/CorsConfig`.
- Las rutas se autorizan por rol en `config/SecurityConfig`; una ruta sin token redirige al ingreso (páginas) o responde 401 (API), y un rol sin permiso recibe 403.

Tabla: Roles del sistema
| Rol | Qué hace | Cómo ingresa |
|---|---|---|
| PROPIETARIO | Registra activos, herederos, regla de liberación y mensajes; ve procesos, plan y reportes | Correo y contraseña |
| ADMINISTRADOR | Gestiona usuarios, auditoría, planes, documentos, fallecimientos, objeciones, reclamos y monitoreo | Correo y contraseña |
| BENEFICIARIO | Valida su identidad, confirma u objeta, reúne documentos y recibe el legado | Código de 6 dígitos enviado a su correo |
| VALIDADOR | Aprueba o rechaza la entrega de los activos financieros | Código de 6 dígitos enviado a su correo |

La matriz completa de roles y permisos se presenta en el **Anexo E**.

## 3.6. Integraciones externas

Tabla: Integraciones implementadas
| Integración | Uso en la aplicación |
|---|---|
| apiperu.dev (DNI y RUC) | Completa los nombres del usuario a partir del DNI (RENIEC) y los datos de la empresa a partir del RUC (SUNAT) |
| Niubiz (ambiente de pruebas) | Pago de la suscripción Premium con el botón de pago web; la tarjeta se ingresa en el formulario de Niubiz y no se almacena en la aplicación |
| Correo (SMTP o Brevo) | Códigos de verificación (solo llegan por correo), avisos del proceso y comprobantes. En Render se envía por la API web de Brevo porque su plan gratuito bloquea los puertos SMTP |
| Notificaciones push (VAPID) y PWA | Avisos en el celular o la computadora, con una tarjeta para activarlos, enviar una prueba y desactivarlos, y aplicación instalable |
| Mensajes póstumos en audio | El propietario graba un audio de hasta un minuto y medio en el navegador (MediaRecorder); se guarda cifrado con AES-256-GCM y el heredero lo escucha al liberarse el legado |
| Detector de rostros (MediaPipe) | Verifica en el navegador que la selfie del heredero contenga un rostro antes de enviarla a revisión (Google, 2026) |
| Caja con llave compartida | El propietario cifra un mensaje en el navegador (AES-GCM) y divide la llave entre sus herederos con el esquema de Shamir (1979) |
| Asistente de ayuda | Responde preguntas frecuentes sobre el uso de la plataforma a partir de una guía de 12 temas |

Las claves de estos servicios se guardan en un archivo `.env` que no se sube al repositorio.

## 3.7. Desarrollo por módulos

Tabla: Funcionalidades implementadas por módulo
| Módulo | Implementado |
|---|---|
| M1 | Registro con verificación por código (llega solo al correo, nunca se muestra en pantalla; al confirmarlo la sesión se inicia sola, sin volver a escribir los datos), DNI y celular de 9 dígitos obligatorios y un DNI por cuenta, validación de cada campo al instante, consulta de DNI, inicio y cierre de sesión con JWT, recuperación de contraseña, 4 roles e ingreso por código para herederos y validador |
| M2 | Registro, edición, historial y eliminación de activos digitales por tipo y sensibilidad, con datos de acceso cifrados y asociación a herederos |
| M3 | Registro de herederos y del validador externo (sin DNI repetido; verificación opcional del correo con una casilla, como en JS, y código enviado sin recargar la página; aviso si un correo verificado cambia), cupos del plan a la vista, requisitos documentales por tipo de activo y revisión de documentos |
| M4 | Regla de liberación (días de inactividad y espera), botón «Sigo aquí» y monitoreo automático cada hora |
| M5 | Proceso con estados DETECTADO, EN_CONFIRMACION, EN_ESPERA, LIBERADO y CANCELADO; confirmación de herederos, validación de identidad con selfie y entrega de activos |
| M6 | Paquete de orientación legal por activo financiero, con la entidad a la que debe acudir el heredero y los documentos requeridos |
| M7 | Bandeja de notificaciones, correos con el diseño de la marca (HTML) y notificaciones push, con prueba de envío desde el dashboard |
| M8 | Auditoría con usuario, acción, fecha e IP; reportes en Excel e historial |
| M9 | Planes Básico (gratis, 1 heredero), Premium (S/ 9.90, 2 herederos) y Familiar (S/ 19.90, ilimitado); con el plan lleno, «Designar heredero» ofrece mejorar el plan; membresía mensual, pago con Niubiz (pruebas) y comprobante de ejemplo en PDF (ticket de 80 mm), enviado por correo al aprobarse el pago |
| M10 | Panel de administración: usuarios, reportes de fallecimiento, objeciones, reclamaciones y monitoreo |

La interfaz sigue un mismo sistema de diseño (colores, tipografía Inter, tarjetas y tablas) en todas las pantallas e incluye una portada pública con la explicación del servicio, la seguridad y los planes. Las 14 tablas de los cuatro roles comparten un mismo diseño: cabecera en banda, el dato principal arriba y el secundario debajo, fecha y hora separadas, estados como etiquetas de color y las acciones de demostración en un menú «Pruebas». Es adaptable al celular: el menú lateral se convierte en un menú desplegable y las tablas se muestran como tarjetas. Incluye opciones de accesibilidad (tema claro u oscuro, tamaño de letra, alto contraste y lectura de la pantalla en voz alta) y un botón para mostrar u ocultar las contraseñas. Además, el propietario puede imprimir una tarjeta de emergencia con un código QR al portal del heredero, y la plataforma publica sus términos y condiciones (en español e inglés) y su política de privacidad conforme a la Ley N.° 29733. Las capturas de pantalla de la aplicación en funcionamiento se presentan en el **Anexo H**.

## 3.8. Despliegue

La aplicación se ejecuta fuera del IDE como un archivo `.jar` con el servidor Tomcat embebido y PostgreSQL. Los pasos documentados en `docs/INSTALACION.md` son:

1. Instalar Java 21 y PostgreSQL 17, y crear la base de datos `legadoseguro`.
2. Configurar la contraseña de la base con `scripts/configurar-postgres.ps1` y las demás claves en el archivo `.env`.
3. Compilar y empaquetar con `mvnw.cmd clean package`.
4. Ejecutar `java -jar target/legadoseguro-*.jar --spring.profiles.active=postgres`.
5. Comprobar que `/actuator/health` responde `UP` e ingresar por `/login`.

El repositorio incluye además un `Dockerfile` en dos etapas y el archivo `render.yaml`, que permiten desplegar la aplicación y su base PostgreSQL en Render. Con ellos, la aplicación se publicó en https://legadoseguro.onrender.com (plan gratuito); su base se respalda desde la laptop con `respaldo-bd.ps1 -Origen render`, porque ese plan no incluye respaldos.

# CAPÍTULO IV. MONITOREO

## 4.1. Monitoreo del proyecto

El avance real se comparó con las actividades del Diagrama de Gantt (Anexo B) y con los hitos del curso (APF1, APF2, APF3 y PROY). En cada revisión se verificaron las actividades cumplidas, los problemas encontrados y las tareas pendientes.

## 4.2. Control de versiones y coordinación

El código se mantiene en el repositorio de GitHub **Ikonzoom/LegadoSeguro**. El desarrollo de la versión Spring Boot se trabajó en la rama `feature/backend-base` y se propuso su integración a la rama principal (`main`) mediante un *pull request* para la revisión del equipo. El archivo `.gitignore` excluye las claves (`.env`), los registros y los respaldos. La coordinación se realizó mediante reuniones breves y seguimiento de tareas.

## 4.3. Calidad y pruebas

La calidad se controló con tres tipos de pruebas:

- **Pruebas automatizadas:** 36 pruebas con JUnit 5, Mockito y MockMvc, que se ejecutan con `mvnw.cmd test` y pasan en su totalidad (Anexo G).
- **Pruebas de la API:** colección de Postman con el inicio de sesión, el uso del token y los casos 401 y 403 (Anexo F).
- **Pruebas funcionales:** recorrido completo de cada rol en el navegador sobre PostgreSQL, desde el registro hasta la entrega del legado (Anexo H).

## 4.4. Monitoreo del sistema

El sistema se vigila con:

- Una tarea programada (`MonitoreoService`) que cada hora revisa la inactividad de los propietarios y avanza los procesos de liberación.
- Spring Boot Actuator: `/actuator/health` (salud) y `/actuator/metrics` (métricas, solo administrador).
- El registro de eventos de Logback en `logs/legadoseguro.log` y el script `scripts/revisar-logs.ps1`, que resume los errores y avisos.
- La auditoría en la base de datos, consultable desde el panel de administración.

# CAPÍTULO V. CIERRE

## 5.1. Criterios de cierre

El proyecto académico culmina con la entrega y sustentación del Proyecto Final en la semana 18. El cierre se considera alcanzado cuando la aplicación corresponde al alcance definido, las pruebas pasan, la documentación está disponible y el proyecto se presenta conforme a las actividades del curso.

## 5.2. Entregables de cierre

Tabla: Entregables del proyecto
| Entregable | Ubicación |
|---|---|
| Aplicación web (código fuente) | Repositorio GitHub, carpeta `src/` |
| Base de datos (modelo y script) | `docs/U2-diseno/Base-de-Datos/` y entidades en `model/` |
| Requerimientos funcionales y no funcionales | Anexo C y `docs/U1-planificacion/` |
| Diagramas BPMN, prototipos y arquitectura | `docs/U2-diseno/` y `docs/U3-arquitectura/` |
| Evidencias de pruebas | Carpeta `src/test/` y Anexo G |
| Colección de Postman | `docs/postman/` |
| Guía de instalación y despliegue | `docs/INSTALACION.md` |
| Plan de mantenimiento y scripts | `docs/PLAN_MANTENIMIENTO.md` y `scripts/` |
| Informe final y sustentación | Este documento |

## 5.3. Conclusiones

LegadoSeguro se implementó como una aplicación web funcional que permite organizar el legado digital de una persona y coordinar su entrega a los beneficiarios, con los diez módulos planificados y cuatro roles.

La arquitectura MVC de Spring Boot separó con claridad la interfaz (Thymeleaf), la lógica de negocio (servicios) y el acceso a datos (DAO), lo que facilitó el desarrollo por módulos y las pruebas automatizadas.

La seguridad se resolvió con JWT sin sesiones, autorización por roles, contraseñas con BCrypt, cifrado de los datos sensibles y auditoría de las acciones críticas.

La solución mantiene un alcance definido y no atribuye a la plataforma funciones que corresponden a entidades financieras, notariales o institucionales: para los activos financieros entrega orientación legal y no credenciales.

# CAPÍTULO VI. RECURSOS

## 6.1. Recursos humanos

El equipo está conformado por dos integrantes, que participaron en el análisis, el diseño, el desarrollo, las pruebas, la documentación y el seguimiento. Como apoyo externo se considera la consulta a un profesional del derecho para validar las consideraciones de protección de datos, sucesión y activos financieros.

## 6.2. Recursos materiales y tecnológicos

- Laptops y conexión a internet.
- Java 21 (JDK), Maven Wrapper e IntelliJ IDEA.
- PostgreSQL 17 y pgAdmin 4.
- Spring Boot, Spring Security, Thymeleaf y Bootstrap.
- JUnit 5, Mockito y Postman.
- Git y GitHub.
- Servicios externos: apiperu.dev, Niubiz (pruebas), correo SMTP o Brevo y Render (opcional).

# CAPÍTULO VII. POSTVENTA

## 7.1. Garantía

La garantía comprende la corrección de errores de funcionamiento de las funcionalidades implementadas dentro del alcance. No incluye nuevas funcionalidades ni problemas originados por servicios externos o por uso indebido.

## 7.2. Tiempo de garantía

Se establece un período referencial de **tres meses** posteriores a la entrega final para atender errores de la solución desarrollada. Este plazo deberá revisarse si el proyecto continúa como producto real.

## 7.3. Plan de mantenimiento y monitoreo

El plan completo se encuentra en `docs/PLAN_MANTENIMIENTO.md` y se apoya en los scripts de la carpeta `scripts/`. La siguiente tabla resume sus pilares.

Tabla: Resumen del plan de mantenimiento
| Pilar | Herramienta | Frecuencia |
|---|---|---|
| Respaldos | `respaldo-bd.ps1` (pg_dump) y el Programador de tareas de Windows | Diario a las 02:00, con 30 días de retención |
| Respaldos de la base publicada en Render | `respaldo-bd.ps1 -Origen render` (pg_dump con conexión cifrada) | Cada 12 horas, porque el plan gratuito de Render no hace respaldos |
| Prueba de restauración | `restaurar-bd.ps1` en una base de prueba | Mensual |
| Revisión de errores | `revisar-logs.ps1` sobre `logs/legadoseguro.log` | Diaria (5 minutos) y semanal |
| Salud del servicio | `/actuator/health` y `/actuator/metrics` | En cada revisión diaria |
| Auditoría | Panel de administración, exportable a Excel | Semanal |
| Monitoreo de negocio | Tarea programada interna, cada hora | Automático |
| Actualizaciones | Revisión de dependencias con Maven y ejecución de las pruebas | Mensual; avisos de seguridad en 72 horas |

**Actualizaciones.** Antes de actualizar Java, Spring Boot, PostgreSQL u otras dependencias se genera un respaldo, se cambia la versión en una rama, se ejecutan las 36 pruebas y se recorre la aplicación; solo entonces se integra a `main`.

**Claves.** La clave del JWT se rota cada seis meses o ante una filtración (los usuarios vuelven a iniciar sesión); la clave de cifrado no se cambia sin volver a cifrar los datos, porque los datos cifrados quedarían ilegibles.

**Errores.** El plan incluye una tabla de síntomas, causas y acciones para los errores más frecuentes (base de datos detenida, correo, servicios de consulta, pasarela de pago y tarea programada).

# REFERENCIAS

Congreso de la República del Perú. (2011). *Ley N.° 29733, Ley de Protección de Datos Personales*. Plataforma del Estado Peruano. https://www.gob.pe/institucion/congreso-de-la-republica/normas-legales/243470-29733

Dworkin, M. J. (2007). *Recommendation for block cipher modes of operation: Galois/Counter Mode (GCM) and GMAC* (NIST Special Publication 800-38D). National Institute of Standards and Technology. https://doi.org/10.6028/NIST.SP.800-38D

Google. (2026). *Face detection guide*. Google AI Edge. https://ai.google.dev/edge/mediapipe/solutions/vision/face_detector

International Business Machines. (2025). *¿Qué es el control de acceso basado en roles (RBAC)?* IBM Think. https://www.ibm.com/es-es/think/topics/rbac

Jones, M., Bradley, J., & Sakimura, N. (2015). *JSON Web Token (JWT)* (RFC 7519). Internet Engineering Task Force. https://doi.org/10.17487/RFC7519

Kuhn, D. R. (1997). Mutual exclusion of roles as a means of implementing separation of duty in role-based access control systems. *Proceedings of the Second ACM Workshop on Role-Based Access Control*, 23–30. https://doi.org/10.1145/266741.266749

Matsui, Y. (2022). Using deceased people's personal data. *AI & Society*. https://doi.org/10.1007/s00146-022-01549-1

Maurya, A. (2012). *Running lean: Iterate from plan A to a plan that works* (2nd ed.). O'Reilly Media.

McKinnon, L. (2011). Planning for the succession of digital assets. *Computer Law & Security Review, 27*(4), 362–367. https://doi.org/10.1016/j.clsr.2011.03.002

Ministerio de Justicia y Derechos Humanos del Perú. (2024). *Decreto Supremo N.° 016-2024-JUS, Reglamento de la Ley N.° 29733, Ley de Protección de Datos Personales*.

PostgreSQL Global Development Group. (2026). *PostgreSQL 17 documentation*. https://www.postgresql.org/docs/17/

Project Management Institute. (2021). *A guide to the project management body of knowledge (PMBOK guide) – Seventh edition and the standard for project management*. Project Management Institute.

Shamir, A. (1979). How to share a secret. *Communications of the ACM, 22*(11), 612–613. https://doi.org/10.1145/359168.359176

Superintendencia de Banca, Seguros y AFP. (2026). *Herederos informados*. https://www.sbs.gob.pe/usuarios/nuestros-servicios/servicios-sbs/herederos-informados

Szwajdler, P. (2023). Digital assets and inheritance law: How to create fundamental principles of digital succession system? *International Journal of Law and Information Technology, 31*(2), 144–168. https://doi.org/10.1093/ijlit/eaad014

VMware Tanzu. (2026a). *Spring Boot reference documentation*. https://docs.spring.io/spring-boot/

VMware Tanzu. (2026b). *Spring Security reference*. https://docs.spring.io/spring-security/reference/

Zaldívar Martínez, J. J., Mendoza Martínez, C. C., & Hernández Ponzo, L. C. (2026). El patrimonio digital en México: Alfabetización, marco jurídico y gobernanza post-mortem. *Revista de Investigación en Tecnologías de la Información, 14*(33), 44–56. https://doi.org/10.36825/RITI.14.33.004

# ANEXOS

## Anexo A. Modelo Canvas

El Modelo Canvas representa la hipótesis del modelo de negocio de LegadoSeguro (Maurya, 2012). Los segmentos, canales, disposición de pago y alianzas son hipótesis que deben contrastarse con usuarios potenciales; las alianzas con notarías, estudios jurídicos o entidades financieras no son acuerdos existentes y los valores económicos son referenciales.

Figura: Modelo Canvas de LegadoSeguro | ../U1-planificacion/Modelo-Canvas/lean-canvas-legadoseguro.png

[[HORIZONTAL]]

## Anexo B. Diagrama de Gantt

Actividades de las 18 semanas del período 2026-2 con los hitos del sílabo; el archivo editable es `Gantt_LegadoSeguro.xlsx` (carpeta PMBOK).

[[GANTT]]

[[VERTICAL]]

## Anexo C. Requerimientos funcionales y no funcionales

### C.1. Consideración metodológica

Los requerimientos se formularon a partir de las necesidades identificadas durante el análisis inicial y se mantienen sin cambios respecto del avance anterior. La numeración es correlativa para facilitar la trazabilidad.

### M1. Autenticación, Roles y Verificación de Identidad

Tabla: Requerimientos funcionales de M1
| ID | Requerimiento |
|---|---|
| RF-01 | El usuario deberá poder crear una cuenta para utilizar la plataforma. |
| RF-02 | El usuario deberá poder iniciar y cerrar sesión de manera segura. |
| RF-03 | El usuario deberá poder recuperar el acceso a su cuenta cuando olvide su contraseña. |
| RF-04 | El propietario deberá poder verificar su identidad durante el registro, de acuerdo con el mecanismo que se valide con los usuarios. |
| RF-05 | El heredero deberá poder acreditar su identidad antes de confirmar una solicitud de liberación, según el mecanismo definido para el proyecto. |
| RF-06 | El propietario deberá poder designar y administrar las personas autorizadas para participar en su proceso de legado. |

Tabla: Requerimientos no funcionales de M1
| ID | Requerimiento |
|---|---|
| RNF-01 | Las credenciales de los usuarios deberán almacenarse de manera segura y no deberán conservarse en texto plano. |
| RNF-02 | El acceso a las funciones deberá limitarse según el tipo de usuario. |
| RNF-03 | La información utilizada para verificar identidad deberá tratarse de acuerdo con las condiciones de protección de datos aplicables. |

### M2. Gestión de Activos Digitales

Tabla: Requerimientos funcionales de M2
| ID | Requerimiento |
|---|---|
| RF-07 | El propietario deberá poder registrar los activos digitales que desea organizar. |
| RF-08 | El propietario deberá poder consultar, modificar y retirar los activos que haya registrado. |
| RF-09 | El propietario deberá poder indicar el tipo y nivel de sensibilidad de cada activo. |
| RF-10 | El propietario deberá poder asociar un activo con una o más personas beneficiarias, de acuerdo con las reglas definidas. |

Tabla: Requerimientos no funcionales de M2
| ID | Requerimiento |
|---|---|
| RNF-04 | La información sensible que necesite ser recuperada deberá contar con medidas de protección adecuadas. |
| RNF-05 | Las operaciones habituales deberán ofrecer tiempos de respuesta adecuados para el uso normal de la plataforma. |

### M3. Gestión de Herederos y Validador Externo

Tabla: Requerimientos funcionales de M3
| ID | Requerimiento |
|---|---|
| RF-11 | El propietario deberá poder registrar y designar personas beneficiarias. |
| RF-12 | El propietario deberá poder modificar o retirar una designación mientras el proceso no haya sido completado. |
| RF-13 | El propietario deberá poder asociar beneficiarios con determinados activos. |
| RF-14 | El propietario deberá poder designar un validador externo cuando considere necesario contar con una revisión adicional. |

Tabla: Requerimientos no funcionales de M3
| ID | Requerimiento |
|---|---|
| RNF-06 | El sistema deberá proteger los datos personales de los beneficiarios. |
| RNF-07 | Las personas registradas como beneficiarias deberán recibir información clara sobre el uso de sus datos y las acciones que se les soliciten. |

### M4. Reglas de Liberación y Monitoreo de Inactividad

Tabla: Requerimientos funcionales de M4
| ID | Requerimiento |
|---|---|
| RF-15 | El propietario deberá poder establecer las condiciones bajo las cuales desea iniciar un proceso de liberación. |
| RF-16 | El propietario deberá poder establecer un período de espera antes de completar el proceso. |
| RF-17 | La plataforma deberá verificar periódicamente si el propietario mantiene actividad. |
| RF-18 | Si se detecta una situación que cumpla las condiciones establecidas, la plataforma deberá solicitar al propietario una confirmación antes de continuar. |
| RF-19 | El propietario deberá poder cancelar el proceso mientras todavía sea posible hacerlo según las reglas establecidas. |

Tabla: Requerimientos no funcionales de M4
| ID | Requerimiento |
|---|---|
| RNF-08 | Las verificaciones periódicas deberán ejecutarse de forma programada sin requerir una acción manual del usuario. |
| RNF-09 | Una falla temporal de un servicio externo no deberá provocar la pérdida de la información registrada. |

### M5. Proceso de Liberación (Orquestación BPM)

Tabla: Requerimientos funcionales de M5
| ID | Requerimiento |
|---|---|
| RF-20 | La plataforma deberá iniciar el proceso de liberación cuando se cumplan las condiciones previamente establecidas. |
| RF-21 | Los beneficiarios deberán poder confirmar su participación en el proceso mediante un mecanismo seguro. |
| RF-22 | La plataforma deberá respetar el período de espera establecido antes de completar la liberación. |
| RF-23 | El proceso deberá detenerse cuando exista una objeción que requiera revisión. |
| RF-24 | Para los activos financieros, el proceso deberá requerir la confirmación de todos los beneficiarios asociados antes de generar la orientación legal correspondiente. |
| RF-25 | Un beneficiario deberá poder reportar el fallecimiento del propietario, sujeto al proceso de revisión definido. |
| RF-26 | La plataforma deberá diferenciar el tratamiento de los activos según su categoría y las reglas definidas. |

Tabla: Requerimientos no funcionales de M5
| ID | Requerimiento |
|---|---|
| RNF-10 | Las etapas críticas del proceso deberán quedar registradas para permitir su seguimiento. |
| RNF-11 | El proceso deberá mantener un estado identificable para conocer en qué etapa se encuentra cada solicitud. |

### M6. Orientación Legal

Tabla: Requerimientos funcionales de M6
| ID | Requerimiento |
|---|---|
| RF-27 | Cuando corresponda a un activo financiero, la plataforma deberá generar información de orientación para el procedimiento externo. |
| RF-28 | La orientación deberá indicar la documentación y entidad que correspondan según la información disponible y validada. |
| RF-29 | La plataforma deberá diferenciar claramente la orientación proporcionada de un trámite legal realizado por la propia plataforma. |

Tabla: Requerimientos no funcionales de M6
| ID | Requerimiento |
|---|---|
| RNF-12 | El contenido de orientación deberá poder actualizarse cuando cambien los procedimientos o referencias normativas. |
| RNF-13 | La información legal presentada deberá identificarse como orientación y no como sustituto de asesoría jurídica profesional. |

### M7. Notificaciones

Tabla: Requerimientos funcionales de M7
| ID | Requerimiento |
|---|---|
| RF-30 | La plataforma deberá informar al propietario cuando se requiera una acción relacionada con el proceso de liberación. |
| RF-31 | La plataforma deberá informar a los beneficiarios cuando exista una solicitud que requiera su participación. |
| RF-32 | La plataforma deberá comunicar los cambios importantes de estado del proceso. |

Tabla: Requerimientos no funcionales de M7
| ID | Requerimiento |
|---|---|
| RNF-14 | Las credenciales de los servicios de mensajería deberán mantenerse protegidas. |
| RNF-15 | La indisponibilidad temporal de un canal de comunicación deberá gestionarse sin perder el registro de la notificación pendiente. |

### M8. Auditoría y Reportes

Tabla: Requerimientos funcionales de M8
| ID | Requerimiento |
|---|---|
| RF-33 | La plataforma deberá registrar las acciones relevantes realizadas durante un proceso de liberación. |
| RF-34 | El administrador deberá poder consultar información sobre procesos activos y finalizados. |
| RF-35 | La plataforma deberá permitir generar reportes de la información administrativa autorizada. |
| RF-36 | El beneficiario deberá poder obtener un resumen del proceso cuando corresponda. |

Tabla: Requerimientos no funcionales de M8
| ID | Requerimiento |
|---|---|
| RNF-16 | Los registros de auditoría deberán estar protegidos contra modificaciones no autorizadas. |
| RNF-17 | Los eventos relevantes deberán conservar información suficiente para identificar qué acción ocurrió y cuándo ocurrió. |

### M9. Suscripciones y Pagos

Tabla: Requerimientos funcionales de M9
| ID | Requerimiento |
|---|---|
| RF-37 | El usuario deberá poder consultar el plan disponible para su cuenta. |
| RF-38 | El usuario deberá poder seleccionar el plan que corresponda dentro de la propuesta del servicio. |
| RF-39 | La plataforma deberá permitir realizar el pago mediante una pasarela habilitada para el proyecto, en el ambiente de prueba correspondiente. |
| RF-40 | El usuario deberá poder consultar el estado de su suscripción. |

Tabla: Requerimientos no funcionales de M9
| ID | Requerimiento |
|---|---|
| RNF-18 | Los datos sensibles de las tarjetas no deberán almacenarse en la infraestructura propia. |
| RNF-19 | Las credenciales utilizadas para la pasarela de pagos deberán mantenerse protegidas. |

### M10. Administración y Gestión de Disputas

Tabla: Requerimientos funcionales de M10
| ID | Requerimiento |
|---|---|
| RF-41 | El administrador deberá poder revisar las objeciones relacionadas con un proceso. |
| RF-42 | El administrador deberá poder revisar los reportes de fallecimiento recibidos. |
| RF-43 | El administrador deberá poder consultar información necesaria para atender incidencias del proceso. |
| RF-44 | El administrador deberá poder registrar el resultado de una revisión u objeción. |

Tabla: Requerimientos no funcionales de M10
| ID | Requerimiento |
|---|---|
| RNF-20 | Las funciones administrativas deberán estar disponibles únicamente para usuarios autorizados. |
| RNF-21 | Las acciones administrativas relevantes deberán quedar registradas en la auditoría. |

### C.2. Requerimientos no funcionales transversales

Tabla: Requerimientos no funcionales transversales
| ID | Requerimiento |
|---|---|
| RNF-22 | La solución deberá mantener una separación clara entre la interfaz, la lógica de negocio y el acceso a datos. |
| RNF-23 | El código deberá desarrollarse siguiendo principios SOLID y deberá contar con pruebas unitarias en las funciones que corresponda. |
| RNF-24 | La aplicación deberá poder ser construida y empaquetada mediante Maven. |
| RNF-25 | El sistema deberá contar con registros de eventos que faciliten el diagnóstico y monitoreo. |
| RNF-26 | La plataforma deberá aplicar medidas de protección de datos acordes con la normativa que resulte aplicable y con las conclusiones de la validación legal. |

### C.3. Trazabilidad

Tabla: Trazabilidad entre necesidades y módulos
| Necesidad identificada | Módulos relacionados |
|---|---|
| Organizar el legado digital | M1, M2 |
| Designar personas beneficiarias | M3 |
| Definir cuándo y cómo iniciar la entrega | M4, M5 |
| Informar a los participantes | M7 |
| Mantener control del proceso | M8, M10 |
| Tratar adecuadamente los activos financieros | M5, M6 |
| Gestionar el modelo de servicio | M9 |
| Proteger la información | M1, M2, M3, M8 y RNF transversales |

## Anexo D. Estructura del código

El código fuente se organiza en el paquete `com.legadoseguro`, con una carpeta por responsabilidad.

Tabla: Paquetes del proyecto
| Paquete | Clases | Responsabilidad |
|---|---|---|
| `config` | 6 | Seguridad (`SecurityConfig`), CORS (`CorsConfig`), avisos en cookie, correo, Swagger y datos iniciales |
| `security` | 3 | Emisión y validación del JWT, cookie del token e inicio y cierre de sesión sin estado |
| `controller` | 22 | Controladores de las páginas (Spring MVC) por rol |
| `controller.api` | 4 | API REST con JWT: autenticación, propietario, administración y manejo de errores |
| `service` | 29 | Reglas de negocio de los diez módulos y servicios de infraestructura (correo, auditoría, notificaciones) |
| `dao` | 38 | Repositorios Spring Data JPA (patrón DAO) |
| `model` | 38 | Entidades JPA |
| `dto` | 7 | Objetos de entrada y salida de la API |
| `util` | 3 | Cifrado AES-256-GCM, dirección IP y límite de intentos por minuto |
| `templates/` | 42 vistas | Vistas Thymeleaf: portada pública, acceso, propietario, portal del heredero, validador y administración |

## Anexo E. Matriz de roles y permisos

La siguiente tabla resume qué puede hacer cada rol; las reglas se definen en `config/SecurityConfig`.

Tabla: Matriz de roles y permisos
| Función | Propietario | Administrador | Beneficiario | Validador |
|---|---|---|---|---|
| Registro de cuenta con verificación por código | ✓ | — | — | — |
| Inicio de sesión con contraseña y recuperación de contraseña | ✓ | ✓ | — | — |
| Ingreso con código de 6 dígitos | — | — | ✓ | ✓ |
| Panel principal, perfil y notificaciones | ✓ | ✓ | — | — |
| Activos digitales y herederos | ✓ | — | — | — |
| Regla de liberación, procesos y mensajes | ✓ | — | — | — |
| Suscripción, pagos y reportes | ✓ | — | — | — |
| Validar identidad, confirmar u objetar y subir documentos | — | — | ✓ | — |
| Reportar el fallecimiento del titular | — | — | ✓ | — |
| Aprobar o rechazar la entrega de activos financieros | — | — | — | ✓ |
| Usuarios, auditoría, planes y monitoreo | — | ✓ | — | — |
| Fallecimientos, objeciones, documentos y reclamos | — | ✓ | — | — |
| API `/api/propietario/**` | ✓ | — | — | — |
| API `/api/admin/**`, Swagger y métricas | — | ✓ | — | — |
| Portada pública, libro de reclamaciones y términos | Público | Público | Público | Público |

## Anexo F. API REST y pruebas con Postman

La colección `docs/postman/LegadoSeguro.postman_collection.json` guarda el token del inicio de sesión en una variable y lo envía en la cabecera `Authorization: Bearer` de las demás peticiones.

Tabla: Peticiones de la colección de Postman
| Grupo | Petición | Resultado esperado |
|---|---|---|
| Autenticación | `POST /api/auth/login` (propietario y administrador) | 200 con `token`, `tipo: Bearer`, `expiraEn` y `rol` |
| Autenticación | Login con contraseña incorrecta | 401 en JSON |
| Autenticación | `GET /api/auth/yo` | Datos del usuario del token |
| Propietario | `GET /api/propietario/dashboard`, `activos`, `herederos`, `regla` y `procesos` | 200 con los datos del propietario |
| Propietario | `POST /api/propietario/activos` | 201 con el activo registrado |
| Administrador | `GET /api/admin/usuarios`, `resumen` y `auditoria` | 200 con los datos de la plataforma |
| Administrador | `PATCH /api/admin/usuarios/{id}/estado` | Activa o desactiva la cuenta |
| Seguridad | Petición sin token | 401 |
| Seguridad | Propietario que intenta administrar | 403 |
| Seguridad | Token alterado | 401 |

## Anexo G. Pruebas automatizadas

Las pruebas se ejecutan con `mvnw.cmd test` sobre H2 en memoria. Las 36 pruebas pasan.

Tabla: Pruebas automatizadas
| Clase | Pruebas | Qué verifica |
|---|---|---|
| `SeguridadTest` | 17 | El login emite el JWT en una cookie HttpOnly sin crear sesión; contraseña incorrecta rechazada; el administrador va a su panel y el propietario no entra a la administración; el logout revoca el token; formulario sin CSRF rechazado; el portal sin token redirige al ingreso con código; la API devuelve el JWT con el rol, 401 sin token o con token alterado, 403 por rol y no acepta el token en cookie |
| `FlujoCompletoTest` | 6 | Pantallas de cada rol y públicas; proceso de liberación de punta a punta; el monitoreo programado abre el proceso sin errores; una objeción abierta impide liberar |
| `UsuarioServiceTest` | 4 | El registro guarda la cuenta pendiente con la contraseña cifrada y envía el código; correo repetido rechazado; código incorrecto no activa la cuenta; el administrador no puede desactivarse a sí mismo |
| `LegadoSeguroApplicationTests` | 1 | La aplicación inicia correctamente |

## Anexo H. Evidencias de funcionamiento

Las siguientes capturas se tomaron con la aplicación ejecutándose sobre PostgreSQL 17 con los datos de demostración.

Figura: Portada pública (landing) | capturas/00-landing.png

Figura: Inicio de sesión | capturas/01-login.png

Figura: Panel principal del propietario | capturas/02-dashboard.png

Figura: Activos digitales del propietario | capturas/03-activos.png

Figura: Regla de liberación y validador externo | capturas/04-reglas.png

Figura: Proceso de liberación en estado LIBERADO | capturas/05-procesos.png

Figura: Portal del heredero con el legado liberado y lo que recibe | capturas/06-portal-heredero.png

Figura: Documentos requeridos al heredero | capturas/07-portal-documentos.png

Figura: Panel del administrador | capturas/08-admin.png

Figura: Gestión de usuarios | capturas/09-admin-usuarios.png

Figura: Monitoreo de inactividad y procesos de liberación | capturas/10-admin-monitoreo.png

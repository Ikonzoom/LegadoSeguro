# Manual de construcción de LegadoSeguro (Curso Integrador I)

## 1. Presentación y análisis del proyecto

Este manual explica, paso a paso y en el mismo orden en que se construyó, cómo crear el sistema web **LegadoSeguro** con **Spring Boot MVC**: una plataforma donde una persona registra sus activos digitales (cuentas, correos, cuentas bancarias, tarjetas), designa a sus herederos y define las condiciones para entregarlos solo cuando corresponde. Al terminar, otro estudiante debe poder instalar, ejecutar y entender el proyecto siguiendo únicamente este documento.

A diferencia de una aplicación con un frontend separado, aquí todo vive en un solo proyecto Java: el servidor recibe la petición, aplica las reglas de negocio, consulta la base de datos y devuelve la página HTML ya armada. El navegador nunca habla con la base de datos.

```
Navegador ──HTTP──►  Spring Boot (Tomcat embebido, puerto 8080)  ──JDBC──►  PostgreSQL 17
                      controller → service → dao → model                     (base legadoseguro)
                      y vista Thymeleaf (templates/)
Postman  ──HTTP + JWT (Authorization: Bearer)──►  API REST /api/**
```

### 1.1 Nombre del sistema y equipo

- **Sistema:** LegadoSeguro, plataforma web de gestión de legado y testamento digital.
- **Curso:** Curso Integrador I: Sistemas - Software, Universidad Tecnológica del Perú (UTP), periodo 2026-II.
- **Docente:** Dr. Johan Max Alexander Lopez Heredia.
- **Integrantes:** Angeles Méndez, Kiara Delina y Pardo Acosta, Katheryn Stephany.
- **Repositorio del equipo:** `https://github.com/Ikonzoom/LegadoSeguro.git`; el desarrollo en Spring Boot está en la rama `feature/backend-base`.

### 1.2 Problema que resuelve

Las personas administran cada vez más información por medios digitales: fotografías, documentos, cuentas de correo, redes sociales y productos financieros. Sin una planificación previa, cuando el titular fallece o deja de estar disponible, esa información queda inaccesible para su familia o se comparte por medios poco seguros (papeles, mensajes, contraseñas anotadas).

El análisis inicial identificó tres problemas principales:

1. **Ausencia de planificación** de la vida digital: nadie decide de antemano quién recibe qué y en qué condiciones.
2. **Medios inseguros** para compartir información sensible.
3. **Desconocimiento de los procedimientos** que corresponden a cada activo, en especial los financieros, que no se pueden «heredar» entregando una contraseña.

LegadoSeguro no ejecuta operaciones financieras ni entrega credenciales bancarias: para los activos financieros genera un **Paquete de Orientación Legal** que indica al heredero ante qué entidad acudir y qué documentos llevar.

![Lean Canvas de LegadoSeguro](docs/U1-planificacion/Modelo-Canvas/lean-canvas-legadoseguro.png)

### 1.3 Objetivos

**Objetivo general.** Desarrollar una aplicación web que permita al propietario organizar su legado digital y que coordine, de forma segura y auditable, su entrega a los beneficiarios designados.

**Objetivos específicos.**

1. Implementar el registro de activos digitales, beneficiarios, validador externo y reglas de liberación, con la información sensible cifrada.
2. Proteger el acceso mediante autenticación con JWT sin sesiones, contraseñas con BCrypt y autorización por cuatro roles.
3. Automatizar el monitoreo de inactividad del propietario y el proceso de liberación con sus etapas de confirmación, espera, objeción y entrega.
4. Generar orientación legal para los activos financieros, sin entregar credenciales ni ejecutar operaciones financieras.
5. Desplegar la aplicación fuera del entorno de desarrollo (`.jar` con Tomcat embebido y PostgreSQL) y documentar un plan de mantenimiento con respaldos, actualizaciones y revisión de errores.

### 1.4 Alcance

Tabla: Alcance del sistema
| Incluye | No incluye |
|---|---|
| Registro de cuentas con verificación por código, consulta de DNI y RUC, inicio y cierre de sesión con JWT | Acceso directo a cuentas bancarias o transferencia de fondos |
| Activos digitales por tipo y sensibilidad, con datos de acceso cifrados (AES-256-GCM) | Almacenamiento de credenciales bancarias para entregarlas |
| Herederos, validador externo y requisitos documentales por tipo de activo | Validación notarial o judicial real de una declaratoria de herederos |
| Regla de liberación, botón «Sigo aquí» y monitoreo de inactividad cada hora | Conexión institucional directa con los sistemas del RENIEC (se usa apiperu.dev) |
| Proceso de liberación con confirmación, espera, objeción y entrega | Aplicación móvil nativa (sí es instalable como PWA) |
| Orientación legal para activos financieros | Cobro real con tarjeta (Niubiz solo en ambiente de pruebas) |
| Notificaciones en bandeja, correo y push; auditoría, reportes en Excel e historial | |
| Planes Básico, Premium y Familiar, membresía mensual y comprobante de ejemplo | |
| Panel de administración: usuarios, fallecimientos, objeciones, reclamos y monitoreo | |

### 1.5 Usuarios y roles

El sistema tiene cuatro roles. Los tres primeros están guardados en la tabla `rol`; el validador externo no tiene cuenta con contraseña: recibe un JWT con el rol `VALIDADOR` cuando ingresa con un código.

Tabla: Roles del sistema
| Rol | Qué hace | Cómo ingresa |
|---|---|---|
| **PROPIETARIO** (titular) | Registra activos, herederos, regla de liberación y mensajes póstumos; ve sus procesos, su plan y sus reportes | Correo y contraseña en `/login` |
| **ADMINISTRADOR** | Gestiona usuarios, auditoría, planes, documentos, fallecimientos, objeciones, reclamos y monitoreo | Correo y contraseña en `/login` |
| **BENEFICIARIO** (heredero) | Valida su identidad (DNI y selfie), confirma u objeta, reúne documentos y recibe el legado | Código de 6 dígitos enviado a su correo, en `/portal/ingreso` |
| **VALIDADOR** externo | Aprueba o rechaza la entrega de los activos financieros | Código de 6 dígitos enviado a su correo, en `/validador/ingreso` |

resultado: Roles guardados en la base y número de usuarios por rol
```resultado
> SELECT r.nombre AS rol, count(u.id_usuario) AS usuarios FROM rol r LEFT JOIN usuario u ON u.id_rol = r.id_rol GROUP BY r.nombre ORDER BY r.nombre;
      rol      | usuarios 
---------------+----------
 ADMINISTRADOR |        1
 BENEFICIARIO  |        0
 PROPIETARIO   |        1
(3 filas)
```

### 1.6 Módulos del sistema

LegadoSeguro se organiza en diez módulos funcionales. Cada uno se construye en la sección de desarrollo por módulos de este manual.

Tabla: Módulos del sistema y lo implementado
| Módulo | Propósito | Implementado |
|---|---|---|
| **M1.** Autenticación, Roles y Verificación de Identidad | Gestionar el acceso y la verificación de identidad | Registro con código, consulta de DNI, login y logout con JWT, recuperación de contraseña, 4 roles, ingreso por código para heredero y validador |
| **M2.** Gestión de Activos Digitales | Registrar, clasificar y administrar activos | Alta, edición, historial y eliminación por tipo y sensibilidad, con datos cifrados y asociación a herederos |
| **M3.** Gestión de Herederos y Validador Externo | Designar beneficiarios y un validador externo | Herederos, validador externo, requisitos documentales por tipo de activo y revisión de documentos |
| **M4.** Reglas de Liberación y Monitoreo de Inactividad | Establecer condiciones y verificar la actividad del propietario | Días de inactividad y espera, botón «Sigo aquí» y monitoreo automático cada hora |
| **M5.** Proceso de Liberación (Orquestación BPM) | Coordinar las etapas de la liberación | Estados `DETECTADO`, `EN_CONFIRMACION`, `EN_ESPERA`, `LIBERADO` y `CANCELADO`; confirmación, selfie y entrega |
| **M6.** Orientación Legal | Orientar los trámites de activos financieros | Paquete por activo con la entidad y los documentos requeridos |
| **M7.** Notificaciones | Comunicar acciones y cambios del proceso | Bandeja, correo SMTP y notificaciones push con prueba de envío |
| **M8.** Auditoría y Reportes | Registrar acciones y dar información administrativa | Auditoría con usuario, acción, fecha e IP; reportes en Excel e historial |
| **M9.** Suscripciones y Pagos | Gestionar planes y pagos en el alcance académico | Planes Básico, Premium y Familiar, membresía mensual, Niubiz en pruebas y comprobante |
| **M10.** Administración y Gestión de Disputas | Tareas administrativas, objeciones y reportes | Panel de usuarios, fallecimientos, objeciones, reclamaciones y monitoreo |

### 1.7 Requerimientos funcionales

Los requerimientos se formularon a partir de las necesidades del análisis inicial y se numeran de forma correlativa (RF-01 a RF-44) para mantener la trazabilidad. La lista completa, módulo por módulo, está en el archivo `docs/U1-planificacion/Req.-Funcionales-y-no-funcionales/requerimientos-legadoseguro.md` y en el **Anexo C** del informe del proyecto (`docs/informe/INFORME_LegadoSeguro_Integrador.md`). Aquí se resume qué cubre cada grupo.

Tabla: Resumen de requerimientos funcionales por módulo
| Módulo | Requerimientos | Resumen |
|---|---|---|
| M1 | RF-01 a RF-06 | Crear cuenta, iniciar y cerrar sesión, recuperar acceso, verificar la identidad del propietario y del heredero, administrar personas autorizadas |
| M2 | RF-07 a RF-10 | Registrar, consultar, modificar y retirar activos; indicar tipo y sensibilidad; asociarlos a beneficiarios |
| M3 | RF-11 a RF-14 | Registrar, modificar y retirar beneficiarios; asociarlos a activos; designar un validador externo |
| M4 | RF-15 a RF-19 | Definir condiciones y periodo de espera; verificar actividad periódicamente; pedir confirmación al propietario; permitir cancelar |
| M5 | RF-20 a RF-26 | Iniciar el proceso, confirmar beneficiarios, respetar la espera, detenerse ante una objeción, unanimidad en activos financieros, reporte de fallecimiento, trato por categoría |
| M6 | RF-27 a RF-29 | Generar orientación para el trámite externo, con entidad y documentos, diferenciada de un trámite legal |
| M7 | RF-30 a RF-32 | Informar al propietario y a los beneficiarios y comunicar los cambios de estado |
| M8 | RF-33 a RF-36 | Registrar acciones, consultar procesos, generar reportes y dar un resumen al beneficiario |
| M9 | RF-37 a RF-40 | Consultar y elegir plan, pagar en ambiente de prueba y consultar la suscripción |
| M10 | RF-41 a RF-44 | Revisar objeciones y reportes de fallecimiento, consultar incidencias y registrar el resultado |

### 1.8 Requerimientos no funcionales

Tabla: Requerimientos no funcionales principales y cómo se cumplen
| Código | Requerimiento | Cómo se cumple en el proyecto |
|---|---|---|
| RNF-01 | Credenciales no guardadas en texto plano | `BCryptPasswordEncoder` en `config/SecurityConfig` |
| RNF-02 / RNF-20 | Acceso limitado por tipo de usuario | Reglas `hasRole(...)` por ruta en `SecurityConfig`; 401 sin token y 403 sin permiso |
| RNF-04 | Protección de la información sensible recuperable | `util/Cifrado`: AES-256-GCM con prefijo `enc:` |
| RNF-08 | Verificaciones periódicas sin acción manual | `MonitoreoService` con `@Scheduled` cada hora |
| RNF-10 / RNF-17 / RNF-21 | Trazabilidad de acciones | `AuditoriaService`: usuario, acción, entidad, fecha e IP |
| RNF-11 | Estado identificable del proceso | Columna `estado` de `proceso_liberacion` con cinco valores |
| RNF-14 / RNF-19 | Credenciales de servicios protegidas | Archivo `.env` fuera de Git (`.gitignore`) |
| RNF-18 | No guardar datos de tarjetas | El pago se hace en el formulario de Niubiz |
| RNF-22 | Separación interfaz, negocio y datos | Patrón MVC por paquetes (sección 2.1) |
| RNF-23 | Principios SOLID y pruebas unitarias | 36 pruebas JUnit 5, Mockito y MockMvc |
| RNF-24 | Construcción con Maven | Maven Wrapper (`mvnw.cmd`) y `pom.xml` |
| RNF-25 | Registros para diagnóstico | Logback en `logs/legadoseguro.log`, rotación diaria y 30 días |

### 1.9 Tecnologías elegidas y por qué

Tabla: Tecnologías del proyecto
| Capa | Tecnología | Por qué se eligió |
|---|---|---|
| Lenguaje | Java 21 (LTS) | Versión de soporte extendido que exige Spring Boot 4 y que se usa en el curso |
| Estructura | Spring Boot 4.1.2 y Spring MVC (Tomcat 11 embebido) | Aplica el patrón MVC del sílabo y se empaqueta como un solo `.jar` que se ejecuta fuera del IDE |
| Vista | Thymeleaf 3.1, HTML5, CSS3, Bootstrap 5 y JavaScript | Las páginas se generan en el servidor con los datos ya cargados: no hace falta un frontend separado ni exponer la base |
| Persistencia | Spring Data JPA (Hibernate 7) | Patrón DAO: cada repositorio es una interfaz; las 39 tablas se crean desde las entidades |
| Seguridad | Spring Security, OAuth2 Resource Server y JWT (HS256) | Autenticación **sin sesiones** (`STATELESS`): el mismo token sirve para las páginas (cookie HttpOnly) y para la API desde Postman |
| Base de datos | PostgreSQL 17 (perfil por defecto `postgres`) | Es el mismo motor que usaba la versión anterior del sistema (Supabase), así que las tablas pasaron sin cambios; el SQL Server 2014 instalado fallaba con Java 21 por TLS. Si no se indica perfil, la aplicación arranca con PostgreSQL y los datos se conservan |
| Pruebas automáticas | H2 en memoria (modo PostgreSQL), perfil `pruebas` | Solo para las pruebas JUnit: no necesitan PostgreSQL ni tocan los datos reales; la base se borra al terminar |
| Construcción | Maven Wrapper (Maven 3.10.0) | No hay que instalar Maven: `mvnw.cmd` lo descarga la primera vez |
| Librerías del sílabo | Apache POI, Google Guava, Apache Commons Lang, Logback | Reportes Excel, límite de intentos y tokens revocados, utilidades de texto y logs |
| Documentación de la API | Swagger (springdoc-openapi 3.2.0) y Postman | Probar la API con el JWT |
| Pruebas | JUnit 5, Mockito y Spring Security Test | Pruebas unitarias y de seguridad |

### 1.10 Cómo leer este manual

Cada actividad se documenta con una tabla de diez filas, la misma para todos los procedimientos. La captura de pantalla o la salida real de la terminal va siempre en la fila **Evidencia**.

Tabla: Elementos de cada procedimiento
| Elemento | Qué contiene |
|---|---|
| Paso | Número y nombre de la actividad |
| Objetivo | Qué se desea conseguir |
| Acción | Qué se hizo y en qué orden |
| Comando / código | El comando o el fragmento de código real del repositorio |
| Explicación | Qué hace y por qué se usa |
| Evidencia | Captura de pantalla o salida real |
| Resultado esperado | Qué debe ocurrir si todo está correcto |
| Error frecuente | Problema real encontrado, si aplica |
| Solución | Cómo se corrigió |
| Verificación | Cómo se comprobó que funciona |

**Convenciones.**

- **Ubicación.** Los comandos se ejecutan en PowerShell o en la terminal de IntelliJ desde la raíz del repositorio (la carpeta que contiene `pom.xml`), salvo que el paso diga otra cosa. En PowerShell el wrapper se escribe `.\mvnw.cmd`; en el Símbolo del sistema, `mvnw.cmd`.
- **Secretos.** Las contraseñas y claves nunca aparecen en el manual: solo se nombran las variables (`DB_PASSWORD`, `JWT_SECRET`, `ENCRYPTION_KEY`…). Sus valores están en el archivo `.env`, que no se sube a GitHub.
- **Rama.** El código Spring Boot está en la rama `feature/backend-base`; se integra a `main` mediante un *pull request*.
- **Cuentas de demostración.** `admin@legadoseguro.pe` y `propietario@legadoseguro.pe`, con la contraseña definida en la propiedad `legadoseguro.demo.password`.

## 2. Diseño del sistema

### 2.1 Arquitectura MVC por paquetes

La aplicación sigue el patrón **Modelo-Vista-Controlador** de Spring MVC. El navegador pide una página; el **controlador** recibe la petición y llama a un **servicio** con las reglas de negocio; el servicio usa los **repositorios DAO** (Spring Data JPA) para leer o guardar las **entidades** en PostgreSQL; y el controlador devuelve el nombre de una **vista** Thymeleaf, que se llena con los datos y se envía como HTML.

![Diagrama de arquitectura MVC de LegadoSeguro](docs/capturas/2-diagrama-arquitectura-mvc.png)

Tabla: Correspondencia entre el patrón MVC y los paquetes
| Capa MVC | Paquete o carpeta | Clases | Contenido |
|---|---|---|---|
| Modelo (entidades) | `model/` | 38 | Entidades JPA, una por tabla |
| Modelo (acceso a datos) | `dao/` | 38 | Repositorios Spring Data JPA (patrón DAO) |
| Modelo (negocio) | `service/` | 29 | Reglas de negocio de los diez módulos |
| Vista | `templates/` | 42 vistas | Plantillas Thymeleaf organizadas por rol |
| Controlador | `controller/` y `controller/api/` | 22 + 4 | Páginas (Spring MVC) y API REST con JWT |
| Configuración | `config/` | 6 | `SecurityConfig`, `CorsConfig`, correo, Swagger, avisos en cookie y datos iniciales |
| Seguridad | `security/` | 3 | Emisión, lectura y revocación del JWT |
| Transferencia | `dto/` | 7 | Formularios y respuestas de la API |
| Utilidades | `util/` | 3 | Cifrado AES-256-GCM, IP y límite de intentos |

:::paso 2.1.1 Recorrer una petición por las capas MVC
Objetivo: Entender cómo viaja una petición desde el navegador hasta la base de datos y de vuelta, usando un controlador real.
Acción:
1. Abrir `src/main/java/com/legadoseguro/controller/ActivoController.java`.
2. Ubicar el método que atiende `GET /activos`.
3. Seguir la llamada al servicio (`ActivoService`) y la vista que devuelve (`templates/activos/lista.html`).
Comando:
```java
/** M2 — Mis activos digitales. */
@Controller
@RequestMapping("/activos")
public class ActivoController {

    private final ActivoService activos;
    // ...
    @GetMapping
    public String lista(Principal p, Model model) {
        model.addAttribute("activos", activos.listar(actual.de(p)));
        return "activos/lista";
    }
```
Explicación: `@Controller` marca la clase como controlador de páginas. El método recibe al usuario autenticado (`Principal`, que sale del JWT), pide al servicio sus activos y los deja en el `Model`. El texto `"activos/lista"` es el nombre de la vista: Thymeleaf busca `templates/activos/lista.html` y la llena con los datos. El controlador no escribe SQL ni HTML: solo coordina.
Evidencia:
![Vista de activos generada por el controlador](docs/informe/capturas/03-activos.png)
Resultado esperado: La pantalla de activos muestra la lista del propietario que inició sesión.
Error frecuente: Devolver un nombre de vista que no existe (por ejemplo `"activo/lista"`).
Solución: El nombre debe coincidir con la ruta del archivo dentro de `templates/`, sin la extensión `.html`.
Verificación: Iniciar sesión como `propietario@legadoseguro.pe` y entrar a **Mis activos**: aparecen los activos de demostración.
:::

### 2.2 Modelo de datos (39 tablas)

El diseño inicial (unidad 2) se trabajó como un modelo entidad-relación de 24 entidades con su script para SQL Server (`docs/U2-diseno/Base-de-Datos/`). Durante la construcción se adoptó PostgreSQL y el modelo creció hasta **39 tablas**: 38 se representan con una entidad JPA en `model/` y la tabla intermedia `requisito_tipo` se declara con `@JoinTable` dentro de `RequisitoDocumental`.

![Modelo entidad-relación de la etapa de diseño (U2); la versión final tiene 39 tablas](docs/capturas/2-modelo-entidad-relacion.png)

Tabla: Tablas agrupadas por módulo
| Grupo | Tablas |
|---|---|
| Usuarios y seguridad (6) | `rol`, `usuario`, `token_recuperacion`, `codigo_verificacion`, `actividad_usuario`, `auditoria` |
| Activos y herederos (12) | `tipo_activo`, `entidad_financiera`, `activo_digital`, `historial_monto`, `detalle_tarjeta`, `beneficiario`, `activo_beneficiario`, `validador_externo`, `requisito_documental`, `requisito_tipo`, `documento_heredero`, `verificacion_beneficiario` |
| Regla y proceso de liberación (9) | `regla_liberacion`, `alerta_inactividad`, `reporte_fallecimiento`, `proceso_liberacion`, `proceso_activo`, `confirmacion_beneficiario`, `validacion_externa`, `objecion`, `entrega` |
| Orientación legal, notificaciones y mensajes (7) | `guia_legal`, `orientacion_legal_generada`, `notificacion`, `suscripcion_push`, `mensaje_postumo`, `caja_cifrada`, `parte_llave` |
| Suscripciones, pagos y reclamos (5) | `plan`, `suscripcion`, `pago`, `comprobante_serie`, `reclamo` |

:::paso 2.2.1 Mapear una tabla con una entidad JPA
Objetivo: Ver cómo una clase Java representa una tabla, con los mismos nombres de columna del diseño.
Acción:
1. Abrir `src/main/java/com/legadoseguro/model/Rol.java`.
2. Revisar las anotaciones de la clase y de cada atributo.
3. Abrir su repositorio `dao/RolRepository.java`.
Comando:
```java
@Entity
@Table(name = "rol")
@Getter
@Setter
@NoArgsConstructor
public class Rol {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_rol")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 50)
    private String nombre;
    // descripcion y estado ...
}

public interface RolRepository extends JpaRepository<Rol, Integer> {

    Optional<Rol> findByNombre(String nombre);
}
```
Explicación: `@Entity` y `@Table` unen la clase con la tabla `rol`; `@Column(name = ...)` fija el nombre exacto de cada columna (`id_rol`), de modo que la base coincide con el diccionario de datos. `@Getter`, `@Setter` y `@NoArgsConstructor` son de Lombok y generan el código repetitivo. El repositorio no tiene implementación: Spring Data JPA la crea a partir del nombre del método (`findByNombre` → `WHERE nombre = ?`).
Evidencia:
resultado: Las 39 tablas creadas en PostgreSQL a partir de las entidades
```resultado
> SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
 tablas 
--------
     39
(1 fila)
```
Resultado esperado: Al arrancar con el perfil `postgres`, Hibernate crea o actualiza las 39 tablas (`ddl-auto=update`).
Error frecuente: Olvidar `@Column(name = ...)` y dejar que Hibernate invente el nombre (por ejemplo `id` en lugar de `id_rol`).
Solución: Declarar siempre el nombre de la columna tal como está en el diseño.
Verificación: Ejecutar `\dt` en psql y comprobar que la tabla `rol` existe (procedimiento 2.2.2).
:::

:::paso 2.2.2 Comprobar el modelo en la base de datos
Objetivo: Confirmar que la base real tiene las 39 tablas del diseño.
Acción:
1. Abrir **SQL Shell (psql)** o la herramienta de consultas de pgAdmin sobre la base `legadoseguro`.
2. Listar las tablas.
Comando:
```
\dt
```
Explicación: `\dt` lista las relaciones (tablas) del esquema `public` con su dueño. Sirve para comparar la base con la tabla de grupos de la sección 2.2.
Evidencia:
resultado: Listado de tablas de la base legadoseguro (recortado)
```resultado
> \dt
                  Listado de relaciones
 Esquema |           Nombre           | Tipo  |   Due    
---------+----------------------------+-------+----------
 public  | actividad_usuario          | tabla | postgres
 public  | activo_beneficiario        | tabla | postgres
 public  | activo_digital             | tabla | postgres
 public  | alerta_inactividad         | tabla | postgres
 public  | auditoria                  | tabla | postgres
 public  | beneficiario               | tabla | postgres
 public  | caja_cifrada               | tabla | postgres
 public  | codigo_verificacion        | tabla | postgres
 public  | proceso_liberacion         | tabla | postgres
 public  | regla_liberacion           | tabla | postgres
 public  | rol                        | tabla | postgres
 public  | usuario                    | tabla | postgres
 public  | verificacion_beneficiario  | tabla | postgres
(39 filas)
```
Resultado esperado: La consulta termina con `(39 filas)`.
Error frecuente: La lista sale vacía porque se está conectado a la base `postgres` y no a `legadoseguro`.
Solución: Conectarse a la base correcta con `\c legadoseguro` antes de `\dt`.
Verificación: El total coincide con el conteo de `information_schema.tables` (39).
:::

### 2.3 Procesos de negocio (BPMN)

Los procesos del sistema se modelaron en notación BPMN durante la unidad 2; los diagramas están en `docs/U2-diseno/BPM/diagramas-bpmn.pdf`. El proceso central es la **liberación del legado** (M5), que en el código se implementa como una máquina de estados en `service/LiberacionService.java`:

```
DETECTADO → EN_CONFIRMACION → EN_ESPERA → LIBERADO
     └──────────────┴──────────────┴──► CANCELADO (el titular responde, una objeción se acepta o el administrador lo cancela)
```

![Diagrama BPMN del proceso de liberación](docs/capturas/2-bpmn-proceso-liberacion.png)

Tabla: Etapas del proceso de liberación
| Estado | Qué ocurre | Quién actúa |
|---|---|---|
| `DETECTADO` | El monitoreo programado detecta que se superaron los días de inactividad de la regla, o el administrador aprueba un reporte de fallecimiento | Sistema / administrador |
| `EN_CONFIRMACION` | Se avisa a los herederos; cada uno valida su identidad (DNI y selfie) y confirma u objeta | Herederos |
| `EN_ESPERA` | Confirmaron suficientes herederos; corre el periodo de espera final, en el que el titular aún puede cancelar | Titular / sistema |
| `LIBERADO` | Termina la espera sin objeciones abiertas: se entregan los activos y la orientación legal; los financieros esperan la aprobación del validador externo | Sistema / validador |
| `CANCELADO` | El titular demuestra actividad («Sigo aquí»), cancela, o se acepta una objeción | Titular / administrador |

resultado: Proceso de liberación completado en la base de datos
```resultado
> SELECT id_proceso, estado, motivo FROM proceso_liberacion;
 id_proceso |  estado  |             motivo             
------------+----------+--------------------------------
          1 | LIBERADO | Inactividad superior a 90 días
(1 fila)
```

### 2.4 Prototipos de interfaz (UX/UI)

La interfaz se diseñó primero con un boceto a mano y luego con prototipos en Figma (`docs/U2-diseno/UX-UI/`). El sistema de diseño define el azul marino `#1A4E8A` como color primario, el dorado `#C9962C` como acento, la tipografía **Inter**, una cuadrícula de 8 px y bordes redondeados de 8 px. Las vistas Thymeleaf aplican ese mismo sistema y se adaptan al celular: el menú lateral se convierte en un menú desplegable y las tablas se muestran como tarjetas.

![Prototipo de Figma de la etapa de diseño: pantalla de inicio de sesión](docs/capturas/2-figma-prototipos.png)

![Portada pública implementada](docs/informe/capturas/00-landing.png)

![Dashboard del propietario implementado a partir del prototipo](docs/informe/capturas/02-dashboard.png)

![Portal del heredero implementado](docs/informe/capturas/06-portal-heredero.png)

### 2.5 Seguridad por diseño

La información que maneja LegadoSeguro es sensible, por eso la seguridad se decidió desde el diseño y no al final.

Tabla: Medidas de seguridad y dónde están en el código
| Medida | Qué protege | Dónde |
|---|---|---|
| BCrypt | Contraseñas (hash irreversible con sal) | `config/SecurityConfig` → `passwordEncoder()` |
| AES-256-GCM | Descripciones, montos, indicaciones, mensajes y selfie | `util/Cifrado` |
| JWT HS256 sin sesiones | Identidad y rol en cada petición; 8 h para cuentas y 4 h para portales | `security/JwtService`, `security/TokenCookie` |
| Revocación del token | Un token de una sesión cerrada no se reutiliza | `JwtService.revocar()` (caché de Guava por `jti`) |
| CSRF con cookie | Formularios de las páginas | `CookieCsrfTokenRepository` en `SecurityConfig` |
| CORS | Qué orígenes pueden llamar a `/api/**` desde un navegador | `config/CorsConfig` (variable `CORS_ORIGENES`) |
| Autorización por rol | Cada ruta solo para su rol; 401 sin token y 403 sin permiso | `SecurityConfig` → `authorizeHttpRequests` |
| Límite de intentos | Fuerza bruta en códigos, portal y reclamos | `util/LimitePorMinuto` |
| Auditoría | Quién hizo qué, cuándo y desde qué IP | `service/AuditoriaService` |

:::paso 2.5.1 Proteger las contraseñas con BCrypt
Objetivo: Que ninguna contraseña se guarde en texto plano (RNF-01).
Acción:
1. En `config/SecurityConfig.java`, declarar el `PasswordEncoder` como `BCryptPasswordEncoder`.
2. Usarlo en el `AuthenticationManager` que verifica el correo y la contraseña al iniciar sesión.
Comando:
```java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

/** Verifica correo y contraseña (BCrypt) al iniciar sesión. */
@Bean
AuthenticationManager authenticationManager(UsuarioDetallesService usuarios, PasswordEncoder encoder) {
    DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
    proveedor.setPasswordEncoder(encoder);
    return new ProviderManager(proveedor);
}
```
Explicación: BCrypt calcula un hash con sal aleatoria: dos usuarios con la misma contraseña tienen hashes distintos y el hash no se puede revertir. Al iniciar sesión no se «descifra» nada: se calcula el hash de lo escrito y se compara. En la tabla `usuario` la columna se llama `password_hash`.
Evidencia:
resultado: Pruebas de seguridad (login, contraseña incorrecta, roles y JWT)
```resultado
> resumen de pruebas (target/surefire-reports)
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 32.99 s -- in com.legadoseguro.config.SeguridadTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.916 s -- in com.legadoseguro.service.UsuarioServiceTest
```
Resultado esperado: Las pruebas de `SeguridadTest` (contraseña incorrecta rechazada) y de `UsuarioServiceTest` (el registro guarda la contraseña cifrada) pasan.
Error frecuente: Guardar la contraseña con `setPasswordHash(form.getPassword())` sin codificarla: el login falla siempre porque BCrypt no reconoce el texto plano como hash.
Solución: Guardar siempre `encoder.encode(password)`.
Verificación: En pgAdmin, la columna `password_hash` empieza con `$2a$` y no muestra la contraseña.
:::

:::paso 2.5.2 Cifrar los datos sensibles con AES-256-GCM
Objetivo: Guardar cifrada la información que sí debe recuperarse más adelante (RNF-04).
Acción:
1. Crear el componente `util/Cifrado.java`, que deriva la clave de la variable `ENCRYPTION_KEY` (propiedad `legadoseguro.cifrado.clave`).
2. Llamar a `cifrar()` antes de guardar y a `descifrar()` al mostrar.
Comando:
```java
public String cifrar(String texto) {
    // ...
    byte[] iv = new byte[IV];
    azar.nextBytes(iv);
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(TAG * 8, iv));
    byte[] salida = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
    byte[] dato = Arrays.copyOfRange(salida, 0, salida.length - TAG);
    byte[] tag = Arrays.copyOfRange(salida, salida.length - TAG, salida.length);
    Base64.Encoder b64 = Base64.getEncoder();
    return PREFIJO + b64.encodeToString(iv) + ":" + b64.encodeToString(tag) + ":" + b64.encodeToString(dato);
}
```
Explicación: AES-GCM cifra y además firma el dato (el *tag*): si alguien lo altera en la base, el descifrado falla. Cada valor usa un vector de inicio (IV) aleatorio de 12 bytes, así que el mismo texto se guarda distinto cada vez. El formato `enc:<iv>:<tag>:<dato>` es el mismo de la versión anterior del sistema, por lo que los datos son compatibles.
Evidencia:
resultado: Descripciones de los activos guardadas cifradas en PostgreSQL
```resultado
> SELECT nombre, left(descripcion, 45) AS descripcion_guardada FROM activo_digital ORDER BY id_activo;
      nombre       |             descripcion_guardada              
-------------------+-----------------------------------------------
 Facebook personal | enc:smeTFxIquRyjnhjE:4FSVOr4lMmQqzKgdFNOtJQ==
 Gmail principal   | enc:tblLWc/lW3nMxeaI:etPFRPgjW4ydeQc2g+itHQ==
 Cuenta de ahorros | enc:IWi4J2f32KWz+h5u:my/hIGexr0XJRSd50Unf3w==
(3 filas)
```
Resultado esperado: En la base la descripción empieza con `enc:`; en la pantalla de activos se lee el texto original.
Error frecuente: Cambiar `ENCRYPTION_KEY` después de haber guardado datos: lo cifrado con la clave anterior ya no se puede leer («No se pudo descifrar el dato»).
Solución: Definir la clave una sola vez en el `.env` y no cambiarla sin volver a cifrar los datos. Si falta, la aplicación avisa en el log `Falta legadoseguro.cifrado.clave (variable ENCRYPTION_KEY)` y usa una clave solo para desarrollo.
Verificación: Comparar la consulta SQL (texto `enc:`) con la pantalla **Mis activos** (texto legible).
:::

:::paso 2.5.3 Configurar JWT sin sesiones, CSRF y CORS
Objetivo: Autenticar cada petición con un JWT, sin guardar sesiones en el servidor, y proteger formularios y API.
Acción:
1. En `SecurityConfig`, declarar la política `STATELESS`, desactivar el formulario de login por defecto y activar CORS.
2. Configurar el servidor de recursos OAuth2 para leer el JWT de la cookie `LS_TOKEN` (páginas) o de la cabecera `Authorization: Bearer` (API).
3. Activar CSRF con cookie para los formularios y eximir la API, que no usa cookies.
Comando:
```java
http
    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
    .requestCache(rc -> rc.disable())
    .cors(Customizer.withDefaults())
    .formLogin(f -> f.disable())
    .httpBasic(b -> b.disable())
    .logout(l -> l.disable())
    .authorizeHttpRequests(auth -> auth
        // ...
        .requestMatchers("/admin/**", "/api/admin/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
                "/actuator/**").hasRole(ADMINISTRADOR)
        .requestMatchers("/portal/**", "/api/portal/**").hasRole(BENEFICIARIO)
        .requestMatchers("/validador/**", "/api/validador/**").hasRole(VALIDADOR)
        // ...
        .anyRequest().authenticated())
    .oauth2ResourceServer(o -> o
        .bearerTokenResolver(resolverDeToken())
        .jwt(j -> j.decoder(jwt.decoder()).jwtAuthenticationConverter(t -> convertir(t, usuarios)))
        .authenticationEntryPoint(sinAutenticar())
        .accessDeniedHandler(sinPermiso()))
    .csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
        .ignoringRequestMatchers("/api/**", "/pago/niubiz/**"))
```
Explicación: Con `STATELESS` Spring no crea la cookie `JSESSIONID`: toda la identidad viaja en el JWT, firmado con HS256 y la clave `JWT_SECRET`, que lleva el correo (`sub`), el rol (`roles`), la expiración y un identificador (`jti`). Al cerrar sesión, `JwtService.revocar()` guarda el `jti` en una caché de Google Guava y el token deja de valer. La API solo acepta la cabecera `Authorization: Bearer` (no la cookie), así queda protegida de CSRF; los formularios llevan el token CSRF de la cookie. `CorsConfig` solo abre `/api/**` a los orígenes de `CORS_ORIGENES`.
Evidencia:
resultado: Cabeceras reales del inicio de sesión web: cookie LS_TOKEN HttpOnly y sin JSESSIONID (token recortado)
```resultado
> curl -i -X POST http://localhost:8084/login -d "correo=propietario@legadoseguro.pe&password=<clave de demostración>&_csrf=<token CSRF>"
HTTP/1.1 302 
Set-Cookie: LS_TOKEN=eyJhbGciOiJIUzI…; Path=/; Max-Age=28800; Expires=Fri, 04 Dec 2026 23:32:01 GMT; HttpOnly; SameSite=Lax
Location: http://localhost:8084/dashboard
```
Resultado esperado: Después de iniciar sesión, el navegador tiene las cookies `LS_TOKEN` (HttpOnly) y `XSRF-TOKEN`, y no tiene `JSESSIONID`.
Error frecuente: Llamar a la API desde Postman sin token o con un rol sin permiso.
Solución: La API responde 401 en JSON («No autenticado: envía un JWT válido en la cabecera Authorization: Bearer») o 403 («No tienes permiso: tu rol no puede usar este recurso»): obtener el token con `POST /api/auth/login` y enviarlo en la cabecera.
Verificación: Las 17 pruebas de `SeguridadTest` pasan (login con cookie HttpOnly sin sesión, logout que revoca, formulario sin CSRF rechazado, 401 y 403 en la API).
:::

**Auditoría.** Las acciones críticas (iniciar sesión, crear o borrar un activo, abrir o cancelar un proceso, resolver una objeción) llaman a `AuditoriaService.registrar(usuario, accion, entidad, idEntidad, descripcion)`, que guarda además la IP de origen. Las acciones del monitoreo automático se registran sin usuario con `registrarSistema(...)`. El administrador consulta la auditoría desde su panel y puede exportarla a Excel.

## 3. Preparación del entorno de desarrollo

Antes de escribir código se instalan las herramientas. El JDK compila y ejecuta Java; IntelliJ IDEA es el entorno de desarrollo; PostgreSQL guarda los datos y pgAdmin permite verlos; Git registra los cambios; Postman prueba la API; y el navegador muestra las páginas. Maven **no** se instala: el proyecto trae el Maven Wrapper.

Tabla: Herramientas del entorno
| Herramienta | Versión usada | Para qué |
|---|---|---|
| JDK (Oracle) | 21.0.6 | Compilar y ejecutar la aplicación |
| IntelliJ IDEA Community | 2024.1 | Editar, compilar y ejecutar |
| Maven (wrapper) | 3.10.0 | Dependencias, pruebas y empaquetado (`mvnw.cmd`) |
| PostgreSQL | 17.9 | Base de datos |
| pgAdmin 4 | ==versión instalada== | Administrar la base con interfaz gráfica |
| Git | 2.55.0 | Control de versiones |
| Postman | ==versión instalada== | Probar la API REST con JWT |
| Navegador | Chrome o Edge | Usar la aplicación y revisar cookies |

### 3.1 Herramientas de desarrollo

:::paso 3.1.1 Instalar el JDK 21
Objetivo: Contar con Java 21, la versión que exige Spring Boot 4.
Acción:
1. Descargar el instalador del JDK 21 para Windows (x64) desde la página oficial de Oracle.
2. Ejecutarlo con las opciones por defecto; se instala en `C:\Program Files\Java\jdk-21`.
3. Abrir una terminal nueva y comprobar la versión.
Comando:
```
java -version
```
Explicación: Muestra la versión de Java que está primero en el PATH. Debe ser 21; con otra versión el proyecto no compila porque el `pom.xml` declara `<java.version>21</java.version>`.
Evidencia:
resultado: Versión de Java instalada
```resultado
> java -version
java version "21.0.6" 2025-01-21 LTS
Java(TM) SE Runtime Environment (build 21.0.6+8-LTS-188)
Java HotSpot(TM) 64-Bit Server VM (build 21.0.6+8-LTS-188, mixed mode, sharing)
```
Resultado esperado: La primera línea dice `java version "21.0.6"`.
Error frecuente: `"java" no se reconoce como un comando interno o externo`.
Solución: Cerrar la terminal y abrir una nueva para que lea el PATH actualizado; si persiste, reinstalar el JDK.
Verificación: `java -version` responde con la versión 21.
:::

:::paso 3.1.2 Configurar JAVA_HOME
Objetivo: Que Maven use el JDK 21 y no otro Java instalado en el equipo.
Acción:
1. Abrir PowerShell.
2. Crear la variable de usuario `JAVA_HOME` apuntando a la carpeta del JDK 21.
3. Cerrar la terminal y abrir otra (la variable solo vale en ventanas nuevas).
Comando:
```
setx JAVA_HOME "C:\Program Files\Java\jdk-21"
```
Explicación: Maven no usa el `java` del PATH, sino el de `JAVA_HOME`. En el equipo de desarrollo había varios Java (JDK 21, JDK 17 y Java 8) y `java -version` mostraba 21 mientras `JAVA_HOME` apuntaba al JDK 8. `setx` guarda la variable para el usuario de forma permanente.
Evidencia:
resultado: Valor real de JAVA_HOME
```resultado
> echo $env:JAVA_HOME
C:\Program Files\Java\jdk-21
```
Resultado esperado: `echo $env:JAVA_HOME` en una terminal nueva muestra `C:\Program Files\Java\jdk-21`.
Error frecuente: Maven falla al compilar con `class file has wrong version 61.0, should be 52.0`.
Solución: Es la señal de que `JAVA_HOME` apunta a Java 8 (versión de clase 52) y no a Java 21. Corregir la variable con `setx` y abrir una terminal nueva.
Verificación: `.\mvnw.cmd -v` muestra `Java version: 21.0.6` (procedimiento 3.2.2).
:::

:::paso 3.1.3 Instalar Git
Objetivo: Tener control de versiones para trabajar con el repositorio del equipo en GitHub.
Acción:
1. Descargar Git para Windows desde su página oficial.
2. Ejecutar el instalador con las opciones por defecto (incluye Git Bash).
3. Abrir una terminal nueva y comprobar la versión.
Comando:
```
git --version
```
Explicación: Muestra la versión de Git instalada. Git se usa para clonar el repositorio `Ikonzoom/LegadoSeguro` y trabajar en la rama `feature/backend-base`.
Evidencia:
resultado: Versión de Git
```resultado
> git --version
git version 2.55.0.windows.3
```
Resultado esperado: Aparece `git version 2.x`.
Error frecuente: Windows muestra avisos `LF will be replaced by CRLF` al agregar archivos.
Solución: Son inofensivos: el repositorio trae un `.gitattributes` que normaliza los finales de línea.
Verificación: `git --version` responde con la versión.
:::

:::paso 3.1.4 Instalar IntelliJ IDEA Community 2024.1
Objetivo: Disponer del entorno de desarrollo para editar, compilar y ejecutar el proyecto.
Acción:
1. Descargar **IntelliJ IDEA Community Edition 2024.1** para Windows desde la página de JetBrains.
2. Ejecutar el instalador; marcar **Add "bin" folder to the PATH** y la asociación con archivos `.java`.
3. Abrir IntelliJ y aceptar la configuración inicial.
Comando:
No aplica.
Explicación: La edición Community es gratuita y suficiente para un proyecto Maven con Spring Boot. No trae el soporte especial de Spring (no hay tipo de ejecución «Spring Boot» ni campo *Active profiles*), por eso la aplicación se ejecuta como una configuración de tipo **Application** (procedimiento 3.2.5). La interfaz nueva de IntelliJ oculta la barra de menús: el menú **File** está dentro del botón **☰** de la esquina superior izquierda.
Evidencia:
![Pantalla de bienvenida de IntelliJ IDEA Community 2024.1](docs/capturas/3-intellij-bienvenida.png)
Resultado esperado: IntelliJ abre la pantalla de bienvenida con **New Project**, **Open** y **Get from VCS**.
Error frecuente: No se encuentra el menú **File** para abrir la configuración.
Solución: Pulsar **☰** (menú principal) → **File**, o usar el atajo **Ctrl + Alt + S** para abrir **Settings** directamente.
Verificación: **Help → About** muestra la versión 2024.1.
:::

:::paso 3.1.5 Instalar PostgreSQL 17 y pgAdmin 4
Objetivo: Instalar el gestor de base de datos del proyecto y su herramienta gráfica.
Acción:
1. Descargar el instalador de PostgreSQL 17 para Windows desde la página oficial.
2. En los componentes dejar marcados **PostgreSQL Server**, **pgAdmin 4** y **Command Line Tools**.
3. Escribir y guardar en un lugar privado la contraseña del usuario `postgres`; dejar el puerto **5432**.
4. Abrir una terminal nueva y comprobar la versión del cliente.
Comando:
```
psql --version
```
Explicación: `psql` es la consola de PostgreSQL. Si el comando no se reconoce, la carpeta `C:\Program Files\PostgreSQL\17\bin` no está en el PATH; los scripts del proyecto (`scripts/configurar-postgres.ps1`) la buscan igual en esa ruta. La contraseña de `postgres` será el valor de `DB_PASSWORD` en el `.env`.
Evidencia:
resultado: Versión de PostgreSQL
```resultado
> psql --version
psql (PostgreSQL) 17.9
```
Resultado esperado: Aparece `psql (PostgreSQL) 17.x`.
Error frecuente: `"psql" no se reconoce como un comando interno o externo`.
Solución: Agregar `C:\Program Files\PostgreSQL\17\bin` al PATH del usuario o llamar al programa con su ruta completa: `& "C:\Program Files\PostgreSQL\17\bin\psql.exe" --version`.
Verificación: El servicio **postgresql-x64-17** aparece **En ejecución** en `services.msc`.
:::

:::paso 3.1.6 Conectarse al servidor con pgAdmin
Objetivo: Comprobar que el servidor PostgreSQL responde y tener una vista gráfica de las bases.
Acción:
1. Abrir **pgAdmin 4** desde el menú Inicio.
2. En el panel izquierdo desplegar **Servers → PostgreSQL 17**.
3. Escribir la contraseña de `postgres` (se puede marcar **Save password** en el equipo propio).
Comando:
No aplica.
Explicación: pgAdmin se conecta a `localhost:5432` con el usuario `postgres`. Desde aquí se revisan las tablas que crea la aplicación (sección de base de datos) y se ejecutan consultas con **Query Tool**.
Evidencia:
![pgAdmin 4 conectado al servidor PostgreSQL 17](docs/capturas/3-pgadmin-servidor.png)
Resultado esperado: Se despliegan **Databases**, **Login/Group Roles** y **Tablespaces** del servidor.
Error frecuente: `password authentication failed for user "postgres"`.
Solución: Escribir la contraseña definida durante la instalación; si se olvidó, restablecerla editando temporalmente `pg_hba.conf` (método `trust`), cambiarla con `ALTER USER postgres PASSWORD '...'` y volver a dejar `scram-sha-256`.
Verificación: El nodo **PostgreSQL 17** queda conectado (sin el ícono de desconexión).
:::

:::paso 3.1.7 Instalar Postman
Objetivo: Probar la API REST protegida con JWT.
Acción:
1. Descargar Postman para Windows desde su página oficial e instalarlo.
2. Abrirlo (se puede usar sin cuenta con **Lightweight API Client** o creando una cuenta gratuita).
3. Importar la colección del proyecto: **Import** → `docs/postman/LegadoSeguro.postman_collection.json`.
Comando:
No aplica.
Explicación: La colección ya trae las peticiones del login, que guardan el token en las variables `{{token}}` y `{{tokenAdmin}}`, y las peticiones que lo envían en `Authorization: Bearer`. Incluye la carpeta «Pruebas de seguridad» (401 sin token, 403 por rol y 401 con token alterado).
Evidencia:
resultado: Peticiones reales de la colección de Postman
```resultado
> Select-String -Path docs\postman\LegadoSeguro.postman_collection.json -Pattern '"name"'
"name": "LegadoSeguro API (JWT)"
"name": "1. Autenticación"
"name": "Login propietario (guarda {{token}})"
"name": "Login administrador (guarda {{tokenAdmin}})"
"name": "Login con clave incorrecta (401)"
"name": "Quién soy (datos del token)"
"name": "2. Propietario (rol PROPIETARIO)"
"name": "3. Administrador (rol ADMINISTRADOR)"
"name": "4. Pruebas de seguridad"
"name": "Sin token (401)"
"name": "Propietario intenta administrar (403)"
"name": "Token alterado (401)"
```
Resultado esperado: La colección **LegadoSeguro** aparece en el panel izquierdo con sus carpetas.
Error frecuente: Las peticiones responden `Could not send request` porque la aplicación no está en ejecución.
Solución: Ejecutar primero la aplicación (sección 4.5) y revisar que la URL use el puerto correcto (8080 u 8081).
Verificación: «Login propietario» responde 200 con `token`, `tipo: Bearer`, `expiraEn` y `rol`.
:::

El **navegador** (Chrome o Edge) no requiere instalación adicional. Sus herramientas de desarrollo (**F12 → Application → Cookies**) permiten comprobar que el JWT viaja en la cookie `LS_TOKEN` y que no existe `JSESSIONID`.

### 3.2 Preparar IntelliJ para el proyecto

:::paso 3.2.1 Abrir el proyecto como proyecto Maven
Objetivo: Que IntelliJ reconozca el proyecto, sus dependencias y la versión de Java.
Acción:
1. Clonar el repositorio o ubicar la carpeta local `LegadoSeguroWebInt`.
2. En IntelliJ: **☰ → File → Open** y elegir la **carpeta raíz** (la que contiene `pom.xml`), no `src`.
3. Si pregunta, elegir **Open as Project** y **Trust Project**.
4. Revisar en **File → Project Structure → Project** que el SDK sea **21**.
Comando:
No aplica.
Explicación: IntelliJ lee el `pom.xml` y descarga las dependencias en `C:\Users\<usuario>\.m2\repository`. Si se abre una subcarpeta, no encuentra el `pom.xml` y trata el proyecto como Java simple.
Evidencia:
![Proyecto abierto en IntelliJ con la ventana Maven a la derecha](docs/capturas/3-intellij-proyecto-abierto.png)
Resultado esperado: A la derecha aparece la ventana **Maven** con el proyecto **LegadoSeguro** y sus fases (*Lifecycle*).
Error frecuente: Al compilar aparece `java: error: release version 5 not supported`.
Solución: IntelliJ no cargó el `pom.xml` como proyecto Maven y usó la versión 5 por defecto. Clic derecho en `pom.xml` → **Add as Maven Project** (o **Maven → Reload project**). El `pom.xml` declara además `maven.compiler.source` y `maven.compiler.target` en 21.
Verificación: El ícono de `pom.xml` muestra la «m» de Maven y la compilación ya no reclama por la versión 5.
:::

:::paso 3.2.2 Verificar el Maven Wrapper desde la terminal
Objetivo: Confirmar que el proyecto compila con su propio Maven, sin instalar Maven en el equipo.
Acción:
1. Abrir la terminal de IntelliJ (**Alt + F12**) en la raíz del proyecto.
2. Ejecutar el wrapper con la opción `-v`.
Comando:
```
.\mvnw.cmd -v
```
Explicación: `mvnw.cmd` lee `.mvn/wrapper/maven-wrapper.properties`, descarga la distribución indicada (Apache Maven 3.10.0) en `.m2\wrapper\dists` la primera vez y la usa. `-v` muestra la versión de Maven y el Java que usará, que debe ser el de `JAVA_HOME`.
Evidencia:
resultado: Versión de Maven del wrapper y Java que usa
```resultado
> .\mvnw.cmd -v
Apache Maven 3.10.0 (c43a36b8d67be7e0805a411bc0898af1a51f5472)
Maven home: C:\Users\Katy\.m2\wrapper\dists\apache-maven-3.10.0\2aaba761688b1a6ea5a46e7e5f4d5406ed7a75ee8da95e5e3079863a23461c9b
Java version: 21.0.6, vendor: Oracle Corporation, runtime: C:\Program Files\Java\jdk-21
Default locale: es_PE, platform encoding: UTF-8, time zone: America/Lima
OS name: "windows 10", version: "10.0", arch: "amd64", family: "windows"
```
Resultado esperado: `Apache Maven 3.10.0` y `Java version: 21.0.6`.
Error frecuente: En PowerShell, `mvnw.cmd` sin `.\` no se reconoce.
Solución: PowerShell no ejecuta programas de la carpeta actual sin la ruta: escribir `.\mvnw.cmd`. En el Símbolo del sistema sí funciona `mvnw.cmd`.
Verificación: La salida muestra el runtime `C:\Program Files\Java\jdk-21`.
:::

:::paso 3.2.3 Usar el Maven integrado de IntelliJ (todo el código en rojo)
Objetivo: Que IntelliJ 2024.1 importe las dependencias y deje de marcar el código en rojo.
Acción:
1. Abrir **Settings** con **Ctrl + Alt + S** (o **☰ → File → Settings**).
2. Ir a **Build, Execution, Deployment → Build Tools → Maven**.
3. En **Maven home path** elegir **Bundled (Maven 3)** y pulsar **OK**.
4. En la ventana **Maven** (derecha) pulsar el botón de flechas circulares **Reload All Maven Projects** y esperar a que termine la descarga.
Comando:
No aplica.
Explicación: Por defecto IntelliJ intenta importar el proyecto con el Maven del wrapper (`Use Maven wrapper`), que es la versión 3.10.0. IntelliJ 2024.1 no logra importar con esa versión, así que no carga ninguna dependencia y el editor no encuentra Spring. El Maven que trae IntelliJ (**Bundled**) sí lo importa. La terminal no se ve afectada: `.\mvnw.cmd` sigue usando 3.10.0 para compilar, probar y empaquetar.
Evidencia:
![Settings de Maven con Maven home path en Bundled (Maven 3)](docs/capturas/3-intellij-maven-bundled.png)
![Proyecto sin errores después de Reload All Maven Projects](docs/capturas/3-intellij-reload-maven.png)
Resultado esperado: Las importaciones `org.springframework...` dejan de estar en rojo y en **External Libraries** aparecen las librerías de Spring Boot 4.1.2.
Error frecuente: Todo el código aparece en rojo con el mensaje `Cannot resolve symbol 'springframework'`, aunque `.\mvnw.cmd` compila bien desde la terminal.
Solución: Cambiar **Maven home path** a **Bundled (Maven 3)** y ejecutar **Reload All Maven Projects**, como se indica en la acción.
Verificación: Abrir `LegadoSeguroApplication.java`: `@SpringBootApplication` ya no está subrayado y **Build → Build Project** termina sin errores.
:::

:::paso 3.2.4 Activar el procesamiento de anotaciones (Lombok)
Objetivo: Que IntelliJ reconozca los getters y setters que genera Lombok.
Acción:
1. **Settings → Build, Execution, Deployment → Compiler → Annotation Processors**.
2. Marcar **Enable annotation processing** y elegir **Obtain processors from project classpath**.
3. Si IntelliJ lo sugiere, instalar o habilitar el plugin **Lombok** (en 2024.1 viene incluido).
Comando:
```xml
<annotationProcessorPaths>
    <path>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
    </path>
</annotationProcessorPaths>
```
Explicación: Las entidades usan `@Getter`, `@Setter` y `@NoArgsConstructor` de Lombok. Esas anotaciones generan código durante la compilación; sin procesamiento de anotaciones, métodos como `getNombre()` «no existen» para el IDE. El `pom.xml` declara a Lombok como procesador en `maven-compiler-plugin` para la compilación con Maven.
Evidencia:
![Annotation Processors activado en IntelliJ](docs/capturas/3-intellij-annotation-processing.png)
Resultado esperado: Las llamadas como `rol.getNombre()` no se marcan en rojo.
Error frecuente: `cannot find symbol: method getNombre()` al compilar desde IntelliJ.
Solución: Activar **Enable annotation processing** y recompilar con **Build → Rebuild Project**.
Verificación: **Build → Build Project** termina sin errores de símbolos.
:::

:::paso 3.2.5 Ejecutar desde IntelliJ y comprobar que usa PostgreSQL
Objetivo: Ejecutar la aplicación desde IntelliJ sobre PostgreSQL, para que los datos no se pierdan al reiniciar, y confirmarlo en la consola.
Acción:
1. Abrir `LegadoSeguroApplication.java` y pulsar el triángulo verde junto a `main` (crea la configuración **LegadoSeguroApplication**). No hace falta escribir nada en **Program arguments**.
2. En la consola de **Run**, buscar la línea `No active profile set, falling back to 1 default profile: "postgres"`.
3. Esperar `Started LegadoSeguroApplication` y, a continuación, la línea `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.
Comando:
```
.\mvnw.cmd spring-boot:run
```
Explicación: `application.properties` declara `spring.profiles.default=postgres`: si no se indica ningún perfil, Spring Boot activa `postgres`, carga `application-postgres.properties` y se conecta a la base real `legadoseguro`. La clase `config/AvisoBaseDatos` escribe al terminar de arrancar qué base se está usando; si fuera H2 en memoria, escribe una advertencia (WARN). El comando de terminal sirve igual que el triángulo verde de IntelliJ. Antecedente: en la versión anterior, sin perfil se usaba **H2 en memoria** con `ddl-auto=create-drop`, la base se creaba vacía en cada arranque y la cuenta registrada desaparecía al reiniciar; por eso había que escribir `--spring.profiles.active=postgres` en **Program arguments** (en IntelliJ Community no existe el campo **Active profiles**). Para que ese olvido no vuelva a ocurrir, el valor por defecto pasó a ser `postgres` (procedimiento 11.2.3).
Evidencia:
resultado: Arranque sin indicar perfil: PostgreSQL por defecto (consola)
```resultado
> .\mvnw.cmd spring-boot:run
2026-12-04T09:31:56.569-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : No active profile set, falling back to 1 default profile: "postgres"
2026-12-04T09:32:17.205-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : Started LegadoSeguroApplication in 22.994 seconds (process running for 25.504)
2026-12-04T09:32:17.776-05:00  INFO 20240 --- [LegadoSeguro] [           main] com.legadoseguro.config.AvisoBaseDatos   : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
resultado: Antecedente con la versión anterior, sin perfil: H2 en memoria y cuentas de demostración recreadas en cada reinicio (extracto de logs/legadoseguro.log)
```resultado
> type logs\legadoseguro.log
2026-12-04T02:30:25.460-05:00  INFO 24636 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication   : No active profile set, falling back to 1 default profile: "default"
2026-12-04T02:30:37.449-05:00  INFO 24636 --- [LegadoSeguro] [main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-1 - Added connection conn0: url=jdbc:h2:mem:legadoseguro user=SA
2026-12-04T02:30:58.571-05:00  INFO 24636 --- [LegadoSeguro] [main] com.legadoseguro.config.DatosIniciales   : Cuentas de demostración creadas: admin@legadoseguro.pe y propietario@legadoseguro.pe (clave: legadoseguro.demo.password)
```
resultado: Antecedente con la versión anterior, indicando el perfil en Program arguments (extracto de logs/legadoseguro.log)
```resultado
> type logs\legadoseguro.log
2026-12-04T02:43:13.476-05:00  INFO 10712 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication   : The following 1 profile is active: "postgres"
	Database JDBC URL [jdbc:postgresql://localhost:5432/legadoseguro]
	Database version: 17.9
2026-12-04T02:43:33.629-05:00  INFO 10712 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication   : Started LegadoSeguroApplication in 21.463 seconds (process running for 23.379)
```
Resultado esperado: Sin escribir ningún argumento, la consola muestra `falling back to 1 default profile: "postgres"` y `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.
Error frecuente: Se registra una cuenta nueva, se reinicia la aplicación y al iniciar sesión aparece **«Correo o contraseña incorrectos.»**. En la consola aparece el WARN `Base de datos EN MEMORIA (H2): lo que se registre se BORRA al reiniciar…` (con la versión anterior se leía `falling back to 1 default profile: "default"` y `url=jdbc:h2:mem:legadoseguro`).
Solución: La cuenta sí se guardó, pero en H2 en memoria, que se borra al detener la aplicación: la configuración de ejecución tiene otro perfil en **Program arguments** o en la variable `SPRING_PROFILES_ACTIVE` (por ejemplo, el perfil `pruebas`, que es solo para JUnit). Borrar ese argumento (o escribir `--spring.profiles.active=postgres`), volver a ejecutar y registrar la cuenta de nuevo: ahora queda en PostgreSQL.
Verificación: Registrar una cuenta, detener y volver a ejecutar la aplicación, e iniciar sesión: la cuenta sigue existiendo. En pgAdmin, `SELECT correo FROM usuario;` la muestra.
:::

### 3.3 Verificación final del entorno

:::paso 3.3.1 Verificar todas las herramientas
Objetivo: Confirmar que el entorno está completo antes de crear o ejecutar el proyecto.
Acción: Abrir una terminal nueva en la raíz del proyecto y ejecutar los cuatro comandos seguidos.
Comando:
```
java -version
.\mvnw.cmd -v
git --version
psql --version
```
Explicación: Es la comprobación mínima del entorno. Si alguno falla, se vuelve al procedimiento de instalación correspondiente (3.1.1, 3.2.2, 3.1.3 o 3.1.5).
Evidencia:
resultado: Versiones del entorno de desarrollo
```resultado
> java -version
java version "21.0.6" 2025-01-21 LTS

> .\mvnw.cmd -v
Apache Maven 3.10.0 (c43a36b8d67be7e0805a411bc0898af1a51f5472)
Java version: 21.0.6, vendor: Oracle Corporation, runtime: C:\Program Files\Java\jdk-21

> git --version
git version 2.55.0.windows.3

> psql --version
psql (PostgreSQL) 17.9
```
Resultado esperado: Cuatro respuestas con versión: Java 21, Maven 3.10.0 sobre Java 21, Git 2.x y PostgreSQL 17.
Error frecuente: Un comando no se reconoce porque la terminal se abrió antes de instalar el programa.
Solución: Cerrar la terminal y abrir una nueva.
Verificación: Ninguno de los cuatro comandos muestra mensajes de error.
:::

## 4. Creación inicial del proyecto

En esta sección se crea el esqueleto Spring Boot, se revisan el `pom.xml` y la estructura de paquetes, se configuran las propiedades, los perfiles y el archivo `.env`, y se ejecuta la aplicación por primera vez. La aplicación arranca siempre con PostgreSQL (perfil por defecto `postgres`), así que antes del primer arranque deben existir la base `legadoseguro` (procedimiento 6.1.1) y el `.env` con `DB_PASSWORD` (procedimiento 4.4.3).

### 4.1 Esqueleto del proyecto

:::paso 4.1.1 Generar el proyecto con Spring Initializr
Objetivo: Obtener un proyecto Maven de Spring Boot listo para compilar.
Acción:
1. Entrar a **start.spring.io**.
2. Elegir: **Project** Maven, **Language** Java, **Spring Boot** 4.1.x, **Packaging** Jar, **Java** 21.
3. Completar los metadatos: **Group** `com.legadoseguro`, **Artifact** `legadoseguro`, **Name** `LegadoSeguro`, **Description** «Plataforma web de gestión de legado y testamento digital», **Package name** `com.legadoseguro`.
4. Agregar las dependencias base: Spring Web, Spring Data JPA, Validation, Spring Boot Actuator, H2 Database, PostgreSQL Driver y Lombok.
5. Pulsar **Generate**, descomprimir el `.zip` y copiar su contenido (`pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `src/`) en la raíz del repositorio, conservando el `.gitignore` del repositorio.
Comando:
No aplica.
Explicación: Initializr genera el `pom.xml` con el padre `spring-boot-starter-parent`, el Maven Wrapper y la clase principal en el paquete `com.legadoseguro`. Spring Boot necesita un paquete base: si las clases quedan en el paquete por defecto, no encuentra los componentes. Las demás dependencias (Thymeleaf, Security, OAuth2 Resource Server, Mail, POI, Guava, web-push, springdoc…) se agregaron al `pom.xml` a medida que se construyó cada módulo.
Evidencia:
![Spring Initializr con Maven, Java 21 y las dependencias del proyecto (hoy ofrece 4.1.3; el proyecto se creó con 4.1.2)](docs/capturas/4-spring-initializr.png)
Resultado esperado: Se descarga `legadoseguro.zip` con el esqueleto del proyecto.
Error frecuente: Buscar el driver de SQL Server como `mssql` en Initializr y no encontrarlo.
Solución: Su identificador es `sqlserver` (MS SQL Server Driver). En el proyecto final se mantiene solo para el perfil opcional `sqlserver`; la base principal es PostgreSQL.
Verificación: La carpeta descomprimida contiene `pom.xml`, `mvnw.cmd` y `src/main/java/com/legadoseguro/LegadoSeguroApplication.java`.
:::

:::paso 4.1.2 Revisar la estructura Maven en el repositorio
Objetivo: Confirmar que el esqueleto quedó en la raíz del repositorio con la estructura estándar de Maven.
Acción:
1. Abrir una terminal en la raíz del repositorio.
2. Listar el contenido y comprobar el remoto del equipo.
Comando:
```
ls
git remote -v
```
Explicación: Maven espera el código en `src/main/java`, los recursos en `src/main/resources` y las pruebas en `src/test/java`. La raíz además guarda la documentación (`docs/`), los scripts de mantenimiento (`scripts/`) y los archivos de despliegue (`Dockerfile`, `render.yaml`). `target/` es la carpeta que genera Maven al compilar y no se sube a Git.
Evidencia:
resultado: Contenido de la raíz del repositorio (recortado)
```resultado
> ls
Dockerfile
README.md
docs
logs
mvnw
mvnw.cmd
pom.xml
render.yaml
respaldos
scripts
src
target
```
resultado: Repositorio remoto del equipo
```resultado
> git remote -v
origin	https://github.com/Ikonzoom/LegadoSeguro.git (fetch)
origin	https://github.com/Ikonzoom/LegadoSeguro.git (push)
```
Resultado esperado: En la raíz están `pom.xml`, `mvnw.cmd` y `src`, y el remoto `origin` apunta a `Ikonzoom/LegadoSeguro`.
Error frecuente: Copiar el contenido del `.zip` dentro de una subcarpeta (`LegadoSeguroWebInt/legadoseguro/pom.xml`).
Solución: Mover `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/` y `src/` a la raíz del repositorio y borrar la subcarpeta vacía.
Verificación: `.\mvnw.cmd -v` funciona desde la raíz (procedimiento 3.2.2).
:::

### 4.2 El pom.xml y sus dependencias

:::paso 4.2.1 Revisar el padre de Spring Boot y la versión de Java
Objetivo: Fijar la versión de Spring Boot y de Java con las que se compila el proyecto.
Acción:
1. Abrir `pom.xml`.
2. Revisar el bloque `<parent>`, las coordenadas del proyecto y las propiedades.
Comando:
```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.2</version>
    <relativePath/> <!-- lookup parent from repository -->
</parent>
<groupId>com.legadoseguro</groupId>
<artifactId>legadoseguro</artifactId>
<version>0.0.1-SNAPSHOT</version>
<name>LegadoSeguro</name>
<description>Plataforma web de gestión de legado y testamento digital</description>
<properties>
    <java.version>21</java.version>
    <maven.compiler.source>21</maven.compiler.source>
    <maven.compiler.target>21</maven.compiler.target>
</properties>
```
Explicación: El padre `spring-boot-starter-parent` 4.1.2 fija versiones compatibles de todas las librerías de Spring, Hibernate, Tomcat y H2: por eso la mayoría de dependencias no llevan `<version>`. Las propiedades `maven.compiler.source` y `target` en 21 se agregaron para que IntelliJ no compile con la versión 5 por defecto. El artefacto final se llama `legadoseguro-0.0.1-SNAPSHOT.jar`.
Evidencia:
Resultado esperado: IntelliJ no marca errores en el `pom.xml` y la ventana Maven muestra **LegadoSeguro**.
Error frecuente: Usar springdoc 2.x con Spring Boot 4: la aplicación no arranca por incompatibilidad.
Solución: Con Spring Boot 4 se usa `springdoc-openapi-starter-webmvc-ui` **3.x** (el proyecto usa 3.2.0).
Verificación: `.\mvnw.cmd -v` y la recarga de Maven terminan sin errores.
:::

Tabla: Dependencias del proyecto agrupadas por función
| Función | Dependencias (artifactId) |
|---|---|
| Web y vista | `spring-boot-starter-webmvc`, `spring-boot-starter-thymeleaf`, `thymeleaf-extras-springsecurity6` |
| Datos | `spring-boot-starter-data-jpa`, `postgresql`, `h2`, `spring-boot-h2console`, `mssql-jdbc` |
| Seguridad | `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-resource-server` |
| Validación y monitoreo | `spring-boot-starter-validation`, `spring-boot-starter-actuator` |
| Integraciones | `spring-boot-starter-mail`, `web-push`, `bcprov-jdk18on` |
| Librerías del sílabo | `poi-ooxml` (Excel), `guava`, `commons-lang3` |
| API y utilidades | `springdoc-openapi-starter-webmvc-ui`, `lombok` |
| Pruebas | `spring-boot-starter-actuator-test`, `-data-jpa-test`, `-validation-test`, `-webmvc-test`, `-security-test` |

:::paso 4.2.2 Agregar las dependencias por capa
Objetivo: Contar con todas las librerías que usa el sistema, agrupadas por su función.
Acción:
1. Agregar al bloque `<dependencies>` del `pom.xml` las dependencias de la tabla anterior.
2. Pulsar **Reload All Maven Projects** en IntelliJ.
Comando:
```xml
<!-- Vista (la "V" de MVC): plantillas HTML generadas en el servidor -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>
<!-- Login, sesión, roles y BCrypt -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<!-- JWT: firma (HS256) y verificación del token en cada petición, sin sesiones -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
</dependency>
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
    <scope>runtime</scope>
</dependency>
```
Explicación: En Spring Boot 4 el starter web se llama `spring-boot-starter-webmvc` y los de prueba son `spring-boot-starter-*-test`. Los drivers de base de datos van con `scope runtime` porque el código no los usa directamente, solo JDBC. El plugin `maven-surefire-plugin` se configura para que las pruebas **no** lean el `.env` (nunca llaman a RENIEC, Niubiz, correo ni push reales).
Evidencia:
resultado: Dependencias declaradas en el pom.xml (artifactId)
```resultado
> dependencias del pom (artifactId)
spring-boot-starter-parent legadoseguro spring-boot-h2console spring-boot-starter-actuator spring-boot-starter-data-jpa spring-boot-starter-validation spring-boot-starter-webmvc h2 postgresql spring-boot-starter-mail poi-ooxml guava commons-lang3 web-push bcprov-jdk18on mssql-jdbc spring-boot-starter-thymeleaf spring-boot-starter-security spring-boot-starter-security-oauth2-resource-server thymeleaf-extras-springsecurity6 springdoc-openapi-starter-webmvc-ui lombok spring-boot-starter-actuator-test spring-boot-starter-data-jpa-test spring-boot-starter-validation-test spring-boot-starter-webmvc-test spring-boot-starter-security-test spring-boot-maven-plugin maven-surefire-plugin maven-compiler-plugin lombok lombok 
```
Resultado esperado: Tras recargar Maven, **External Libraries** muestra las librerías y no hay dependencias en rojo.
Error frecuente: Escribir `spring-boot-starter-web` (nombre de Spring Boot 3) y que Maven no encuentre la versión.
Solución: Usar los nombres de Spring Boot 4: `spring-boot-starter-webmvc` y los starters de prueba por módulo.
Verificación: `.\mvnw.cmd test` termina con todas las pruebas en verde (36 pruebas al final del proyecto).
:::

### 4.3 Clase principal y paquetes

:::paso 4.3.1 Configurar la clase principal
Objetivo: Tener el punto de entrada de la aplicación con la zona horaria de Perú y las tareas programadas activadas.
Acción:
1. Abrir `src/main/java/com/legadoseguro/LegadoSeguroApplication.java`.
2. Agregar `@EnableScheduling` y fijar la zona horaria antes de arrancar.
Comando:
```java
package com.legadoseguro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class LegadoSeguroApplication {

	public static void main(String[] args) {
		java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Lima"));
		SpringApplication.run(LegadoSeguroApplication.class, args);
	}

}
```
Explicación: `@SpringBootApplication` activa la configuración automática y busca componentes en `com.legadoseguro` y sus subpaquetes. `@EnableScheduling` permite que `MonitoreoService` revise la inactividad cada hora con `@Scheduled`. La zona `America/Lima` hace que las fechas de vencimiento y de inactividad se calculen con la hora de Perú, sin depender de la configuración del servidor.
Evidencia:
Resultado esperado: Junto al método `main` aparece el triángulo verde para ejecutar.
Error frecuente: Crear una clase `@Service` o `@Controller` fuera de `com.legadoseguro` (por ejemplo en `com.otro`): Spring no la encuentra y lanza `NoSuchBeanDefinitionException`.
Solución: Crear todas las clases dentro de `com.legadoseguro` o sus subpaquetes.
Verificación: En el log de arranque aparece `Found 38 JPA repository interfaces`, señal de que se encontraron todos los repositorios.
:::

:::paso 4.3.2 Crear los paquetes por capa
Objetivo: Organizar el código en un paquete por responsabilidad, siguiendo MVC y DAO.
Acción:
1. En IntelliJ, clic derecho en `com.legadoseguro` → **New → Package**.
2. Crear `config`, `controller` (con `controller.api`), `dao`, `dto`, `model`, `security`, `service` y `util`.
3. Crear en `src/main/resources` las carpetas `templates` (vistas) y `static` (CSS, JavaScript, íconos).
Comando:
```
ls src/main/java/com/legadoseguro
```
Explicación: Cada paquete tiene una sola responsabilidad: `model` (entidades), `dao` (repositorios), `service` (reglas de negocio), `controller` (páginas) y `controller/api` (REST), `dto` (formularios y respuestas), `config` (seguridad, CORS, datos iniciales), `security` (JWT) y `util` (cifrado, IP, límite de intentos). Así se cumple la separación entre interfaz, negocio y datos (RNF-22).
Evidencia:
resultado: Paquetes del proyecto
```resultado
> ls src/main/java/com/legadoseguro
LegadoSeguroApplication.java
config
controller
dao
dto
model
security
service
util
view
```
resultado: Número de clases por paquete al terminar el proyecto
```resultado
> conteo de clases por paquete
config: 6
controller: 22
controller/api: 4
dao: 38
dto: 7
model: 38
security: 3
service: 29
util: 3
```
Resultado esperado: Los paquetes aparecen en el árbol del proyecto bajo `com.legadoseguro`.
Error frecuente: Crear las carpetas con el explorador de Windows dentro de `src/main/java` sin el nivel `com/legadoseguro`.
Solución: Crearlas desde IntelliJ con **New → Package** sobre `com.legadoseguro`, que arma la ruta correcta.
Verificación: Cada clase nueva empieza con `package com.legadoseguro.<paquete>;` sin errores. La carpeta `view` solo guarda un README del esquema inicial; las vistas reales están en `templates/`.
:::

### 4.4 Propiedades, perfiles y archivo .env

:::paso 4.4.1 Escribir application.properties (PostgreSQL por defecto y H2 solo para las pruebas)
Objetivo: Definir la configuración común, dejar PostgreSQL como perfil por defecto y reservar una base en memoria para las pruebas automáticas.
Acción:
1. Abrir `src/main/resources/application.properties`.
2. Configurar el nombre, la importación del `.env`, el perfil por defecto `postgres`, los valores de H2 en modo PostgreSQL para las pruebas, la zona horaria, el cifrado, el monitoreo, los logs y el puerto.
Comando:
```properties
spring.application.name=LegadoSeguro

# Claves locales (las mismas del .env de LegadoSeguro JS). El archivo .env está en .gitignore: nunca se sube.
spring.config.import=optional:file:.env[.properties]

# Base de datos: la aplicación siempre arranca con PostgreSQL (application-postgres.properties) desde IntelliJ,
# java -jar o scripts\iniciar.ps1, así todo lo registrado se conserva. La clave va en el .env (DB_PASSWORD).
spring.profiles.default=postgres

# H2 en memoria (modo PostgreSQL): solo la usan las pruebas automáticas JUnit (perfil «pruebas»); el perfil postgres la reemplaza.
spring.datasource.url=jdbc:h2:mem:legadoseguro;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1
spring.datasource.username=sa
spring.datasource.password=
spring.jpa.hibernate.ddl-auto=create-drop

# Cifrado AES-256-GCM: en producción definir la variable ENCRYPTION_KEY
legadoseguro.cifrado.clave=${ENCRYPTION_KEY:}

# Monitoreo de inactividad: primera pasada al minuto de arrancar y luego cada hora
legadoseguro.monitoreo.retraso-inicial=PT1M
legadoseguro.monitoreo.cada=PT1H

# Logs en archivo (Logback): logs/legadoseguro.log, rotación diaria, 30 días
logging.file.name=logs/legadoseguro.log
logging.logback.rollingpolicy.max-history=30

# Puerto: Render y otros servicios lo indican con la variable PORT
server.port=${PORT:8080}
```
Explicación: `spring.profiles.default=postgres` es el perfil que Spring Boot activa cuando no se indica ninguno; un perfil indicado con `--spring.profiles.active` lo reemplaza. Los valores de H2 quedan en este archivo como base común: el perfil `postgres` los sobrescribe con los de `application-postgres.properties`, y el perfil `pruebas` de JUnit, que no tiene archivo propio, los usa tal cual. H2 en `MODE=PostgreSQL` acepta la misma sintaxis que PostgreSQL, de modo que el código funciona igual en ambos. `create-drop` crea las tablas al arrancar y las borra al detener: ideal para pruebas, nunca para datos reales. `${ENCRYPTION_KEY:}` lee la variable del `.env` o del sistema y, si no existe, deja el valor vacío. `${PORT:8080}` usa 8080 salvo que el servicio de nube indique otro puerto.
Evidencia:
Resultado esperado: Sin indicar perfil, la aplicación arranca con `postgres` (`jdbc:postgresql://localhost:5432/legadoseguro`); solo las pruebas JUnit usan `jdbc:h2:mem:legadoseguro`.
Error frecuente: Poner una contraseña o clave real directamente en `application.properties`, que sí se sube a GitHub.
Solución: Escribir solo la referencia `${VARIABLE}` y guardar el valor en el `.env` (procedimiento 4.4.3).
Verificación: En los archivos `.properties` las claves solo aparecen como referencias `${VARIABLE}`, nunca con su valor.
:::

Tabla: Perfiles de la aplicación
| Perfil | Base de datos | `ddl-auto` | Uso |
|---|---|---|---|
| `postgres` (por defecto, también sin indicar perfil) | PostgreSQL 17 local | `update` | Desarrollo con datos reales y demostración |
| `pruebas` | H2 en memoria | `create-drop` | Solo pruebas automáticas JUnit (`@ActiveProfiles("pruebas")`) |
| `supabase` | PostgreSQL en la nube | `update` | Despliegue opcional |
| `sqlserver` | SQL Server local | `validate` | Alternativa (requiere TLS 1.2) |

:::paso 4.4.2 Crear los perfiles de base de datos
Objetivo: Cambiar de base de datos sin tocar el código, solo eligiendo un perfil.
Acción:
1. Crear en `src/main/resources` los archivos `application-postgres.properties`, `application-supabase.properties` y `application-sqlserver.properties`.
2. En el perfil `postgres`, leer la conexión de variables con valores por defecto.
Comando:
```properties
# Perfil PostgreSQL local (PostgreSQL 17).
# Es el perfil por defecto (spring.profiles.default=postgres): no hace falta indicarlo. La clave va en el .env (DB_PASSWORD).
spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:legadoseguro}
spring.datasource.username=${DB_USER:postgres}
spring.datasource.password=${DB_PASSWORD}
# Crea o actualiza las 39 tablas a partir de las entidades JPA (nunca borra datos)
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
```
Explicación: Spring Boot carga siempre `application.properties` y, encima, el archivo del perfil activo (`application-<perfil>.properties`), cuyos valores reemplazan a los comunes. El perfil `postgres` es el perfil por defecto (`spring.profiles.default=postgres` en `application.properties`), así que se activa aunque no se escriba el argumento que indica el comentario del archivo. Usa `ddl-auto=update`: crea las tablas que falten y agrega columnas nuevas, sin borrar datos. El perfil `supabase` apunta a PostgreSQL en la nube con SSL y un pool pequeño; `sqlserver` se conserva como alternativa y usa `validate`.
Evidencia:
resultado: Archivos de configuración en src/main/resources
```resultado
> ls src/main/resources
application-postgres.properties
application-sqlserver.properties
application-supabase.properties
application.properties
datos
static
templates
```
Resultado esperado: Existen los cuatro archivos `application*.properties`.
Error frecuente: Arrancar con el perfil `postgres` sin `DB_PASSWORD`: la conexión falla con `password authentication failed for user "postgres"`.
Solución: Definir `DB_PASSWORD` en el `.env` (procedimiento 4.4.3) o ejecutar `scripts\configurar-postgres.ps1`, que la pide oculta y la guarda.
Verificación: Al arrancar sin argumentos, el log muestra `falling back to 1 default profile: "postgres"` y `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro` (procedimiento 3.2.5).
:::

Tabla: Variables del archivo .env
| Variable | Obligatoria | Para qué |
|---|---|---|
| `DB_PASSWORD` | Sí (perfil `postgres`) | Contraseña de PostgreSQL |
| `DB_USER`, `DB_HOST`, `DB_PORT`, `DB_NAME` | No | Por defecto `postgres`, `localhost`, `5432`, `legadoseguro` |
| `JWT_SECRET` | Recomendada | Clave con la que se firman los JWT |
| `ENCRYPTION_KEY` | Recomendada | Clave del cifrado AES-256-GCM (no cambiarla después de guardar datos) |
| `DNI_PROVIDER`, `DNI_API_TOKEN` | No | Consulta de DNI y RUC |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM` | No | Correo de códigos y avisos |
| `BREVO_API_KEY` | Sí en Render | Correo por la API web de Brevo (Render gratuito bloquea SMTP) |
| `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD`, `NIUBIZ_ENV` | No | Pasarela de pago en ambiente de pruebas |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | No | Notificaciones push |
| `CORS_ORIGENES`, `URL_BASE`, `COMERCIO_RUC` | No | Orígenes de la API, dirección pública y RUC del comprobante |

:::paso 4.4.3 Crear el archivo .env y protegerlo de Git
Objetivo: Guardar las claves fuera del código y del repositorio.
Acción:
1. Copiar la plantilla `.env.example` de la raíz del repositorio (junto a `pom.xml`) con el nombre `.env`.
2. Reemplazar los valores `<...>` por los propios, una variable por línea con el formato `NOMBRE=valor` (sin comillas ni espacios alrededor del `=`). Solo `DB_PASSWORD` es obligatoria.
3. Confirmar que `.gitignore` contiene la línea `.env`.
Comando:
```
Copy-Item .env.example .env

DB_PASSWORD=********
JWT_SECRET=********
ENCRYPTION_KEY=********
```
Explicación: `.env.example` sí se sube a GitHub: es una plantilla con todas las variables, comentadas por grupo (base de datos, seguridad, DNI, correo, Niubiz, push) y con valores `<...>` para reemplazar; no contiene ninguna clave real. Sin las variables opcionales la aplicación funciona igual y omite el servicio correspondiente. La línea `spring.config.import=optional:file:.env[.properties]` de `application.properties` hace que Spring lea el `.env` como si fuera un archivo de propiedades; `optional:` evita un error si el archivo no existe. Las variables se pueden definir también como variables de entorno del sistema (así se hace en Render). `JWT_SECRET` debe tener al menos 32 caracteres; si falta, `JwtService` avisa en el log y usa una clave solo para desarrollo.
Evidencia:
resultado: Git confirma que el .env está ignorado
```resultado
> git check-ignore -v .env
.gitignore:25:.env	.env
```
Resultado esperado: Git indica que `.env` está ignorado por la línea 25 de `.gitignore` y el archivo no aparece en `git status`.
Error frecuente: La primera variable del `.env` no se lee porque el archivo se guardó en UTF-8 **con BOM** (un carácter invisible queda pegado al nombre).
Solución: Guardar el `.env` en UTF-8 sin BOM (en IntelliJ: barra inferior → **UTF-8**; el script `configurar-postgres.ps1` ya lo escribe así).
Verificación: Con `ENCRYPTION_KEY` definida, el log de arranque ya no muestra `Falta legadoseguro.cifrado.clave (variable ENCRYPTION_KEY)`.
:::

### 4.5 Primera ejecución

:::paso 4.5.1 Ejecutar la aplicación por primera vez
Objetivo: Comprobar que el proyecto compila y arranca conectado a PostgreSQL.
Acción:
1. Confirmar que existe la base `legadoseguro` (procedimiento 6.1.1) y que el `.env` tiene `DB_PASSWORD` (procedimiento 4.4.3).
2. Abrir una terminal en la raíz del proyecto (o pulsar ▶ junto a `main` en IntelliJ).
3. Ejecutar la aplicación con el plugin de Spring Boot, sin perfiles ni argumentos.
4. Esperar el mensaje `Started LegadoSeguroApplication` y abrir `http://localhost:8080` en el navegador.
Comando:
```
.\mvnw.cmd spring-boot:run
```
Explicación: `spring-boot:run` compila y arranca la aplicación con Tomcat embebido. Sin perfil se activa `postgres` (`spring.profiles.default`): Hibernate crea o actualiza las tablas en `legadoseguro`, `DatosIniciales` carga los catálogos (roles, tipos de activo, bancos, documentos, planes, guías legales) y crea las cuentas de demostración, y `AvisoBaseDatos` confirma la base usada. Para detenerla se pulsa **Ctrl + C**.
Evidencia:
resultado: Primer arranque sin indicar perfil (consola)
```resultado
> .\mvnw.cmd spring-boot:run
2026-12-04T09:31:56.569-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : No active profile set, falling back to 1 default profile: "postgres"
2026-12-04T09:32:17.205-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : Started LegadoSeguroApplication in 22.994 seconds (process running for 25.504)
2026-12-04T09:32:17.776-05:00  INFO 20240 --- [LegadoSeguro] [           main] com.legadoseguro.config.AvisoBaseDatos   : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
![Pantalla de inicio de sesión en http://localhost:8080/login](docs/informe/capturas/01-login.png)
Resultado esperado: La consola muestra `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro` después de `Started LegadoSeguroApplication` y el navegador muestra la portada; **Ingresar** lleva al inicio de sesión.
Error frecuente: Al arrancar sin `ENCRYPTION_KEY` aparece la advertencia `Falta legadoseguro.cifrado.clave (variable ENCRYPTION_KEY): se usa una clave solo para desarrollo`.
Solución: Definir `ENCRYPTION_KEY` en el `.env` antes de guardar cualquier dato real (después no se debe cambiar). Si el error es `password authentication failed for user "postgres"`, revisar `DB_PASSWORD` (procedimiento 6.1.2).
Verificación: Iniciar sesión con `propietario@legadoseguro.pe` y la contraseña de `legadoseguro.demo.password`: se abre el dashboard.
:::

:::paso 4.5.2 Resolver el puerto 8080 ocupado
Objetivo: Arrancar la aplicación aunque otro programa esté usando el puerto 8080.
Acción:
1. Identificar el proceso que ocupa el puerto.
2. Detenerlo si es una ejecución anterior de LegadoSeguro, o arrancar en otro puerto.
Comando:
```
netstat -ano | findstr :8080
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```
Explicación: Solo un programa puede escuchar en un puerto. Suele pasar cuando queda abierta una ejecución anterior (por ejemplo, una en IntelliJ y otra en la terminal) u otro proyecto local. `netstat` muestra el PID del proceso; con `--server.port=8081` la aplicación usa otro puerto sin cambiar ningún archivo.
Evidencia:
resultado: Error real de arranque con el puerto ocupado (extracto de logs/legadoseguro.log)
```resultado
> type logs\legadoseguro.log
***************************
APPLICATION FAILED TO START
***************************
Description:
Web server failed to start. Port 8080 was already in use.
Action:
Identify and stop the process that's listening on port 8080 or configure this application to listen on another port.
```
Resultado esperado: Con el puerto libre (o con 8081), el log muestra `Tomcat started on port 8081 (http)` y la aplicación abre en `http://localhost:8081`.
Error frecuente: `Web server failed to start. Port 8080 was already in use.`
Solución: Detener la ejecución anterior (botón rojo **Stop** en IntelliJ o **Ctrl + C** en la terminal). Si el puerto lo usa otro proyecto, no cerrar procesos ajenos: arrancar LegadoSeguro con `--server.port=8081`.
Verificación: `netstat -ano | findstr :8080` ya no lista ningún proceso, o la aplicación responde en el puerto 8081.
:::

:::paso 4.5.3 Comprobar la salud de la aplicación
Objetivo: Confirmar con Spring Boot Actuator que la aplicación y su base de datos están operativas.
Acción:
1. Con la aplicación en ejecución, abrir en el navegador `http://localhost:8080/actuator/health`.
2. Revisar que se creó el archivo de registro `logs\legadoseguro.log`.
Comando:
```
http://localhost:8080/actuator/health
```
Explicación: `/actuator/health` es público (lo permite `SecurityConfig`) y responde si la aplicación y la conexión a la base funcionan. Las demás rutas de Actuator (`/actuator/metrics`) son solo para el administrador. Esta misma ruta usa Render como *Health Check Path*.
Evidencia:
![Respuesta de /actuator/health con status UP](docs/capturas/4-actuator-health.png)
Resultado esperado: El navegador muestra `{"status":"UP"}`.
Error frecuente: El navegador redirige a `/login` al abrir `/actuator/metrics`.
Solución: Es lo esperado: solo `/actuator/health` es público; las métricas requieren iniciar sesión como administrador.
Verificación: `/actuator/health` responde `UP` y `logs\legadoseguro.log` contiene la línea `Started LegadoSeguroApplication`.
:::


## 5. Git y GitHub

Git guarda el historial del proyecto en el equipo y GitHub lo respalda en la nube para que el equipo trabaje sobre el mismo código (GitHub, 2026). El repositorio del curso es **Ikonzoom/LegadoSeguro**; al inicio estuvo en la cuenta `aakiaradelina-boop` y luego se trasladó, por eso más adelante se actualiza la dirección del remoto. La versión Spring Boot se desarrolla en la rama `feature/backend-base` y se integra a `main` mediante un *Pull Request* revisado por el equipo.

### 5.1 Repositorio y rama de trabajo

:::paso 5.1.1 Clonar el repositorio del equipo
Objetivo: Obtener en el equipo local una copia del repositorio con todo su historial.
Acción:
1. En GitHub, abrir el repositorio `Ikonzoom/LegadoSeguro` y pulsar **Code → HTTPS → Copiar**.
2. En Git Bash, ubicarse en la carpeta del curso y clonar el repositorio.
3. Entrar a la carpeta creada y abrirla en IntelliJ IDEA (**File → Open**).
Comando:
```
cd "/e/UTP/CICLO 06/INTEGRADOR I"
git clone https://github.com/Ikonzoom/LegadoSeguro.git LegadoSeguroWebInt
cd LegadoSeguroWebInt
```
Explicación: `git clone` descarga el repositorio completo (archivos, ramas y commits) y registra la dirección de GitHub con el nombre `origin`. El último argumento (`LegadoSeguroWebInt`) es el nombre de la carpeta local; si se omite, Git usa el nombre del repositorio.
Evidencia:
![Botón Code del repositorio Ikonzoom/LegadoSeguro con la dirección HTTPS](docs/capturas/05-github-clonar-repositorio.png)
Resultado esperado: Se crea la carpeta `LegadoSeguroWebInt` con `pom.xml`, `src/`, `docs/` y `scripts/`.
Error frecuente: `Repository not found` al clonar.
Solución: Comprobar que la cuenta de GitHub tenga acceso al repositorio (invitación aceptada en **Settings → Collaborators**) y que la dirección sea la de `Ikonzoom`, no la anterior.
Verificación: Ejecutar `git log --oneline` dentro de la carpeta y ver los commits del equipo.
:::

:::paso 5.1.2 Crear la rama de trabajo feature/backend-base
Objetivo: Desarrollar el backend sin modificar directamente la rama principal `main`.
Acción:
1. Crear la rama `feature/backend-base` a partir de `main` y cambiarse a ella.
2. Listar las ramas locales y remotas para confirmar en cuál se está trabajando.
Comando:
```
git switch main
git pull
git switch -c feature/backend-base
git branch -a
```
Explicación: `git switch -c` crea la rama y se cambia a ella en un solo paso. Trabajar en una rama propia permite que el equipo revise los cambios antes de unirlos a `main`. En `git branch -a` el asterisco marca la rama actual y las líneas `remotes/origin/...` son las ramas que existen en GitHub.
Evidencia:
resultado: Ramas locales y remotas del repositorio (git branch -a)
```resultado
> git branch -a
* feature/backend-base
  main
  remotes/origin/HEAD -> origin/main
  remotes/origin/docs/U1-planificacion
  remotes/origin/feature/backend-base
  remotes/origin/main
```
Resultado esperado: El asterisco aparece junto a `feature/backend-base`.
Error frecuente: `fatal: a branch named 'feature/backend-base' already exists`.
Solución: La rama ya existe (por ejemplo, la creó otra integrante y se descargó con `git pull`): cambiarse a ella con `git switch feature/backend-base`.
Verificación: `git status` muestra en la primera línea `On branch feature/backend-base` (o `En la rama feature/backend-base`).
:::

:::paso 5.1.3 Excluir del repositorio claves, logs, respaldos y compilados
Objetivo: Evitar que contraseñas, registros, copias de la base de datos y archivos generados lleguen a GitHub.
Acción:
1. Abrir el archivo `.gitignore` de la raíz (Spring Initializr ya trae las reglas de Maven y de los IDE).
2. Agregar al final las reglas propias del proyecto: `logs/`, `.idea/`, `.env` y `respaldos/`.
3. Comprobar con `git check-ignore` que esas rutas quedan excluidas.
Comando:
```
target/
...
# Logs de la aplicación y configuración local del IDE
logs/
.idea/

# Claves y credenciales locales (NUNCA subir a GitHub)
.env

# Respaldos de la base de datos (scripts/respaldo-bd.ps1)
respaldos/
```
Explicación: Git no considera los archivos que coinciden con una regla del `.gitignore`. `.env` guarda las claves (`DB_PASSWORD`, `JWT_SECRET`, `ENCRYPTION_KEY` y otras); `logs/` contiene `legadoseguro.log`, que la aplicación genera al ejecutarse; `respaldos/` guarda las copias de la base creadas por `scripts/respaldo-bd.ps1`; `target/` es el resultado de compilar con Maven y se vuelve a generar con `mvnw.cmd package`. `git check-ignore -v` indica qué línea del `.gitignore` excluye cada ruta.
Evidencia:
resultado: Reglas del .gitignore que excluyen las claves, los logs, los respaldos y el compilado
```resultado
> git check-ignore -v .env logs respaldos target
.gitignore:25:.env	.env
.gitignore:21:logs/	logs
.gitignore:28:respaldos/	respaldos
.gitignore:1:target/	target
```
Resultado esperado: Cada ruta aparece con la línea del `.gitignore` que la excluye; `git status` ya no lista `.env`, `logs/`, `respaldos/` ni `target/`.
Error frecuente: El `.env` aparece en `git status` aunque está en el `.gitignore`.
Solución: El archivo se agregó al repositorio antes de crear la regla. Quitarlo del índice sin borrarlo del disco con `git rm --cached .env`, hacer commit y cambiar las claves que se hayan expuesto.
Verificación: `git status --short` no muestra ninguna de las rutas excluidas.
:::

### 5.2 Commit, push y Pull Request

:::paso 5.2.1 Registrar los cambios en un commit
Objetivo: Guardar en el historial local la versión Spring Boot del sistema con un mensaje que describa lo realizado.
Acción:
1. Revisar los archivos modificados con `git status`.
2. Agregar los cambios y confirmar el commit con un mensaje descriptivo.
Comando:
```
git status
git add .
git commit -m "LegadoSeguro en Spring Boot MVC: 10 módulos, JWT sin sesiones, PostgreSQL, pruebas y plan de mantenimiento"
```
Explicación: `git add .` prepara todos los cambios que no están excluidos por el `.gitignore` y `git commit -m` los guarda con un mensaje. Un buen mensaje dice qué se logró, no solo qué archivo cambió. `git show --stat` muestra el autor, la fecha y el resumen de archivos del commit.
Evidencia:
resultado: Commit de la versión Spring Boot en la rama feature/backend-base (git show --stat)
```resultado
> git show --stat e0a96e1
commit e0a96e1
Autor: Katheryn Pardo
Fecha: 2026-12-03
Mensaje: LegadoSeguro en Spring Boot MVC: 10 módulos, JWT sin sesiones, PostgreSQL, pruebas y plan de mantenimiento

 .dockerignore                                      |  11 +
 .gitattributes                                     |   2 +
 .gitignore                                         |  14 +
 .mvn/wrapper/maven-wrapper.properties              |   3 +
 Dockerfile                                         |  27 +
 README.md                                          |  56 +-
 docs/INSTALACION.md                                | 137 +++
 ...
 .../java/com/legadoseguro/FlujoCompletoTest.java   | 146 ++++
 .../legadoseguro/LegadoSeguroApplicationTests.java |  13 +
 .../com/legadoseguro/config/SeguridadTest.java     | 175 ++++
 .../legadoseguro/service/UsuarioServiceTest.java   | 103 +++
 245 files changed, 15629 insertions(+), 24 deletions(-)
```
Resultado esperado: Git muestra el resumen de archivos del commit y ninguno de ellos es `.env`, `logs/` ni `respaldos/`.
Error frecuente: `Author identity unknown` (Git no sabe quién hace el commit).
Solución: Configurar una sola vez el nombre y el correo: `git config --global user.name "Nombre Apellido"` y `git config --global user.email "correo@ejemplo.com"`.
Verificación: `git log --oneline -1` muestra el commit en la rama `feature/backend-base`.
:::

:::paso 5.2.2 Subir la rama a GitHub
Objetivo: Publicar la rama `feature/backend-base` en GitHub para que el equipo pueda revisarla.
Acción: Con la rama actual en `feature/backend-base`, subirla y dejarla enlazada a su copia remota.
Comando:
```
git push -u origin feature/backend-base
```
Explicación: `git push` envía los commits locales a GitHub. La opción `-u` enlaza la rama local con `origin/feature/backend-base`; a partir de ese momento basta con escribir `git push`. El enlace queda guardado en la configuración del repositorio.
Evidencia:
resultado: Rama local enlazada con su copia en GitHub
```resultado
> git config --get branch.feature/backend-base.remote
origin
> git config --get branch.feature/backend-base.merge
refs/heads/feature/backend-base
```
Resultado esperado: GitHub muestra el aviso «feature/backend-base had recent pushes» con el botón **Compare & pull request**.
Error frecuente: `Authentication failed` o `Permission denied` al subir.
Solución: Iniciar sesión en GitHub desde la ventana que abre Git Credential Manager, o usar un token personal en lugar de la contraseña. Si el error es de permiso, pedir al dueño del repositorio que agregue la cuenta como colaboradora.
Verificación: `git branch -a` lista `remotes/origin/feature/backend-base`.
:::

:::paso 5.2.3 Crear el Pull Request hacia main
Objetivo: Proponer la integración de la rama de trabajo a la rama principal para que el equipo la revise.
Acción:
1. En GitHub, pulsar **Compare & pull request** (o **Pull requests → New pull request**).
2. Elegir `base: main` y `compare: feature/backend-base`.
3. Escribir un título y una descripción con los módulos implementados, cómo ejecutar el sistema (perfil `postgres`) y cómo probarlo.
4. Asignar como revisora a la otra integrante del equipo y pulsar **Create pull request**.
Comando: No aplica.
Explicación: El *Pull Request* (PR) muestra la diferencia entre las dos ramas y permite comentar cada línea antes de unirla a `main`. Mientras no se apruebe, `main` no cambia: por eso `origin/main` todavía apunta al último commit del README y la versión Spring Boot está solo en `feature/backend-base`.
Evidencia:
![Pull Request de feature/backend-base hacia main en Ikonzoom/LegadoSeguro](docs/capturas/05-github-pull-request.png)
Resultado esperado: El PR queda en estado **Open**, con el commit de la versión Spring Boot y el aviso «This branch has no conflicts with the base branch». Número del PR: **#1** («Backend completo en Spring Boot MVC con JWT y PostgreSQL»).
Error frecuente: GitHub indica «There isn't anything to compare».
Solución: La rama no tiene commits distintos de `main` o se eligieron mal las ramas: revisar que `compare` sea `feature/backend-base` y que el `git push` del paso 5.2.2 haya terminado sin error.
Verificación: La pestaña **Pull requests** del repositorio lista el PR abierto.
:::

:::paso 5.2.4 Revisar el Pull Request y atender las observaciones
Objetivo: Asegurar que el código que llega a `main` fue revisado por el equipo.
Acción:
1. La revisora abre la pestaña **Files changed**, comenta las líneas que deben corregirse y elige **Review changes → Comment / Request changes / Approve**.
2. La autora corrige en su equipo, en la misma rama, y vuelve a subir los cambios.
3. Con la aprobación, se pulsa **Merge pull request** y luego **Delete branch** si la rama ya no se usará.
Comando:
```
git switch feature/backend-base
git add .
git commit -m "Corrige observaciones de la revisión del PR"
git push
```
Explicación: Cada `git push` a la rama del PR actualiza el PR automáticamente; no hace falta abrir uno nuevo. La revisión cruzada detecta errores antes de que afecten a `main` y deja registro de quién aprobó cada cambio.
Evidencia:
![Pestaña Files changed del Pull Request #1: los archivos que se revisan antes del merge](docs/capturas/05-github-revision-pull-request.png)
Resultado esperado: Tras el *merge*, el PR #1 muestra el estado **Merged** («KatherynPardo merged 2 commits into main from feature/backend-base») y la rama `main` contiene el commit de unión `fe38c73 Merge pull request #1`.
Error frecuente: «This branch has conflicts that must be resolved».
Solución: Traer los cambios de `main` a la rama (`git switch feature/backend-base` y `git merge origin/main` después de `git fetch`), resolver los archivos marcados en IntelliJ (**Git → Resolve Conflicts**), hacer commit y `git push`.
Verificación: Después del *merge*, `git log --oneline origin/main` incluye el commit de la versión Spring Boot.
:::

:::paso 5.2.5 Actualizar la dirección del remoto porque el repositorio se movió
Objetivo: Que `git pull` y `git push` apunten a la nueva ubicación del repositorio (`Ikonzoom`) y no a la anterior (`aakiaradelina-boop`).
Acción:
1. Revisar la dirección actual con `git remote -v`.
2. Cambiarla por la nueva con `git remote set-url`.
3. Comprobar de nuevo con `git remote -v`.
Comando:
```
git remote -v
git remote set-url origin https://github.com/Ikonzoom/LegadoSeguro.git
git remote -v
```
Explicación: Cuando un repositorio se transfiere a otra cuenta, GitHub redirige la dirección antigua durante un tiempo, pero lo correcto es actualizar el remoto en cada copia local. `git remote set-url` solo cambia la dirección guardada en `.git/config`; no modifica archivos ni commits. Los commits antiguos conservan en su mensaje la dirección anterior, lo que muestra de dónde venía el repositorio.
Evidencia:
resultado: Commits anteriores que se hicieron con la dirección antigua del repositorio
```resultado
> git log --oneline --grep=aakiaradelina
acf3da3 Merge branch 'main' of https://github.com/aakiaradelina-boop/LegadoSeguro
dda141d Merge branch 'main' of https://github.com/aakiaradelina-boop/LegadoSeguro
a8fe357 Merge branch 'main' of https://github.com/aakiaradelina-boop/LegadoSeguro
```
resultado: Remoto actualizado a la nueva ubicación (git remote -v)
```resultado
> git remote -v
origin	https://github.com/Ikonzoom/LegadoSeguro.git (fetch)
origin	https://github.com/Ikonzoom/LegadoSeguro.git (push)
```
Resultado esperado: Las dos líneas de `origin` (fetch y push) muestran `https://github.com/Ikonzoom/LegadoSeguro.git`.
Error frecuente: `fatal: No such remote 'origin'`.
Solución: El repositorio local no tiene remoto con ese nombre: agregarlo con `git remote add origin https://github.com/Ikonzoom/LegadoSeguro.git`.
Verificación: `git fetch` termina sin errores y `git branch -a` sigue listando las ramas `remotes/origin/...`.
:::

## 6. Base de datos en PostgreSQL

LegadoSeguro usa **PostgreSQL 17** como gestor relacional (PostgreSQL Global Development Group, 2026). No se ejecuta ningún script de tablas a mano: al arrancar con el perfil `postgres`, Hibernate crea o actualiza las 39 tablas a partir de las entidades JPA del paquete `model`, y la clase `DatosIniciales` carga los catálogos y los datos de demostración. La contraseña de la base nunca se escribe en el código: se guarda en el archivo `.env`, que está excluido de Git.

### 6.1 Creación de la base y conexión

:::paso 6.1.1 Crear la base legadoseguro y guardar la clave en el .env
Objetivo: Tener la base de datos vacía `legadoseguro` y la contraseña de PostgreSQL disponible para la aplicación sin escribirla en el código.
Acción:
1. Comprobar que PostgreSQL está instalado con `psql --version`.
2. Desde la raíz del repositorio, en PowerShell, ejecutar `scripts\configurar-postgres.ps1`.
3. Escribir la contraseña del usuario `postgres` cuando el script la pida (no se ve en pantalla).
Comando:
```
psql --version
powershell -ExecutionPolicy Bypass -File scripts\configurar-postgres.ps1
```
```
$segura = Read-Host 'Clave del usuario postgres' -AsSecureString
...
$existe = & $psql -w -U postgres -h localhost -tAc "SELECT 1 FROM pg_database WHERE datname = 'legadoseguro'"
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
[IO.File]::WriteAllLines($envArchivo, [string[]]$lineas, (New-Object Text.UTF8Encoding($false)))
```
Explicación: `Read-Host -AsSecureString` pide la clave sin mostrarla. El script consulta `pg_database` para saber si la base ya existe y solo la crea si falta, así se puede ejecutar varias veces. Luego escribe la variable `DB_PASSWORD` en el `.env` de la raíz, conservando las demás variables, en UTF-8 sin BOM para que Spring Boot lea bien la primera línea. Al final borra la variable temporal `PGPASSWORD` de la sesión. Si se prefiere hacerlo a mano, se crea la base con `CREATE DATABASE legadoseguro;` en pgAdmin y se copia `.env.example` como `.env`, reemplazando `<...>` en `DB_PASSWORD` (procedimiento 4.4.3).
Evidencia:
resultado: Versión de PostgreSQL instalada
```resultado
> psql --version
psql (PostgreSQL) 17.9
```
resultado: Comprobación real: la base legadoseguro existe y tiene sus tablas
```resultado
> SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
 tablas 
--------
     39
(1 fila)
```
Resultado esperado: El script muestra «Base legadoseguro creada.» (o «La base legadoseguro ya existe.») y «Clave guardada en el .env (archivo local, no se sube a GitHub).».
Error frecuente: «No se pudo conectar: revisa la clave de postgres.».
Solución: La contraseña escrita no es la del usuario `postgres` definida al instalar PostgreSQL, o el servicio está detenido. Revisar en **Servicios de Windows** que `postgresql-x64-17` esté en ejecución y volver a ejecutar el script.
Verificación: En pgAdmin, **Servers → PostgreSQL 17 → Databases** muestra `legadoseguro`.
:::

:::paso 6.1.2 Ejecutar con el perfil postgres (por defecto)
Objetivo: Conectar la aplicación a la base `legadoseguro` local usando las variables del `.env`.
Acción:
1. Revisar `src/main/resources/application-postgres.properties`.
2. Ejecutar la aplicación desde IntelliJ (▶ junto a `main`) o con `.\mvnw.cmd spring-boot:run`, sin argumentos: el perfil `postgres` es el perfil por defecto. Fuera del IDE, `scripts\iniciar.ps1` arranca el `.jar` con el mismo perfil.
3. Revisar en la consola la línea `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.
Comando:
```
# application.properties: lee el .env de la raíz y usa postgres si no se indica otro perfil
spring.config.import=optional:file:.env[.properties]
spring.profiles.default=postgres

# application-postgres.properties
spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:legadoseguro}
spring.datasource.username=${DB_USER:postgres}
spring.datasource.password=${DB_PASSWORD}
# Crea o actualiza las 39 tablas a partir de las entidades JPA (nunca borra datos)
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
```
Explicación: `spring.config.import` hace que Spring Boot lea el `.env` como si fuera un archivo de propiedades. En el perfil `postgres`, `${DB_PASSWORD}` toma la clave guardada en el paso anterior; `DB_HOST`, `DB_PORT`, `DB_NAME` y `DB_USER` tienen valores por defecto (`localhost`, `5432`, `legadoseguro`, `postgres`). Gracias a `spring.profiles.default=postgres` el perfil se activa sin escribir ningún argumento; `--spring.profiles.active=postgres` sigue siendo válido si se quiere indicar de forma explícita. Las variables opcionales del `.env` están descritas en la plantilla `.env.example`.
Evidencia:
resultado: Arranque sin argumentos conectado a PostgreSQL (consola; misma salida del procedimiento 3.2.5)
```resultado
> .\mvnw.cmd spring-boot:run
2026-12-04T09:31:56.569-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : No active profile set, falling back to 1 default profile: "postgres"
2026-12-04T09:32:17.776-05:00  INFO 20240 --- [LegadoSeguro] [           main] com.legadoseguro.config.AvisoBaseDatos   : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
Resultado esperado: La consola muestra `falling back to 1 default profile: "postgres"` y `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`, y la aplicación queda disponible en `http://localhost:8080`.
Error frecuente: `FATAL: password authentication failed for user "postgres"` o `Could not resolve placeholder 'DB_PASSWORD'`.
Solución: Falta `DB_PASSWORD` en el `.env` o el `.env` no está en la raíz del repositorio (la carpeta de trabajo de la configuración de ejecución debe ser la raíz). Volver a ejecutar `scripts\configurar-postgres.ps1`.
Verificación: Iniciar sesión con una cuenta, detener la aplicación, volver a arrancarla y comprobar que los datos registrados siguen ahí.
:::

### 6.2 Tablas y datos iniciales

:::paso 6.2.1 Generar las 39 tablas desde las entidades JPA
Objetivo: Crear el modelo físico de la base a partir de las clases del paquete `model`, sin escribir `CREATE TABLE` a mano.
Acción:
1. Arrancar la aplicación con el perfil `postgres` (paso 6.1.2).
2. En la consola psql (o en el Query Tool de pgAdmin) conectarse a `legadoseguro` y contar las tablas del esquema `public`.
3. Listar las tablas con `\dt`.
Comando:
```
psql -U postgres -d legadoseguro
SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
\dt
```
Explicación: Con `spring.jpa.hibernate.ddl-auto=update`, Hibernate compara cada clase anotada con `@Entity` y `@Table` con la base: crea las tablas y columnas que faltan y nunca borra datos. Por eso la primera ejecución crea las 39 tablas y las siguientes solo agregan lo nuevo. Las relaciones (`@ManyToOne`, `@JoinColumn`) se convierten en llaves foráneas.
Evidencia:
resultado: Número de tablas creadas en el esquema public
```resultado
> SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
 tablas 
--------
     39
(1 fila)
```
resultado: Tablas de la base legadoseguro (\dt)
```resultado
> \dt
                  Listado de relaciones
 Esquema |           Nombre           | Tipo  |   Due    
---------+----------------------------+-------+----------
 public  | actividad_usuario          | tabla | postgres
 public  | activo_beneficiario        | tabla | postgres
 public  | activo_digital             | tabla | postgres
 public  | alerta_inactividad         | tabla | postgres
 public  | auditoria                  | tabla | postgres
 public  | beneficiario               | tabla | postgres
 public  | caja_cifrada               | tabla | postgres
 public  | codigo_verificacion        | tabla | postgres
 public  | comprobante_serie          | tabla | postgres
 public  | confirmacion_beneficiario  | tabla | postgres
 public  | detalle_tarjeta            | tabla | postgres
 public  | documento_heredero         | tabla | postgres
 public  | entidad_financiera         | tabla | postgres
 public  | entrega                    | tabla | postgres
 public  | guia_legal                 | tabla | postgres
 public  | historial_monto            | tabla | postgres
 public  | mensaje_postumo            | tabla | postgres
 public  | notificacion               | tabla | postgres
 public  | objecion                   | tabla | postgres
 public  | orientacion_legal_generada | tabla | postgres
 public  | pago                       | tabla | postgres
 public  | parte_llave                | tabla | postgres
 public  | plan                       | tabla | postgres
 public  | proceso_activo             | tabla | postgres
 public  | proceso_liberacion         | tabla | postgres
 public  | reclamo                    | tabla | postgres
 public  | regla_liberacion           | tabla | postgres
 public  | reporte_fallecimiento      | tabla | postgres
 public  | requisito_documental       | tabla | postgres
 public  | requisito_tipo             | tabla | postgres
 public  | rol                        | tabla | postgres
 public  | suscripcion                | tabla | postgres
 public  | suscripcion_push           | tabla | postgres
 public  | tipo_activo                | tabla | postgres
 public  | token_recuperacion         | tabla | postgres
 public  | usuario                    | tabla | postgres
 public  | validacion_externa         | tabla | postgres
 public  | validador_externo          | tabla | postgres
 public  | verificacion_beneficiario  | tabla | postgres
(39 filas)
```
Resultado esperado: La consulta devuelve `39` y `\dt` lista las 39 tablas con dueño `postgres`.
Error frecuente: La consulta devuelve `0`.
Solución: psql está conectado a otra base, o la aplicación se ejecutó con otro perfil (por ejemplo `pruebas`, que usa H2 en memoria). Conectarse con `-d legadoseguro` y revisar que la consola muestre `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`; si no, quitar el argumento de perfil de **Program arguments**.
Verificación: En pgAdmin, **legadoseguro → Schemas → public → Tables** muestra 39 tablas.
:::

:::paso 6.2.2 Cargar los catálogos con DatosIniciales
Objetivo: Que la base tenga, desde el primer arranque, los datos que el sistema necesita para funcionar: roles, tipos de activo, bancos, documentos requeridos, planes, guías legales y series de comprobantes.
Acción:
1. Crear la clase `config/DatosIniciales.java` con un `CommandLineRunner` que se ejecuta al terminar de arrancar.
2. Cargar cada catálogo solo si su tabla está vacía.
Comando:
```
@Bean
CommandLineRunner sembrarDatos(RolRepository roles, UsuarioRepository usuarios, TipoActivoRepository tipos, ...) {
    return args -> tx.executeWithoutResult(estado -> {
        if (roles.count() == 0) {
            roles.saveAll(List.of(
                    new Rol(SecurityConfig.PROPIETARIO, "Persona que registra su legado digital"),
                    new Rol(SecurityConfig.BENEFICIARIO, "Heredero designado"),
                    new Rol(SecurityConfig.ADMINISTRADOR, "Gestiona la plataforma")));
        }
        ...
        if (planes.count() == 0) {
            planes.saveAll(List.of(plan("Básico", "FREE", "0.00", "Gratis. 1 heredero", 1),
                    plan("Premium", "PREMIUM", "9.90", "Hasta 2 herederos", 2),
                    plan("Familiar", "PREMIUM", "19.90", "Herederos ilimitados", null)));
        }
        if (series.count() == 0) {
            series.saveAll(List.of(serie("B001", "BOLETA"), serie("F001", "FACTURA")));
        }
        ...
    });
}
```
Explicación: Cada bloque `if (repositorio.count() == 0)` hace que la carga sea idempotente: se puede arrancar la aplicación las veces que sea sin duplicar filas. `TransactionTemplate` agrupa toda la carga en una transacción. Además de roles, planes y series, la clase carga 6 tipos de activo (red social, correo, cuenta bancaria, billetera de cripto, tarjeta de crédito y de débito, con su categoría de sensibilidad), 18 entidades financieras, 6 documentos requeridos, 4 guías legales y las preguntas del asistente desde `datos/guia-asistente.txt`.
Evidencia:
resultado: Planes cargados por DatosIniciales
```resultado
> SELECT nombre, precio, limite_herederos, estado FROM plan ORDER BY precio;
  nombre  | precio | limite_herederos | estado 
----------+--------+------------------+--------
 Básico   |   0.00 |                1 | ACTIVO
 Premium  |   9.90 |                2 | ACTIVO
 Familiar |  19.90 |                  | ACTIVO
(3 filas)
```
Resultado esperado: La tabla `plan` tiene los planes Básico (gratis, 1 heredero), Premium (S/ 9.90, hasta 2 herederos) y Familiar (S/ 19.90, sin límite: `limite_herederos` vacío).
Error frecuente: Al arrancar aparece `duplicate key value violates unique constraint`.
Solución: Se insertaron datos a mano con los mismos valores únicos que la semilla. Dejar que la semilla cargue los catálogos (solo actúa si la tabla está vacía) o borrar las filas manuales.
Verificación: Reiniciar la aplicación y repetir la consulta: siguen apareciendo solo 2 filas.
:::

:::paso 6.2.3 Crear los datos de demostración y verificarlos
Objetivo: Contar con cuentas y datos de ejemplo para probar todos los roles sin registrarlos a mano.
Acción:
1. Dejar `legadoseguro.demo.habilitado=true` en `application.properties`.
2. Arrancar la aplicación con la base vacía: `DatosIniciales` crea el administrador, un propietario con 3 activos, 2 herederos, una regla de liberación y un validador externo.
3. Comprobar con consultas que los usuarios y sus roles quedaron registrados.
Comando:
```
if (demo && usuarios.count() == 0) {
    sembrarDemo(roles, usuarios, tipos, entidades, activos, beneficiarios, asignaciones, reglas, validadores,
            encoder.encode(passwordDemo), cifrado);
    log.info("Cuentas de demostración creadas: admin@legadoseguro.pe y propietario@legadoseguro.pe (clave: legadoseguro.demo.password)");
}
```
```
SELECT id_usuario, correo, estado FROM usuario ORDER BY id_usuario;
SELECT r.nombre AS rol, count(u.id_usuario) AS usuarios FROM rol r LEFT JOIN usuario u ON u.id_rol = r.id_rol GROUP BY r.nombre ORDER BY r.nombre;
```
Explicación: Los datos de demostración solo se crean si no hay ningún usuario, así nunca se mezclan con cuentas reales. La contraseña de las cuentas de demostración se toma de la propiedad `legadoseguro.demo.password` y se guarda como hash BCrypt (`encoder.encode`). Los activos de ejemplo se guardan cifrados con `Cifrado` (sección 7.4). Los herederos y el validador no tienen cuenta con contraseña: entran con un código enviado a su correo, por eso el rol BENEFICIARIO aparece con 0 usuarios.
Evidencia:
resultado: Cuentas de demostración creadas
```resultado
> SELECT id_usuario, correo, estado FROM usuario ORDER BY id_usuario;
 id_usuario |           correo            | estado 
------------+-----------------------------+--------
          1 | admin@legadoseguro.pe       | ACTIVO
          2 | propietario@legadoseguro.pe | ACTIVO
(2 filas)
```
resultado: Usuarios por rol
```resultado
> SELECT r.nombre AS rol, count(u.id_usuario) AS usuarios FROM rol r LEFT JOIN usuario u ON u.id_rol = r.id_rol GROUP BY r.nombre ORDER BY r.nombre;
      rol      | usuarios 
---------------+----------
 ADMINISTRADOR |        1
 BENEFICIARIO  |        0
 PROPIETARIO   |        1
(3 filas)
```
Resultado esperado: Existen `admin@legadoseguro.pe` (ADMINISTRADOR) y `propietario@legadoseguro.pe` (PROPIETARIO), ambos en estado `ACTIVO`.
Error frecuente: No aparecen las cuentas de demostración.
Solución: La tabla `usuario` ya tenía filas cuando se arrancó (la semilla de demostración no actúa) o `legadoseguro.demo.habilitado` está en `false`. En una instalación real se deja en `false` a propósito.
Verificación: Iniciar sesión con `propietario@legadoseguro.pe` y ver en **Activos** los tres activos de ejemplo.
:::

### 6.3 Perfiles alternativos

:::paso 6.3.1 Usar los perfiles Supabase y SQL Server (y la base H2 de las pruebas)
Objetivo: Poder ejecutar el sistema con PostgreSQL en la nube (Supabase) o con SQL Server cambiando solo el perfil, y conocer la base H2 que usan las pruebas automáticas.
Acción:
1. **PostgreSQL local (por defecto):** ejecutar sin perfil, por ejemplo `.\mvnw.cmd spring-boot:run` (paso 6.1.2).
2. **Supabase:** definir en el `.env` las variables `SUPABASE_DB_HOST`, `SUPABASE_DB_USER` y `SUPABASE_DB_PASSWORD` (Supabase → Project Settings → Database → *Session pooler*) y ejecutar con `--spring.profiles.active=supabase`.
3. **SQL Server:** crear la base `LegadoSeguroDB` y ejecutar con `--spring.profiles.active=sqlserver`.
4. **H2 en memoria:** no se usa para ejecutar el sistema; solo la activan las pruebas JUnit con el perfil `pruebas` (sección 10).
Comando:
```
# application.properties (H2 en memoria, modo PostgreSQL: solo perfil «pruebas»)
spring.datasource.url=jdbc:h2:mem:legadoseguro;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1
spring.jpa.hibernate.ddl-auto=create-drop

# application-supabase.properties
spring.datasource.url=jdbc:postgresql://${SUPABASE_DB_HOST}:${SUPABASE_DB_PORT:5432}/${SUPABASE_DB_NAME:postgres}?sslmode=require&prepareThreshold=0
spring.datasource.username=${SUPABASE_DB_USER}
spring.datasource.password=${SUPABASE_DB_PASSWORD}
spring.datasource.hikari.maximum-pool-size=5
spring.jpa.hibernate.ddl-auto=update

# application-sqlserver.properties
spring.datasource.url=jdbc:sqlserver://localhost:1433;databaseName=LegadoSeguroDB;encrypt=true;trustServerCertificate=true
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=validate
```
Explicación: Spring Boot combina `application.properties` con el archivo del perfil activo (`application-<perfil>.properties`), y el perfil reemplaza las propiedades que repite. H2 en modo PostgreSQL usa `create-drop`: crea las tablas al arrancar y las borra al detenerse, por eso queda reservado a las pruebas automáticas y nunca a datos reales. Supabase exige SSL (`sslmode=require`) y su plan gratuito admite pocas conexiones, por eso el *pool* se limita a 5. En SQL Server se usa `validate`: Hibernate no crea tablas, solo comprueba que coincidan con las entidades.
Evidencia:
resultado: Archivos de configuración por perfil
```resultado
> ls src/main/resources
application-postgres.properties
application-sqlserver.properties
application-supabase.properties
application.properties
datos
static
templates
```
Resultado esperado: Con un perfil indicado, la consola muestra `The following 1 profile is active: "<perfil>"` y el sistema abre en `http://localhost:8080`; sin perfil, muestra `falling back to 1 default profile: "postgres"`.
Error frecuente: Una cuenta recién registrada ya no puede iniciar sesión después de reiniciar («Correo o contraseña incorrectos») y la consola muestra el WARN `Base de datos EN MEMORIA (H2): lo que se registre se BORRA al reiniciar…`.
Solución: La aplicación se arrancó con el perfil `pruebas` (H2 en memoria), que es solo para JUnit. Quitar ese argumento y ejecutar sin perfil para usar PostgreSQL (paso 6.1.2).
Verificación: Con Supabase, ver las tablas en **Table Editor** del proyecto; con SQL Server, el arranque termina sin errores de validación del esquema.
:::

## 7. Desarrollo del sistema por módulos

El sistema se organiza en diez módulos (M1 a M10) sobre una arquitectura MVC por capas. Esta sección explica primero la estructura de paquetes y la seguridad común a todos los módulos, y luego el desarrollo de M1 (autenticación), M2 (activos digitales) y M3 (herederos y validador externo). Cada procedimiento muestra el fragmento real del código que lo implementa.

### 7.1 Estructura MVC y capas

:::paso 7.1.1 Organizar el código en paquetes por capa
Objetivo: Separar las responsabilidades del sistema para que cada clase tenga una sola función.
Acción:
1. Dentro de `src/main/java/com/legadoseguro` crear los paquetes `model`, `dao`, `service`, `controller` (con el subpaquete `api`), `dto`, `config`, `security` y `util`.
2. Crear las vistas Thymeleaf en `src/main/resources/templates`, agrupadas por módulo (`activos`, `herederos`, `portal`, `validador`, `admin`).
Comando:
```
ls src/main/java/com/legadoseguro
```
Explicación: La petición del navegador llega al **controlador** (`controller`), que valida los datos de entrada (`dto`) y llama al **servicio** (`service`), donde están las reglas de negocio. El servicio usa los **repositorios** (`dao`) para leer y guardar las **entidades** (`model`) en PostgreSQL. El controlador devuelve el nombre de una **vista** (`templates`), que Thymeleaf convierte en HTML. `config` y `security` contienen la configuración de Spring Security y del JWT; `util` contiene utilidades compartidas (cifrado, IP de la petición y límite de intentos).
Evidencia:
resultado: Paquetes del proyecto
```resultado
> ls src/main/java/com/legadoseguro
LegadoSeguroApplication.java
config
controller
dao
dto
model
security
service
util
view
```
Tabla: Clases por paquete
| Paquete | Clases | Responsabilidad |
|---|---|---|
| `model` | 38 | Entidades JPA (una por tabla) |
| `dao` | 38 | Repositorios Spring Data JPA |
| `service` | 29 | Reglas de negocio y transacciones |
| `controller` | 22 | Controladores de páginas (Thymeleaf) |
| `controller/api` | 4 | Controladores REST (JSON, con JWT Bearer) |
| `dto` | 7 | Datos de formularios y respuestas |
| `config` | 6 | Seguridad, CORS, datos iniciales, correo y Swagger |
| `security` | 3 | Emisión, cookie y cierre del JWT |
| `util` | 3 | Cifrado, IP de la petición y límite por minuto |

Resultado esperado: IntelliJ muestra el árbol de paquetes con la misma estructura.
Error frecuente: Spring no encuentra un controlador o un repositorio (`No qualifying bean of type ...`).
Solución: Todas las clases deben estar dentro de `com.legadoseguro` o de un subpaquete, porque `LegadoSeguroApplication` solo escanea su propio paquete hacia abajo.
Verificación: La aplicación arranca sin errores de `bean` y responde en `http://localhost:8080`.
:::

:::paso 7.1.2 Definir una entidad (model) y su repositorio (dao)
Objetivo: Representar una tabla de la base como una clase Java y obtener las consultas sin escribir SQL.
Acción:
1. Crear `model/Usuario.java` con `@Entity` y `@Table(name = "usuario")` y mapear cada columna con `@Column`.
2. Crear `dao/UsuarioRepository.java` que extiende `JpaRepository`.
Comando:
```
@Entity
@Table(name = "usuario")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "id_rol", nullable = false)
    private Rol rol;

    @Column(name = "correo", nullable = false, unique = true, length = 150)
    private String correo;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ACTIVO";
    ...
}
```
```
public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    boolean existsByCorreoIgnoreCase(String correo);

    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    List<Usuario> findAllByOrderByFechaRegistroDesc();
}
```
Explicación: `@Id` con `GenerationType.IDENTITY` deja que PostgreSQL genere la llave primaria. `@ManyToOne` + `@JoinColumn` crea la llave foránea `id_rol` hacia la tabla `rol`. Lombok (`@Getter`, `@Setter`) genera los métodos de acceso. En el repositorio, Spring Data JPA crea la consulta a partir del nombre del método: `findByCorreoIgnoreCase` equivale a `SELECT ... WHERE lower(correo) = lower(?)`.
Evidencia:
resultado: Tabla usuario generada desde la entidad
```resultado
> SELECT id_usuario, correo, estado FROM usuario ORDER BY id_usuario;
 id_usuario |           correo            | estado 
------------+-----------------------------+--------
          1 | admin@legadoseguro.pe       | ACTIVO
          2 | propietario@legadoseguro.pe | ACTIVO
(2 filas)
```
Resultado esperado: La tabla `usuario` tiene las columnas `id_usuario`, `id_rol`, `correo`, `password_hash`, `estado` y las demás definidas en la entidad.
Error frecuente: `Not a managed type: class ...` al arrancar.
Solución: Falta la anotación `@Entity` en la clase o la clase está fuera del paquete `com.legadoseguro.model`.
Verificación: En psql, `\d usuario` muestra la llave foránea hacia `rol(id_rol)`.
:::

:::paso 7.1.3 Validar la entrada con un DTO y mostrar la vista desde el controlador
Objetivo: Recibir los datos de un formulario validados y devolver una página Thymeleaf.
Acción:
1. Crear `dto/RegistroForm.java` con anotaciones de Bean Validation.
2. En `controller/LoginController.java`, recibir el formulario con `@Valid` y devolver la vista `registro` si hay errores.
Comando:
```
public class RegistroForm {

    @NotBlank(message = "Ingresa tu DNI")
    @Pattern(regexp = "\\d{8}", message = "El DNI debe tener 8 dígitos")
    private String dni;

    @NotBlank(message = "Ingresa tu correo")
    @Email(message = "El correo no es válido")
    @Size(max = 150)
    private String correo;

    @NotBlank(message = "Ingresa una contraseña")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    private String password;

    @AssertTrue(message = "Las contraseñas no coinciden")
    public boolean isPasswordConfirmada() {
        return password == null || password.equals(confirmarPassword);
    }
    ...
}
```
```
@PostMapping("/registro")
public String registrar(@Valid @ModelAttribute("form") RegistroForm form, BindingResult errores, RedirectAttributes flash) {
    if (errores.hasErrors()) {
        return "registro";
    }
    ...
}
```
Explicación: El DTO (*Data Transfer Object*) solo transporta los datos del formulario; no es una entidad. `@Valid` ejecuta las anotaciones y deja los errores en `BindingResult`; si hay errores, el controlador devuelve el nombre de la vista (`registro`), y Thymeleaf vuelve a mostrar `templates/registro.html` con los mensajes junto a cada campo. El límite de 72 caracteres de la contraseña corresponde al máximo que procesa BCrypt.
Evidencia:
![Formulario de registro con los mensajes de validación de los campos](docs/capturas/07-registro-validaciones.png)
Resultado esperado: Si el DNI no tiene 8 dígitos o las contraseñas no coinciden, la página muestra el mensaje y no se crea la cuenta.
Error frecuente: La validación no se ejecuta y la cuenta se guarda con datos incorrectos.
Solución: Falta `@Valid` antes del parámetro, o `BindingResult` no está inmediatamente después del objeto validado.
Verificación: Enviar el formulario con el DNI `123` y comprobar que aparece «El DNI debe tener 8 dígitos».
:::

:::paso 7.1.4 Escribir las reglas de negocio en la capa de servicio
Objetivo: Concentrar las reglas del sistema en los servicios, dentro de transacciones, y comunicar los errores de negocio al usuario.
Acción:
1. Anotar cada servicio con `@Service` y `@Transactional`.
2. Lanzar `ReglaNegocioException` cuando una regla no se cumple; el controlador la convierte en un mensaje en pantalla.
3. Registrar en la auditoría cada acción importante.
Comando:
```
@Service
@Transactional
public class ActivoService {
    ...
    public void eliminar(Usuario u, Integer id) {
        ActivoDigital a = propio(u, id);
        if (procesoActivos.enProcesoAbierto(a.getId())) {
            throw new ReglaNegocioException("El activo está en un proceso de liberación abierto. Cancela el proceso primero.");
        }
        a.setEstado("INACTIVO");
        auditoria.registrar(u, "ELIMINAR_ACTIVO", "activo_digital", a.getId(), "Activo eliminado: " + a.getNombre());
    }
}
```
Explicación: `@Transactional` hace que todas las operaciones del método se confirmen juntas o se deshagan juntas si ocurre un error. Las dependencias (repositorios, `Cifrado`, `AuditoriaService`) se reciben por el constructor (inyección de dependencias). La eliminación es lógica: el activo pasa a `INACTIVO` y sigue en la base para la auditoría. `util/Web.ip()` obtiene la IP de la petición para registrarla.
Evidencia:
![Lista de activos digitales del propietario](docs/informe/capturas/03-activos.png)
Resultado esperado: Al eliminar un activo deja de aparecer en la lista, pero su fila sigue en `activo_digital` con estado `INACTIVO` y queda una fila en `auditoria`.
Error frecuente: Los cambios a una entidad no se guardan.
Solución: El método que modifica la entidad debe ejecutarse dentro de una transacción (`@Transactional` en la clase o en el método); dentro de ella, Hibernate guarda los cambios al terminar sin llamar a `save`.
Verificación: `SELECT nombre, estado FROM activo_digital;` muestra el activo eliminado con estado `INACTIVO`.
:::

### 7.2 Seguridad: JWT sin sesiones, roles, CSRF y CORS

La seguridad se implementa con Spring Security y JWT (*JSON Web Token*). El servidor no guarda sesiones: cada petición trae un token firmado con el correo, el rol y la fecha de vencimiento. En las páginas el token viaja en una cookie `HttpOnly` llamada `LS_TOKEN`; en la API REST (Postman) viaja en la cabecera `Authorization: Bearer`.

:::paso 7.2.1 Cifrar las contraseñas con BCrypt y buscar al usuario por correo
Objetivo: Que las contraseñas nunca se guarden en texto plano y que Spring Security sepa verificar el correo, la contraseña, el rol y el estado de la cuenta.
Acción:
1. En `config/SecurityConfig.java`, declarar el `PasswordEncoder` BCrypt y el `AuthenticationManager`.
2. Crear `service/UsuarioDetallesService.java`, que implementa `UserDetailsService`.
Comando:
```
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

/** Verifica correo y contraseña (BCrypt) al iniciar sesión. */
@Bean
AuthenticationManager authenticationManager(UsuarioDetallesService usuarios, PasswordEncoder encoder) {
    DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
    proveedor.setPasswordEncoder(encoder);
    return new ProviderManager(proveedor);
}
```
```
@Override
public UserDetails loadUserByUsername(String correo) {
    Usuario u = usuarioRepository.findByCorreoIgnoreCase(correo.trim())
            .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));
    return User.withUsername(u.getCorreo())
            .password(u.getPasswordHash())
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + u.getRol().getNombre())))
            .disabled("INACTIVO".equals(u.getEstado()))
            .accountLocked("PENDIENTE".equals(u.getEstado())) // falta confirmar el correo
            .build();
}
```
Explicación: BCrypt genera un hash distinto cada vez (incluye una sal aleatoria) y es lento a propósito, lo que dificulta los ataques de fuerza bruta. `DaoAuthenticationProvider` llama a `loadUserByUsername`, compara la contraseña escrita con el hash guardado y revisa el estado: una cuenta `INACTIVO` lanza `DisabledException` y una `PENDIENTE` (sin confirmar el correo) lanza `LockedException`. El rol se convierte en la autoridad `ROLE_PROPIETARIO`, `ROLE_ADMINISTRADOR`, etc.
Evidencia:
resultado: Hash BCrypt guardado en la columna password_hash (no se muestra la contraseña)
```resultado
> SELECT id_usuario, correo, estado FROM usuario ORDER BY id_usuario;
 id_usuario |           correo            | estado 
------------+-----------------------------+--------
          1 | admin@legadoseguro.pe       | ACTIVO
          2 | propietario@legadoseguro.pe | ACTIVO
(2 filas)
```
Resultado esperado: La columna `password_hash` contiene valores que empiezan con `$2a$10$`, nunca la contraseña escrita por el usuario. ==Agregar una captura de pgAdmin con la columna password_hash si el docente la solicita==.
Error frecuente: `There is no PasswordEncoder mapped for the id "null"`.
Solución: La contraseña se guardó sin cifrar (por ejemplo, con un `INSERT` manual). Toda contraseña debe guardarse con `passwordEncoder.encode(...)`.
Verificación: Iniciar sesión con la contraseña correcta funciona y con una incorrecta muestra «Correo o contraseña incorrectos».
:::

:::paso 7.2.2 Emitir y verificar el JWT con JwtService
Objetivo: Generar un token firmado con el correo y el rol, con vencimiento, y poder verificarlo en cada petición.
Acción:
1. Crear `security/JwtService.java` con un codificador y un decodificador HS256 que usan la variable `JWT_SECRET`.
2. Definir la duración del token: 8 horas para las cuentas y 4 horas para los portales del heredero y del validador.
Comando:
```
public static final String EMISOR = "legadoseguro";
public static final Duration DURACION_CUENTA = Duration.ofHours(8);
public static final Duration DURACION_PORTAL = Duration.ofHours(4);

/** Crea el token firmado para el correo y el rol indicados. */
public String emitir(String correo, String rol, Duration duracion) {
    Instant ahora = Instant.now();
    JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(EMISOR)
            .subject(correo.trim().toLowerCase())
            .issuedAt(ahora)
            .expiresAt(ahora.plus(duracion))
            .id(UUID.randomUUID().toString())
            .claim("roles", List.of(rol))
            .build();
    JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
}
```
Explicación: El JWT tiene tres partes: cabecera, datos (*claims*) y firma. `sub` es el correo, `roles` el rol, `exp` la fecha de vencimiento, `iss` el emisor y `jti` un identificador único que permite revocarlo. La firma HS256 se calcula con `JWT_SECRET` (mínimo 32 caracteres, definido en el `.env`); si alguien modifica el token, la firma deja de coincidir y se rechaza. El decodificador valida además el emisor y el vencimiento.
Evidencia:
resultado: Respuesta real del login de la API (el token se muestra recortado)
```resultado
> curl -X POST http://localhost:8084/api/auth/login -H "Content-Type: application/json" -d "{\"correo\":\"propietario@legadoseguro.pe\",\"password\":\"<clave de demostración>\"}"
{"token":"eyJhbGciOiJIUzI…","tipo":"Bearer","expiraEn":"2026-12-04T23:31:54.497670900Z","rol":"PROPIETARIO","usuario":{"id":2,"nombres":"Katheryn","apellidos":"Pardo Acosta","correo":"propietario@legadoseguro.pe","rol":"PROPIETARIO","estado":"ACTIVO","fechaRegistro":"2026-12-03T23:12:44.939181"}}
```
Resultado esperado: `POST /api/auth/login` devuelve un JSON con `token`, `tipo: "Bearer"`, `expiraEn` y `rol`.
Error frecuente: En la consola aparece «Falta JWT_SECRET (mínimo 32 caracteres): se usa una clave solo para desarrollo».
Solución: Definir `JWT_SECRET` en el `.env` con una frase secreta de al menos 32 caracteres y reiniciar. La clave de desarrollo nunca debe usarse en una instalación real.
Verificación: Pegar el token en un decodificador de JWT y comprobar que contiene `sub`, `roles`, `exp`, `iss` y `jti` (la firma no se puede rehacer sin la clave).
:::

:::paso 7.2.3 Guardar el JWT en una cookie HttpOnly para las páginas
Objetivo: Que el navegador envíe el token en cada página sin que JavaScript pueda leerlo.
Acción:
1. Crear `security/TokenCookie.java` con los métodos `guardar`, `borrar` y `leer` de la cookie `LS_TOKEN`.
2. Crear `security/SesionJwt.java`, que emite el token y lo guarda en la cookie (iniciar) o lo revoca y borra la cookie (cerrar).
Comando:
```
public static final String NOMBRE = "LS_TOKEN";

public static void guardar(HttpServletResponse response, HttpServletRequest request, String token, Duration duracion) {
    response.addHeader("Set-Cookie", ResponseCookie.from(NOMBRE, token).httpOnly(true).secure(request.isSecure())
            .sameSite("Lax").path("/").maxAge(duracion).build().toString());
}
```
```
public void iniciar(String correo, String rol, Duration duracion, HttpServletRequest request, HttpServletResponse response) {
    TokenCookie.guardar(response, request, jwt.emitir(correo, rol, duracion), duracion);
}
```
Explicación: `httpOnly(true)` impide que un script malicioso (XSS) lea el token. `secure(request.isSecure())` hace que la cookie solo viaje por HTTPS cuando el sitio se publica con HTTPS. `sameSite("Lax")` evita que otros sitios envíen la cookie en peticiones POST. `maxAge` iguala la vida de la cookie a la del token. Aunque se le llame «sesión», el servidor no guarda nada: solo pone o quita la cookie.
Evidencia:
resultado: Cabeceras reales del inicio de sesión web: cookie LS_TOKEN HttpOnly y sin JSESSIONID (token recortado)
```resultado
> curl -i -X POST http://localhost:8084/login -d "correo=propietario@legadoseguro.pe&password=<clave de demostración>&_csrf=<token CSRF>"
HTTP/1.1 302 
Set-Cookie: LS_TOKEN=eyJhbGciOiJIUzI…; Path=/; Max-Age=28800; Expires=Fri, 04 Dec 2026 23:32:01 GMT; HttpOnly; SameSite=Lax
Location: http://localhost:8084/dashboard
```
Resultado esperado: Después de iniciar sesión, la pestaña **Application → Cookies** del navegador muestra `LS_TOKEN` con la casilla **HttpOnly** marcada y no aparece la cookie `JSESSIONID`.
Error frecuente: Después de iniciar sesión, cada página vuelve al login.
Solución: La cookie no se está guardando: revisar que `path` sea `/` y que, en local, no se haya forzado `secure(true)` (en `http://localhost` el navegador descarta las cookies seguras).
Verificación: En la consola del navegador, `document.cookie` no muestra `LS_TOKEN`.
:::

:::paso 7.2.4 Configurar la cadena de seguridad sin sesiones y las rutas por rol
Objetivo: Que cada ruta solo sea accesible por el rol que corresponde y que el servidor no cree sesiones.
Acción:
1. En `SecurityConfig.filtroDeSeguridad`, establecer `SessionCreationPolicy.STATELESS` y desactivar `formLogin`, `httpBasic` y `logout` por defecto.
2. Declarar las rutas públicas y las rutas de cada rol con `requestMatchers(...)`.
3. Configurar `oauth2ResourceServer` para validar el JWT, tomándolo de la cabecera o de la cookie.
Comando:
```
.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
.formLogin(f -> f.disable())
.httpBasic(b -> b.disable())
.logout(l -> l.disable())
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/", "/login", "/registro/**", "/recuperar/**", ...,
            "/portal/ingreso/**", "/validador/ingreso/**", ...).permitAll()
    .requestMatchers("/api/auth/login", "/api/auth/registro", "/actuator/health").permitAll()
    .requestMatchers("/admin/**", "/api/admin/**", "/swagger-ui/**", ...).hasRole(ADMINISTRADOR)
    .requestMatchers("/portal/**", "/api/portal/**").hasRole(BENEFICIARIO)
    .requestMatchers("/validador/**", "/api/validador/**").hasRole(VALIDADOR)
    .requestMatchers("/activos/**", "/herederos/**", "/reglas/**", ..., "/api/propietario/**").hasRole(PROPIETARIO)
    .anyRequest().authenticated())
.oauth2ResourceServer(o -> o
    .bearerTokenResolver(resolverDeToken())
    .jwt(j -> j.decoder(jwt.decoder()).jwtAuthenticationConverter(t -> convertir(t, usuarios)))
    .authenticationEntryPoint(sinAutenticar())
    .accessDeniedHandler(sinPermiso()))
```
```
/** Páginas: JWT en la cookie LS_TOKEN (o cabecera). API: solo cabecera Authorization: Bearer (protege de CSRF). */
private BearerTokenResolver resolverDeToken() {
    DefaultBearerTokenResolver cabecera = new DefaultBearerTokenResolver();
    return request -> {
        String desdeCabecera = cabecera.resolve(request);
        if (desdeCabecera != null || ruta(request).startsWith("/api/")) {
            return desdeCabecera;
        }
        return TokenCookie.leer(request);
    };
}
```
Explicación: `STATELESS` indica que Spring no crea ni usa la sesión HTTP. El resolvedor busca primero la cabecera `Authorization: Bearer`; en las rutas `/api/` solo acepta la cabecera, y en las páginas también lee la cookie `LS_TOKEN`. El conversor `convertir` toma el *claim* `roles` del token y, para propietarios y administradores, comprueba en la base que la cuenta siga `ACTIVO` (así, desactivar una cuenta la bloquea aunque su token no haya vencido). Sin token, la API responde 401 en JSON y las páginas redirigen al ingreso correspondiente; con un rol sin permiso, la API responde 403 y la página muestra el error 403.
Evidencia:
resultado: Pruebas automáticas de seguridad que cubren JWT, roles, CSRF y la API
```resultado
> grep -n "void " src/test/java/com/legadoseguro/config/SeguridadTest.java
57:    void sinToken_elDashboardRedirigeAlLogin() throws Exception {
62:    void loginWeb_emiteElJwtEnUnaCookieHttpOnlyYNoCreaSesion() throws Exception {
72:    void loginWeb_conContrasenaIncorrecta_esRechazado() throws Exception {
79:    void loginWeb_delAdministrador_vaAlPanel() throws Exception {
85:    void propietarioConSuToken_veSuDashboardPeroNoLaAdministracion() throws Exception {
93:    void administrador_entraALaAdministracion() throws Exception {
98:    void logout_revocaElToken() throws Exception {
105:    void formularioSinTokenCsrf_esRechazado() throws Exception {
110:    void sinToken_elPortalRedirigeAlIngresoConCodigo() throws Exception {
117:    void apiLogin_devuelveUnJwtConElRol() throws Exception {
127:    void apiLogin_conContrasenaIncorrecta_devuelve401() throws Exception {
134:    void apiSinToken_devuelve401EnJson() throws Exception {
141:    void apiConTokenDePropietario_listaSusActivos() throws Exception {
148:    void apiConTokenDePropietario_noEntraALaAdministracion() throws Exception {
155:    void apiConTokenDeAdministrador_listaUsuariosYNoSeDesactivaASiMismo() throws Exception {
163:    void apiConTokenAlterado_devuelve401() throws Exception {
171:    void apiNoAceptaElTokenEnCookie_soloEnLaCabecera() throws Exception {
```
resultado: Resultado de las pruebas de seguridad (target/surefire-reports)
```resultado
> grep -h "Tests run" target/surefire-reports/com.legadoseguro.config.SeguridadTest.txt
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 32.99 s -- in com.legadoseguro.config.SeguridadTest
```
Resultado esperado: Las 17 pruebas de `SeguridadTest` pasan sin fallos.
Error frecuente: Un propietario ve la página 403 al entrar a `/dashboard`.
Solución: El orden de las reglas importa: Spring aplica la primera que coincide. Revisar que la ruta no esté cubierta antes por una regla de otro rol y que `hasRole` reciba el nombre sin el prefijo `ROLE_`.
Verificación: Con la cuenta de propietario, abrir `http://localhost:8080/admin` y comprobar que se muestra la página de acceso denegado (403).
:::

:::paso 7.2.5 Revocar el token al cerrar sesión (jti)
Objetivo: Que un token deje de servir apenas el usuario cierra sesión, aunque aún no haya vencido.
Acción:
1. En `JwtService`, guardar los `jti` revocados en una caché de Google Guava que los olvida a las 8 horas.
2. Agregar un validador que rechace los tokens cuyo `jti` esté en la caché.
3. En `LoginController`, el `POST /logout` llama a `sesion.cerrar(...)`, que revoca el token y borra la cookie.
Comando:
```
/** Tokens revocados (logout): se olvidan solos cuando ya habrían vencido. Caché de Google Guava. */
private final Cache<String, Boolean> revocados = CacheBuilder.newBuilder()
        .expireAfterWrite(DURACION_CUENTA.toHours(), TimeUnit.HOURS).maximumSize(100_000).build();

public void revocar(Jwt jwt) {
    if (jwt != null && jwt.getId() != null) {
        revocados.put(jwt.getId(), Boolean.TRUE);
    }
}

private OAuth2TokenValidator<Jwt> noRevocado() {
    return jwt -> jwt.getId() != null && revocados.getIfPresent(jwt.getId()) != null
            ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "El token fue revocado (cerraste sesión)", null))
            : OAuth2TokenValidatorResult.success();
}
```
```
/** Revoca el JWT y borra la cookie. */
@PostMapping("/logout")
public String salir(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
    sesion.cerrar(auth, request, response);
    return "redirect:/login?salio";
}
```
Explicación: Un JWT es válido hasta su vencimiento aunque se borre la cookie; si alguien copió el token, podría seguir usándolo. Por eso se guarda su identificador (`jti`) en una lista de revocados. La caché solo necesita recordarlo durante la vida máxima del token (8 horas), después el token ya estaría vencido de todos modos. El validador `noRevocado` se combina con los validadores de emisor y vencimiento.
Evidencia:
![Página de inicio de sesión después de cerrar sesión](docs/informe/capturas/01-login.png)
Resultado esperado: Tras **Cerrar sesión**, el navegador vuelve a `/login?salio`; la prueba `logout_revocaElToken` confirma que el mismo token ya no permite entrar al dashboard.
Error frecuente: Después de reiniciar la aplicación, un token revocado vuelve a funcionar.
Solución: La lista de revocados está en memoria y se pierde al reiniciar. Es una limitación aceptada porque el token vence a las 8 horas; si se necesita más, se puede guardar la lista en la base o cambiar `JWT_SECRET` (invalida todos los tokens).
Verificación: Copiar el valor de `LS_TOKEN`, cerrar sesión y enviar ese token en Postman a `GET /api/auth/yo`: la respuesta es 401.
:::

:::paso 7.2.6 Proteger los formularios con CSRF y la API con CORS
Objetivo: Impedir que otro sitio envíe formularios en nombre del usuario y controlar qué orígenes pueden llamar a la API desde un navegador.
Acción:
1. En `SecurityConfig`, guardar el token CSRF en una cookie (no en la sesión) y eximir las rutas `/api/**`.
2. Incluir el token CSRF en los formularios (Thymeleaf lo agrega solo en los `th:action` con método POST).
3. Crear `config/CorsConfig.java` con los orígenes permitidos para `/api/**`.
Comando:
```
// CSRF sin sesión: el token va en una cookie y en cada formulario. La API usa Bearer, no cookies: se exime.
.csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
    .ignoringRequestMatchers("/api/**", "/pago/niubiz/**"))
.addFilterAfter(new CargarCsrf(), CsrfFilter.class);
```
```
@Bean
CorsConfigurationSource corsConfigurationSource(
        @Value("${CORS_ORIGENES:http://localhost:4200,http://localhost:3000,http://localhost:5173}") List<String> origenes) {
    CorsConfiguration api = new CorsConfiguration();
    api.setAllowedOrigins(origenes);
    api.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    api.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    api.setAllowCredentials(false); // la API usa el JWT en la cabecera, no cookies
    UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
    fuente.registerCorsConfiguration("/api/**", api);
    return fuente;
}
```
Explicación: Como las páginas usan una cookie, un sitio malicioso podría intentar enviar un formulario aprovechando que el navegador la adjunta sola; el token CSRF, que ese sitio no conoce, lo impide. Sin sesiones, el token CSRF se guarda en la cookie `XSRF-TOKEN` y en un campo oculto `_csrf` de cada formulario. El filtro `CargarCsrf` genera el token al inicio de la petición para que la cookie salga antes de escribir la página. La API no necesita CSRF porque solo acepta el JWT en la cabecera, que el navegador no envía solo. CORS indica al navegador qué otros orígenes pueden llamar a `/api/**`; se configuran con la variable `CORS_ORIGENES`. Postman no aplica CORS porque no es un navegador.
Evidencia:
resultado: Prueba automática que rechaza un formulario sin token CSRF
```resultado
> grep -n "void " src/test/java/com/legadoseguro/config/SeguridadTest.java
105:    void formularioSinTokenCsrf_esRechazado() throws Exception {
171:    void apiNoAceptaElTokenEnCookie_soloEnLaCabecera() throws Exception {
```
Resultado esperado: Un `POST` a una página sin el campo `_csrf` responde 403; la API funciona desde Postman sin CSRF.
Error frecuente: Un formulario escrito a mano devuelve 403 al enviarlo.
Solución: El formulario no lleva el token: usar `th:action="@{/ruta}"` con `method="post"` (Thymeleaf agrega el campo `_csrf`) o, en un envío con JavaScript, leer `${_csrf.token}` y enviarlo en la cabecera `${_csrf.headerName}`, como hace `fragments/layout.html`.
Verificación: Ver el código fuente de cualquier formulario del sistema y comprobar que contiene `<input type="hidden" name="_csrf" ...>`.
:::

### 7.3 M1 Autenticación, registro y verificación de identidad

:::paso 7.3.1 Registrar la cuenta con un código de 6 dígitos al correo
Objetivo: Que solo se activen las cuentas cuyo correo pertenece a quien se registra.
Acción:
1. En `UsuarioService.crearPendiente`, guardar la cuenta con estado `PENDIENTE`, el rol PROPIETARIO y la contraseña cifrada con BCrypt.
2. Generar y enviar el código con `CodigoService.enviar("REGISTRO", ...)`.
3. En `/registro/verificar`, validar el código, pasar la cuenta a `ACTIVO` e iniciar la sesión en ese momento (cookie `LS_TOKEN`), como en la versión JS: el usuario no vuelve a escribir su correo y contraseña.
Comando:
```
usuario.setPasswordHash(passwordEncoder.encode(request.password()));
usuario.setEstado("PENDIENTE");
usuario.setIpRegistro(Web.ip());
Usuario guardado = usuarioRepository.save(usuario);
String codigo = codigos == null ? null
        : codigos.enviar("REGISTRO", correo, guardado, "Confirma tu correo para activar tu cuenta de LegadoSeguro.");
```
```
/** Genera, guarda y envía un código. Devuelve el código para el modo demostración (sin SMTP). */
@Transactional
public String enviar(String proposito, String destino, Usuario usuario, String motivo) {
    String correoDestino = destino.trim().toLowerCase();
    repo.findByPropositoAndDestinoAndUsadoFalse(proposito, correoDestino).forEach(c -> c.setUsado(true));
    String codigo = String.valueOf(100000 + azar.nextInt(900000));
    CodigoVerificacion c = new CodigoVerificacion();
    ...
    c.setCodigoHash(encoder.encode(codigo));
    c.setFechaExpiracion(LocalDateTime.now().plusMinutes(MINUTOS));
    repo.save(c);
    ...
}
```
```
@PostMapping("/registro/verificar")
public String confirmar(@RequestParam String correo, @RequestParam String codigo, RedirectAttributes flash,
        HttpServletRequest request, HttpServletResponse response) {
    String registrado = usuarioService.verificarRegistro(correo, codigo);   // código incorrecto: vuelve con el error
    usuarioService.registrarIngreso(registrado);
    sesion.iniciar(registrado, UsuarioService.ROL_POR_DEFECTO, JwtService.DURACION_CUENTA, request, response);
    flash.addFlashAttribute("exito", "¡Bienvenido a LegadoSeguro! Tu cuenta quedó activa.");
    return "redirect:/dashboard";
}
```
Explicación: El código de 6 dígitos se genera con `SecureRandom` y en la tabla `codigo_verificacion` solo se guarda su hash BCrypt. Vence en 10 minutos, admite 5 intentos y es de un solo uso; al pedir uno nuevo, los anteriores quedan anulados. El mismo `CodigoService` se usa para cinco propósitos: REGISTRO, RECUPERACION, HEREDERO, PORTAL y VALIDADOR. El código se envía solo por correo: nunca se muestra en pantalla (`legadoseguro.demo.mostrar-codigos=false`, flujo real), así que se necesita el servidor de correo configurado. Mientras la cuenta esté `PENDIENTE`, el login responde «Aún no confirmas tu correo».
Evidencia:
![Pantalla de verificación del registro con el campo para el código de 6 dígitos](docs/capturas/07-registro-verificar-codigo.png)
![Al confirmar el código, la cuenta entra directo al dashboard con el mensaje «¡Bienvenido a LegadoSeguro! Tu cuenta quedó activa.»](docs/capturas/7-3-registro-entra-dashboard.png)
Resultado esperado: Tras escribir el código correcto, la cuenta queda `ACTIVO` y la página entra directo al dashboard con el mensaje «¡Bienvenido a LegadoSeguro! Tu cuenta quedó activa.». La prueba `alConfirmarElCodigoLaCuentaSeActivaYEntraDirectoAlDashboard` lo comprueba.
Error frecuente: «El código es incorrecto o ya venció».
Solución: Pasaron más de 10 minutos, se superaron los 5 intentos o se pidió un código nuevo (el anterior queda anulado). Pulsar **Reenviar código** y usar el último recibido.
Verificación: `SELECT correo, estado FROM usuario;` muestra la nueva cuenta con estado `ACTIVO`.
:::

:::paso 7.3.2 Consultar el DNI en RENIEC con apiperu.dev
Objetivo: Comprobar que el DNI existe y usar los nombres oficiales de la persona al registrarla.
Acción:
1. Definir en el `.env` las variables `DNI_PROVIDER=apiperu` y `DNI_API_TOKEN` (token de la cuenta de apiperu.dev).
2. Crear `service/ConsultaPeruService.java`, que llama a la API con `HttpClient`.
3. Usarlo en el registro y exponerlo en `GET /consulta/dni/{dni}` para autocompletar los formularios.
Comando:
```
public Persona dni(String dni) {
    if (dni == null || !dni.matches("[0-9]{8}")) {
        throw new ErrorConsulta(400, "El DNI debe tener 8 dígitos");
    }
    JsonNode d = consultar(apiperu() ? "https://apiperu.dev/api/dni" : "https://api.apis.net.pe/v2/reniec/dni",
            "dni", dni, "DNI");
    ...
    if (apiperu()) {
        nombres = texto(d, "nombres");
        apellidos = (texto(d, "apellido_paterno") + " " + texto(d, "apellido_materno")).trim();
    }
    ...
}
```
```
// RENIEC (apiperu.dev): si está configurado, el DNI debe existir y se usan los nombres oficiales
if (reniec != null && reniec.configurado()) {
    try {
        var persona = reniec.dni(request.dni());
        nombres = persona.nombres();
        apellidos = persona.apellidos();
    } catch (ConsultaPeruService.ErrorConsulta e) {
        if (e.getEstado() == 404) {
            throw new ReglaNegocioException("No se encontró ese DNI en RENIEC");
        }
        // servicio caído o sin saldo: se aceptan los datos escritos
    }
}
```
Explicación: Con `apiperu`, la consulta es un `POST` con el cuerpo `{"dni":"..."}` y la cabecera `Authorization: Bearer <token>`; la respuesta trae `nombres`, `apellido_paterno` y `apellido_materno`. Si el DNI no existe, el registro se rechaza; si el servicio está caído o sin saldo, se aceptan los datos escritos para no bloquear el registro. Sin `DNI_API_TOKEN` la consulta queda desactivada. El endpoint `/consulta/dni/{dni}` es público pero tiene un límite de 10 consultas por minuto por IP (`LimitePorMinuto`).
Evidencia:
![Formulario de registro con los nombres y apellidos completados a partir del DNI](docs/capturas/8-consulta-dni.png)
Resultado esperado: Al escribir un DNI válido, los campos de nombres y apellidos se completan con los datos de RENIEC.
Error frecuente: «El token del servicio de consulta no es válido».
Solución: `DNI_API_TOKEN` está mal copiado o venció: generar uno nuevo en el panel de apiperu.dev, actualizar el `.env` y reiniciar la aplicación.
Verificación: Abrir `http://localhost:8080/consulta/dni/` seguido de un DNI real y ver el JSON con `dni`, `nombres` y `apellidos`. ==Usar un DNI propio o autorizado para la prueba==.
:::

:::paso 7.3.3 Iniciar sesión en las páginas y en la API REST
Objetivo: Autenticar al usuario con su correo y contraseña y entregarle un JWT, en la cookie (páginas) o en el cuerpo de la respuesta (API).
Acción:
1. En `LoginController`, atender `POST /login`: autenticar, registrar el ingreso, emitir el token en la cookie y redirigir según el rol.
2. En `controller/api/AuthController`, atender `POST /api/auth/login` y devolver el token en JSON.
Comando:
```
@PostMapping("/login")
public String ingresar(@RequestParam String correo, @RequestParam String password, HttpServletRequest request,
        HttpServletResponse response) {
    Authentication auth;
    try {
        auth = autenticador.authenticate(new UsernamePasswordAuthenticationToken(correo.trim(), password));
    } catch (DisabledException ex) {
        return "redirect:/login?inactivo";
    } catch (LockedException ex) {
        return "redirect:/login?pendiente";
    } catch (AuthenticationException ex) {
        return "redirect:/login?error";
    }
    String rol = auth.getAuthorities().iterator().next().getAuthority().substring(5);
    usuarioService.registrarIngreso(auth.getName());
    sesion.iniciar(auth.getName(), rol, JwtService.DURACION_CUENTA, request, response);
    return SecurityConfig.ADMINISTRADOR.equals(rol) ? "redirect:/admin" : "redirect:/dashboard";
}
```
```
@PostMapping("/login")
public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
    ...
    return ResponseEntity.ok(new LoginResponse(jwt.emitir(u.getCorreo(), rol, JwtService.DURACION_CUENTA), "Bearer",
            Instant.now().plus(JwtService.DURACION_CUENTA), rol, UsuarioResponse.desde(u)));
}
```
Explicación: Ambos ingresos usan el mismo `AuthenticationManager` (paso 7.2.1). `substring(5)` quita el prefijo `ROLE_` para guardar el rol en el token. `registrarIngreso` guarda el evento `INICIO_SESION` en `actividad_usuario` y marca como resueltas las alertas de inactividad pendientes: cada ingreso reinicia el contador de inactividad. La página muestra un mensaje distinto para credenciales incorrectas, cuenta desactivada o correo sin confirmar, sin revelar si el correo existe.
Evidencia:
![Página de inicio de sesión](docs/informe/capturas/01-login.png)
![Dashboard del propietario después de iniciar sesión](docs/informe/capturas/02-dashboard.png)
Resultado esperado: El propietario llega a `/dashboard` y el administrador a `/admin`; en Postman, la respuesta trae el `token` para usarlo como `Authorization: Bearer`.
Error frecuente: Después de reiniciar, una cuenta recién registrada responde «Correo o contraseña incorrectos».
Solución: La aplicación se ejecutó con una base H2 en memoria, que borra los datos al reiniciar (con la versión anterior ocurría al arrancar sin perfil; hoy, solo si se indica el perfil `pruebas`). Ejecutar sin argumentos de perfil y comprobar en la consola la línea `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro` (paso 6.1.2).
Verificación: `SELECT tipo_evento, fecha_actividad FROM actividad_usuario ORDER BY fecha_actividad DESC;` muestra un `INICIO_SESION` por cada ingreso.
:::

:::paso 7.3.4 Recuperar la contraseña con un código
Objetivo: Permitir que el usuario elija una contraseña nueva sin revelar qué correos están registrados.
Acción:
1. En `/recuperar`, pedir el correo y enviar un código con propósito `RECUPERACION` solo si la cuenta existe y está `ACTIVO`.
2. Mostrar siempre el mismo mensaje, exista o no el correo.
3. En `/recuperar/restablecer`, validar el código y guardar la nueva contraseña con BCrypt.
Comando:
```
/** Siempre responde igual para no revelar qué correos existen. Devuelve el código (modo demo) o null. */
public String solicitarRecuperacion(String correo) {
    return usuarioRepository.findByCorreoIgnoreCase(StringUtils.trimToEmpty(correo))
            .filter(u -> "ACTIVO".equals(u.getEstado()))
            .map(u -> codigos.enviar("RECUPERACION", u.getCorreo(), u, "Alguien pidió restablecer la contraseña de tu"
                    + " cuenta de LegadoSeguro. Usa este código para elegir una nueva."))
            .orElse(null);
}

public void restablecer(String correo, String codigo, String password) {
    if (password == null || password.length() < 8 || password.length() > 72) {
        throw new ReglaNegocioException("La contraseña debe tener entre 8 y 72 caracteres");
    }
    ...
    u.setPasswordHash(passwordEncoder.encode(password));
    auditoria.registrar(u, "RESTABLECER_PASSWORD", "usuario", u.getId(), "Contraseña restablecida con un código enviado al correo");
}
```
Explicación: Si el sistema dijera «ese correo no existe», un atacante podría averiguar quién usa la plataforma; por eso el mensaje es siempre «Si el correo está registrado, te enviamos un código». El cambio queda registrado en la auditoría. El código tiene las mismas reglas que el de registro: 10 minutos, 5 intentos y un solo uso.
Evidencia:
![Pantalla para restablecer la contraseña con el código y la nueva contraseña](docs/capturas/07-recuperar-contrasena.png)
Resultado esperado: Con el código correcto, la página redirige a `/login?restablecida` y la nueva contraseña permite entrar.
Error frecuente: No llega el código al correo.
Solución: Sin las variables `SMTP_HOST`, `SMTP_USER` y `SMTP_PASS` en el `.env` no se envían correos; el código solo llega por correo, así que sin SMTP no es posible confirmar la cuenta. Revisar también la carpeta de spam.
Verificación: Iniciar sesión con la contraseña anterior falla y con la nueva funciona.
:::

:::paso 7.3.5 Ingresar al portal del heredero y del validador con un código
Objetivo: Que los herederos y el validador externo entren sin crear una cuenta ni recordar una contraseña.
Acción:
1. En `/portal/ingreso` (heredero) y `/validador/ingreso` (validador), pedir el correo y enviar un código con propósito `PORTAL` o `VALIDADOR`.
2. Validar el código y emitir un JWT con el rol BENEFICIARIO o VALIDADOR, de 4 horas.
3. Limitar los intentos por minuto y por IP.
Comando:
```
/** Siempre responde igual, para no revelar qué correos son de herederos. Devuelve el código (modo demo) o null. */
public String enviarCodigo(String correo) {
    String c = correo == null ? "" : correo.trim().toLowerCase();
    if (!beneficiarios.existsByCorreoIgnoreCaseAndEstado(c, "ACTIVO")) {
        return null;
    }
    return codigos.enviar("PORTAL", c, null, "Usa este código para entrar a tu espacio de heredero en LegadoSeguro.");
}
```
```
@PostMapping("/ingreso/entrar")
public String entrar(@RequestParam String correo, @RequestParam String codigo, HttpServletRequest request,
        HttpServletResponse response, RedirectAttributes flash) {
    limite.verificar("portal-entrar", 10);
    try {
        portal.entrar(correo, codigo);
    } catch (ReglaNegocioException ex) {
        ...
        return "redirect:/portal/ingreso";
    }
    sesion.iniciar(correo, SecurityConfig.BENEFICIARIO, JwtService.DURACION_PORTAL, request, response);
    return "redirect:/portal";
}
```
Explicación: El heredero y el validador no tienen fila en `usuario`: el JWT se emite con su correo como `sub` y el rol correspondiente, y dura 4 horas (`DURACION_PORTAL`). `LimitePorMinuto` usa una caché de Guava que cuenta los intentos por acción e IP: 5 pedidos de código y 10 intentos de ingreso por minuto. Ya dentro del portal, el heredero valida su identidad en tres capas (correo, DNI y selfie con consentimiento) antes de confirmar su participación. `ValidadorController` repite el mismo esquema con el rol VALIDADOR.
Evidencia:
![Portal del heredero después de ingresar con el código](docs/informe/capturas/06-portal-heredero.png)
![Ingreso del validador externo con el código de 6 dígitos](docs/capturas/07-validador-ingreso.png)
Resultado esperado: Con el código correcto, el heredero llega a `/portal` y el validador a `/validador`; ninguno puede abrir `/dashboard` ni `/admin`.
Error frecuente: «Demasiadas consultas, espera un minuto».
Solución: Se superó el límite de intentos por minuto desde la misma IP. Esperar un minuto y volver a intentarlo.
Verificación: Con la sesión del heredero, abrir `http://localhost:8080/activos` y comprobar que se muestra la página 403.
:::

:::paso 7.3.6 Validar los formularios al instante y no repetir el DNI
Objetivo: Que el usuario vea cada error junto al campo antes de enviar y que un mismo DNI no se registre dos veces (observaciones 2.3 a 2.7, igual que la versión web).
Acción:
1. Crear `static/js/validacion.js`: cada campo se revisa al salir de él y, al pulsar Guardar, todos a la vez; el mensaje aparece debajo del campo y lo escrito se conserva.
2. Marcar las reglas en el HTML con atributos: `data-requerido`, `data-patron` (DNI de 8 dígitos, celular de 9), `type="email"`, `data-min` y `data-igual="#password"`. Agregar `data-validar` al `<form>` en el registro y en el formulario de heredero.
3. Hacer obligatorio el celular de 9 dígitos con `@NotBlank` + `@Pattern("\\d{9}")` en `RegistroForm`, `RegistroRequest`, `BeneficiarioForm` y al editar el perfil; el DNI del heredero también lleva `@NotBlank`.
4. Crear `config/IndicesUnicos.java`, que al arrancar crea en PostgreSQL los índices únicos `ux_usuario_dni` y `ux_beneficiario_dni_propietario` (parcial: solo herederos activos).
5. En `UsuarioService.crearPendiente` rechazar un DNI que ya tiene otra cuenta y traducir `DataIntegrityViolationException` a un mensaje claro junto al campo DNI.
Comando:
```
// config/IndicesUnicos.java (fragmento)
@EventListener(ApplicationReadyEvent.class)
public void crear() {
    ... // solo en PostgreSQL (las pruebas JUnit usan H2)
    crear(jdbc, "ux_beneficiario_dni_propietario",
            "CREATE UNIQUE INDEX IF NOT EXISTS ux_beneficiario_dni_propietario "
                    + "ON beneficiario (id_usuario_propietario, dni) WHERE estado = 'ACTIVO'");
    crear(jdbc, "ux_usuario_dni", "CREATE UNIQUE INDEX IF NOT EXISTS ux_usuario_dni ON usuario (dni)");
}
```
```
// static/js/validacion.js (fragmento)
function error(c) {
  const v = c.value.trim();
  if (c.dataset.requerido !== undefined && !v) return c.dataset.requerido || 'Este campo es obligatorio';
  if (!v) return '';
  if (c.dataset.patron && !new RegExp('^(?:' + c.dataset.patron + ')$').test(v)) return c.dataset.patronMsg || 'El formato no es válido';
  if (c.type === 'email' && !CORREO.test(v)) return c.dataset.correoMsg || 'Ingresa un correo válido';
  ...
  if (c.dataset.igual) { ... return c.dataset.igualMsg || 'Los valores no coinciden'; }
  return '';
}
```
Explicación: La validación del navegador solo ayuda a corregir antes de enviar; el servidor vuelve a validar todo con las anotaciones de los DTO, así que desactivar JavaScript no permite saltarse las reglas. Los índices únicos hacen que la base rechace el duplicado aunque dos solicitudes lleguen casi al mismo tiempo; el índice de herederos es parcial para que un heredero eliminado pueda volver a designarse. Si ya hubiera duplicados en la base, el índice no se crea, se avisa en el log y la aplicación sigue con la validación de los servicios.
Evidencia:
![Registro con errores junto a cada campo: correo no válido, celular de 9 dígitos y contraseñas que no coinciden](docs/capturas/7-3-registro-validacion.png)
![Registro con un DNI que ya tiene cuenta: «Ese DNI ya está asociado a una cuenta. Inicia sesión o recupera tu contraseña.»](docs/capturas/7-3-registro-dni-repetido.png)
resultado: Índices únicos creados al arrancar
```resultado
> SELECT indexname FROM pg_indexes WHERE indexname LIKE 'ux_%' ORDER BY 1;
            indexname            
---------------------------------
 ux_beneficiario_dni_propietario
 ux_usuario_dni
(2 filas)
```
Resultado esperado: Los errores aparecen al salir de cada campo, el formulario no se envía mientras haya alguno y un DNI repetido se rechaza con el mensaje junto al campo DNI.
Error frecuente: En el log aparece «No se creó el índice único ux_usuario_dni (¿hay datos duplicados?)».
Solución: Ya existían dos cuentas con el mismo DNI. Buscarlas con `SELECT dni, count(*) FROM usuario GROUP BY dni HAVING count(*) > 1;`, dejar una sola y reiniciar la aplicación.
Verificación: La prueba `registrar_rechazaUnDniQueYaTieneOtraCuenta` de `UsuarioServiceTest` pasa y la consulta de `pg_indexes` devuelve los dos índices.
:::

### 7.4 M2 Activos digitales y M3 Herederos y validador externo

M2 permite al propietario registrar sus activos digitales (redes sociales, correos, cuentas bancarias, billeteras de cripto y tarjetas) con los datos sensibles cifrados. M3 le permite designar a sus herederos, que dan su consentimiento con un código, y al validador externo que aprobará la entrega de los activos financieros. Cada heredero tiene una lista de documentos requeridos según los activos que recibe.

:::paso 7.4.1 Crear la utilidad de cifrado AES-256-GCM
Objetivo: Cifrar en la base los datos sensibles (descripciones, montos, indicaciones, mensajes y selfies) para que no se puedan leer aunque alguien acceda a las tablas.
Acción:
1. Definir en el `.env` la variable `ENCRYPTION_KEY` con una frase larga y secreta (`application.properties` la asigna a `legadoseguro.cifrado.clave`).
2. Crear `util/Cifrado.java` con los métodos `cifrar` y `descifrar`.
Comando:
```
public Cifrado(@Value("${legadoseguro.cifrado.clave:}") String frase) throws Exception {
    ...
    byte[] bytes = MessageDigest.getInstance("SHA-256").digest(frase.getBytes(StandardCharsets.UTF_8));
    this.clave = new SecretKeySpec(bytes, "AES");
}

public String cifrar(String texto) {
    ...
    byte[] iv = new byte[IV];
    azar.nextBytes(iv);
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(TAG * 8, iv));
    byte[] salida = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
    byte[] dato = Arrays.copyOfRange(salida, 0, salida.length - TAG);
    byte[] tag = Arrays.copyOfRange(salida, salida.length - TAG, salida.length);
    Base64.Encoder b64 = Base64.getEncoder();
    return PREFIJO + b64.encodeToString(iv) + ":" + b64.encodeToString(tag) + ":" + b64.encodeToString(dato);
}
```
Explicación: La clave AES de 256 bits se obtiene aplicando SHA-256 a la frase de `ENCRYPTION_KEY`. GCM cifra y además genera una etiqueta de autenticación (*tag*) de 16 bytes: si alguien altera el dato guardado, el descifrado falla. Cada cifrado usa un IV aleatorio de 12 bytes, por lo que el mismo texto produce un resultado distinto cada vez. El valor se guarda como `enc:<iv>:<tag>:<cifrado>` en Base64; `descifrar` devuelve sin cambios los valores sin el prefijo `enc:` (datos antiguos en texto plano). La misma clase ofrece `sha256` y `tokenAleatorio` para los tokens de un solo uso.
Evidencia:
resultado: Utilidades compartidas del paquete util
```resultado
> ls src/main/java/com/legadoseguro/util
Cifrado.java
LimitePorMinuto.java
Web.java
```
Resultado esperado: La aplicación arranca sin el aviso «Falta legadoseguro.cifrado.clave (variable ENCRYPTION_KEY)».
Error frecuente: «No se pudo descifrar el dato» al abrir la lista de activos.
Solución: La `ENCRYPTION_KEY` cambió después de guardar datos: los datos cifrados con la clave anterior ya no se pueden leer. Restaurar la clave original en el `.env`. Esta clave **no debe cambiarse** una vez que hay datos guardados.
Verificación: Registrar un activo y comprobar que la lista lo muestra legible mientras la base guarda el valor con prefijo `enc:` (paso 7.4.3).
:::

:::paso 7.4.2 Registrar un activo digital con sus datos cifrados
Objetivo: Guardar un activo con su tipo, banco, monto, indicaciones y herederos, cifrando lo sensible.
Acción:
1. Crear `ActivoController` con las rutas `GET /activos`, `GET /activos/nuevo`, `POST /activos` y `POST /activos/{id}/eliminar`.
2. En `ActivoService.aplicar`, validar las reglas del tipo de activo y cifrar la descripción, el monto y las indicaciones.
Comando:
```
private void aplicar(Usuario u, ActivoDigital a, ActivoForm f) {
    TipoActivo tipo = tipos.findById(f.getIdTipo())
            .orElseThrow(() -> new ReglaNegocioException("El tipo de activo no existe"));
    boolean conTarjeta = StringUtils.isNotBlank(f.getUltimos4());
    if (tipo.isEsTarjeta() && !conTarjeta) {
        throw new ReglaNegocioException("Indica los datos de la tarjeta (4 últimos dígitos)");
    }
    ...
    a.setNombre(f.getNombre().trim());
    a.setDescripcion(cifrado.cifrar(f.getDescripcion().trim()));
    a.setTipo(tipo);
    a.setEntidad(entidad);
    a.setRegistrarMonto(f.isRegistrarMonto());
    a.setMoneda(f.getMoneda());
    a.setMonto(null); // el monto va solo cifrado
    a.setMontoCifrado(f.getMonto() == null ? null : cifrado.cifrar(f.getMonto().toPlainString()));
    a.setIndicacionesCifradas(StringUtils.isBlank(f.getIndicaciones()) ? null : cifrado.cifrar(f.getIndicaciones().trim()));
}
```
Explicación: Cada tipo de activo define sus reglas: las cuentas bancarias y tarjetas exigen un banco (`requiere_entidad`), las tarjetas piden los 4 últimos dígitos y la de crédito además el día de pago y de cierre. El nombre del activo queda legible para poder listarlo; la descripción, el monto y las indicaciones de acceso se guardan cifrados. Cada cambio de monto se agrega a `historial_monto` y cada alta, edición o baja queda en la auditoría. La lista (`ActivoVista`) descifra los datos solo para mostrarlos al propietario.
Evidencia:
![Lista de activos digitales con su tipo, banco y herederos asignados](docs/informe/capturas/03-activos.png)
Resultado esperado: El activo aparece en **Mis activos** con la descripción legible y sus herederos asignados.
Error frecuente: «Elige el banco de la cuenta» al guardar una cuenta bancaria.
Solución: Los tipos financieros requieren una entidad: elegirla de la lista o agregar un banco nuevo con el botón de la pantalla (`POST /activos/banco`).
Verificación: Abrir **Editar** en el activo y comprobar que la descripción y las indicaciones se muestran tal como se escribieron.
:::

:::paso 7.4.3 Verificar en la base que los datos sensibles están cifrados
Objetivo: Comprobar que quien lea la base directamente no ve las descripciones de los activos.
Acción: En psql, consultar el nombre y el inicio de la descripción guardada de los activos.
Comando:
```
SELECT nombre, left(descripcion, 45) AS descripcion_guardada FROM activo_digital ORDER BY id_activo;
```
Explicación: La columna `descripcion` no contiene el texto escrito por el propietario (por ejemplo, «Cuenta con fotos familiares»), sino el valor cifrado con el formato `enc:<iv>:<tag>:...`. Los tres activos de ejemplo tienen IV distintos, lo que muestra que cada cifrado es único. Lo mismo ocurre con `monto_cifrado` e `indicaciones_cifradas`.
Evidencia:
resultado: Descripciones de los activos guardadas cifradas (AES-256-GCM)
```resultado
> SELECT nombre, left(descripcion, 45) AS descripcion_guardada FROM activo_digital ORDER BY id_activo;
      nombre       |             descripcion_guardada              
-------------------+-----------------------------------------------
 Facebook personal | enc:smeTFxIquRyjnhjE:4FSVOr4lMmQqzKgdFNOtJQ==
 Gmail principal   | enc:tblLWc/lW3nMxeaI:etPFRPgjW4ydeQc2g+itHQ==
 Cuenta de ahorros | enc:IWi4J2f32KWz+h5u:my/hIGexr0XJRSd50Unf3w==
(3 filas)
```
Resultado esperado: Todas las descripciones empiezan con `enc:` y ninguna muestra el texto original.
Error frecuente: Alguna descripción aparece en texto plano.
Solución: Se guardó sin pasar por `ActivoService` (por ejemplo, con un `INSERT` manual). Editar el activo desde la aplicación para que se vuelva a guardar cifrado.
Verificación: En la aplicación, la misma descripción se lee normalmente en la lista de activos.
:::

:::paso 7.4.4 Designar herederos con su consentimiento por código
Objetivo: Registrar a los herederos del propietario y confirmar que cada uno está de acuerdo, respetando el límite del plan.
Acción:
1. En el formulario de heredero, escribir el correo. La casilla **«Avisar ahora al heredero y verificar su correo»** decide si se pide el código, igual que en la versión JS: sin marcar, el heredero queda «Pendiente de validar» y no recibe aviso; marcada, aparece el botón **Enviar código al correo del heredero** y el campo del código.
2. El botón envía el código con `fetch` (cabecera `X-Requested-With: fetch`) a `POST /herederos/codigo`, que responde JSON sin recargar la página: lo ya escrito en el formulario no se pierde. El heredero recibe un código con propósito `HEREDERO` y se lo dicta al propietario.
3. Completar nombres, DNI, parentesco, activos asignados y, si se marcó la casilla, el código; y guardar. Sin la casilla, el campo del código queda desactivado y no se envía.
4. Al editar un heredero ya verificado, la casilla solo aparece si se cambia el correo; el envío del código al editar no revisa el cupo del plan (no se agrega un heredero nuevo).
5. Comprobar el límite de herederos del plan (Básico: 1; Premium: 2; Familiar: sin límite) y que no se repita el DNI.
6. Si el plan ya está lleno, **+ Designar heredero** no abre el formulario: `GET /herederos/nuevo` consulta `PlanService.limiteAlcanzado` y devuelve a la lista con el aviso «Llegaste al límite de tu plan» y el botón **Ver planes** (igual que la versión web).
7. Mostrar los cupos del plan en la lista y en el formulario, y avisar que al cambiar el correo de un heredero verificado la verificación se pierde.
Comando:
```
/** Envía al correo del heredero el código que él le dictará al propietario. Devuelve el código (modo demo). */
public String enviarCodigo(Usuario u, String correo) {
    if (StringUtils.isBlank(correo) || !correo.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
        throw new ReglaNegocioException("Escribe un correo válido para el heredero");
    }
    planes.verificarLimiteHerederos(u.getId());
    return codigos.enviar("HEREDERO", correo, u, u.getNombreCompleto()
            + " quiere registrarte como heredero en LegadoSeguro. Si estás de acuerdo, entrégale este código.");
}

public synchronized Integer crear(Usuario u, BeneficiarioForm f) {
    validarParentesco(f);
    planes.verificarLimiteHerederos(u.getId());
    if (beneficiarios.existsByPropietarioIdAndDniAndEstado(u.getId(), f.getDni(), "ACTIVO")) {
        throw new ReglaNegocioException("Ya registraste un heredero con ese DNI");
    }
    ...
    boolean verificado = validarCodigo(f);
    ...
    b.setCorreoVerificado(verificado);
    beneficiarios.save(b);
    asignarActivos(u, b, lista);
    ...
}
```
Explicación: El código prueba que el correo pertenece al heredero y que acepta la designación; sin código, el heredero queda «pendiente de validar» y no ve la designación en su portal. `synchronized` evita que un doble clic cree dos herederos iguales. Los activos asignados se guardan en `activo_beneficiario`. Si se cambia el correo de un heredero, vuelve a quedar sin verificar. Eliminar un heredero es una baja lógica y no se permite mientras participa en un proceso de liberación abierto.
Evidencia:
```
// controller/HerederoController.java: con el plan lleno, ofrecer mejorar el plan
@GetMapping("/nuevo")
public String nuevo(@RequestParam(required = false) String correo, Principal p, Model model, RedirectAttributes flash) {
    Usuario u = actual.de(p);
    if (planes.limiteAlcanzado(u.getId())) {
        flash.addFlashAttribute("avisoPlan", true);
        return "redirect:/herederos";
    }
    ...
}
```
![Formulario de heredero nuevo con la casilla «Avisar ahora al heredero y verificar su correo» sin marcar: el heredero quedará «Pendiente de validar»](docs/capturas/7-4-heredero-sin-casilla.png)
![Con la casilla marcada, el código se envía sin recargar la página: «Enviamos el código a kiara@correo.com. Pídele al heredero que te lo dicte.»](docs/capturas/07-heredero-formulario-codigo.png)
![Si se pulsa Enviar código sin correo, el aviso «Escribe primero un correo válido para el heredero» aparece junto al botón](docs/capturas/7-4-codigo-sin-correo.png)
![Formulario de un heredero nuevo con los cupos del plan: «Plan Básico: 0 de 1 heredero usados · te queda 1 cupo»](docs/capturas/7-4-formulario-cupos.png)
![Lista de herederos con el medidor «1 de 1 heredero de tu plan · sin cupos: mejora tu plan para designar más»](docs/capturas/7-4-cupos-herederos.png)
![Con el plan lleno, «+ Designar heredero» muestra el aviso «Llegaste al límite de tu plan» con el botón Ver planes](docs/capturas/7-4-aviso-limite-plan.png)
![Al cambiar el correo de un heredero verificado aparece el aviso «El nuevo correo debe verificarse nuevamente» y vuelve la casilla para enviarle el código](docs/capturas/7-4-aviso-cambio-correo.png)
![Al editar un heredero verificado sin cambiar su correo no se pide código: la casilla no aparece](docs/capturas/7-4-editar-verificado.png)
Resultado esperado: El heredero aparece en **Herederos** marcado como verificado y con sus activos asignados.
Error frecuente: Al pulsar **+ Designar heredero** aparece «Llegaste al límite de tu plan» en lugar del formulario.
Solución: El plan Básico admite 1 heredero y el Premium, hasta 2. Pulsar **Ver planes** y cambiar al Premium (2 herederos) o al Familiar (ilimitados), o eliminar un heredero que ya no corresponda.
Verificación: Ingresar al portal del heredero con su correo (paso 7.3.5) y comprobar que ve la designación del propietario.
:::

:::paso 7.4.5 Calcular los documentos requeridos de cada heredero
Objetivo: Indicar a cada heredero qué documentos debe reunir según los tipos de activo que recibe.
Acción:
1. Los documentos y sus tipos de activo se cargan en `requisito_documental` y `requisito_tipo` (paso 6.2.2).
2. En `DocumentoService.checklist`, armar la lista del heredero: los documentos generales más los que corresponden a sus activos.
3. El propietario anota en `/herederos/{id}/documentos` dónde está el original de cada documento; el heredero los marca como reunidos en su portal.
Comando:
```
/** Aplica si no tiene tipos (todos los herederos) o si algún activo que recibe es de uno de sus tipos. */
@Transactional(readOnly = true)
public List<ItemChecklist> checklist(Beneficiario b) {
    List<ActivoBeneficiario> recibe = asignaciones.activosDelHeredero(b.getId());
    ...
    for (RequisitoDocumental r : requisitos.activosConTipos()) {
        Set<Integer> tiposReq = r.getTipos().stream().map(TipoActivo::getId).collect(Collectors.toSet());
        Set<String> motivos = new TreeSet<>();
        for (ActivoBeneficiario ab : recibe) {
            if (tiposReq.contains(ab.getActivo().getTipo().getId())) {
                motivos.add(ab.getActivo().getNombre());
            }
        }
        if (tiposReq.isEmpty() || !motivos.isEmpty()) {
            DocumentoHeredero d = estados.get(r.getId());
            lista.add(new ItemChecklist(r.getId(), r.getNombre(), r.getDescripcion(), r.isObligatorio(),
                    d == null ? "PENDIENTE" : d.getEstado(), d == null ? null : d.getUbicacion(), List.copyOf(motivos)));
        }
    }
    ...
}
```
Explicación: Un requisito sin tipos asociados (copia del DNI del heredero, certificado de defunción) se pide a todos. Uno con tipos (por ejemplo, el estado de cuenta, solo para cuentas bancarias) se pide únicamente si el heredero recibe un activo de ese tipo, y la lista indica por cuál activo se pide. El estado (PENDIENTE o ENTREGADO) y la ubicación del original se guardan en `documento_heredero`. Los obligatorios aparecen primero.
Evidencia:
![Checklist de documentos requeridos en el portal del heredero](docs/informe/capturas/07-portal-documentos.png)
Resultado esperado: Un heredero que recibe solo redes sociales ve los documentos generales; uno que recibe una cuenta bancaria ve además los documentos financieros.
Error frecuente: «Alguno de los documentos no le corresponde a este heredero».
Solución: Se intentó guardar la ubicación de un documento que no está en la lista del heredero (por ejemplo, porque se le quitó un activo). Recargar la página para ver la lista actualizada.
Verificación: Asignar una cuenta bancaria al heredero y comprobar que aparece «Estado de cuenta reciente» en su lista.
:::

:::paso 7.4.6 Registrar al validador externo
Objetivo: Designar a una persona de confianza (por ejemplo, un notario) que apruebe o rechace la entrega de los activos financieros.
Acción:
1. En **Reglas de liberación**, registrar el nombre, el correo y el teléfono del validador externo.
2. Marcar la opción **Requiere validador externo** en la regla.
3. El validador ingresa en `/validador/ingreso` con un código (paso 7.3.5) y decide en `POST /validador/{id}/decision`.
Comando:
```
if (f.isRequiereValidador() && validador(u).isEmpty()) {
    throw new ReglaNegocioException("Registra primero a tu validador externo");
}
...
public Optional<ValidadorExterno> validador(Usuario u) {
    return validadores.findFirstByPropietarioIdAndEstadoOrderByIdDesc(u.getId(), "ACTIVO");
}
```
```
@PostMapping("/{id}/decision")
public String decidir(@PathVariable Integer id, @RequestParam boolean aprobar,
        @RequestParam(required = false) String observacion, Principal p, RedirectAttributes flash) {
    liberacion.decidirValidacion(p.getName(), id, aprobar, observacion);
    flash.addFlashAttribute("exito", aprobar ? "Aprobaste la entrega de los activos financieros" : "Rechazaste la entrega");
    return "redirect:/validador";
}
```
Explicación: El validador se guarda en `validador_externo` y su decisión en `validacion_externa`. Los activos de baja sensibilidad (redes sociales, correo) se entregan al liberarse el legado; los de categoría FINANCIERA esperan la aprobación del validador cuando la regla lo exige. La regla no se puede guardar con esa opción si aún no hay un validador registrado. Los datos de demostración incluyen al validador `validador@legadoseguro.pe`.
Evidencia:
![Reglas de liberación con la opción de validador externo](docs/informe/capturas/04-reglas.png)
Resultado esperado: La regla queda guardada con la opción de validador externo activada (la auditoría registra «con validador externo») y el validador ve las solicitudes de entrega en su portal.
Error frecuente: «Registra primero a tu validador externo».
Solución: Guardar primero los datos del validador en la misma pantalla y luego activar la opción en la regla.
Verificación: Ingresar como `validador@legadoseguro.pe` en `/validador/ingreso` y comprobar que se abre su portal.
:::


### 7.5 M4 Reglas de liberación y monitoreo de inactividad

**Objetivo del módulo:** que el propietario defina cuándo se considera inactivo y que el sistema lo vigile solo: primero le avisa con un plazo de gracia y, si no vuelve, abre el proceso de liberación. **Archivos principales:** `service/ReglaService.java`, `controller/ReglaController.java`, `dto/ReglaForm.java`, `templates/reglas.html`, `service/MonitoreoService.java`, `templates/sigo-aqui.html` y la ruta `/sigo-aqui` de `controller/LoginController.java`.

:::paso 7.5.1 Guardar la regla de liberación con sus validaciones
Objetivo: Registrar los días de inactividad, los días de gracia, las confirmaciones mínimas y el período de espera final de cada propietario.
Acción:
1. Crear `ReglaForm` con las validaciones de Bean Validation (`@Min`, `@Max`) para los campos numéricos.
2. Crear `ReglaService.guardar`, que aplica las reglas de negocio que el formulario no puede revisar solo.
3. Crear `ReglaController` con `GET /reglas` (pantalla) y `POST /reglas` (guardar).
Comando:
```
// service/ReglaService.java (fragmento)
public static final List<Integer> ESPERAS = List.of(7, 15, 30, 60);

public ReglaLiberacion guardar(Usuario u, ReglaForm f) {
    if (!ESPERAS.contains(f.getDiasPeriodoEspera())) {
        throw new ReglaNegocioException("El período de espera no es válido");
    }
    long total = beneficiarios.countByPropietarioIdAndEstado(u.getId(), "ACTIVO");
    if (total == 0) {
        throw new ReglaNegocioException("Primero designa al menos un beneficiario");
    }
    if (f.getMinConfirmaciones() > total) {
        throw new ReglaNegocioException("Solo tienes " + total + " beneficiario(s): no puedes pedir más confirmaciones");
    }
    Integer limite = planes.limiteDeHerederos(u.getId());
    if (limite != null && f.getMinConfirmaciones() > limite) {
        throw new ReglaNegocioException("Tu plan permite hasta " + limite + " herederos: no puedes pedir más confirmaciones");
    }
    if (f.isRequiereValidador() && validador(u).isEmpty()) {
        throw new ReglaNegocioException("Registra primero a tu validador externo");
    }
    // ... se reutiliza la regla ACTIVA o se crea una nueva, se guarda y se registra GUARDAR_REGLA en la auditoría
}
```
Explicación: Cada propietario tiene una sola regla `ACTIVA`; si ya existe, se actualiza en lugar de crear otra. Las confirmaciones mínimas no pueden superar a los herederos activos ni el límite del plan (el Básico permite 1 y el Premium, 2). El período de espera final solo admite 7, 15, 30 o 60 días. Si se marca **Requiere validador externo**, antes debe existir uno registrado (`POST /reglas/validador`). Los errores de negocio se lanzan como `ReglaNegocioException` y el controlador los muestra en el mismo formulario con `errores.reject(...)`.
Evidencia:
![Pantalla de la regla de liberación con la sugerencia de días y el validador externo](docs/informe/capturas/04-reglas.png)
Resultado esperado: Al pulsar **Guardar** aparece el mensaje «Regla de liberación guardada» y la auditoría registra `GUARDAR_REGLA`.
Error frecuente: «Primero designa al menos un beneficiario».
Solución: Registrar al menos un heredero en **Mis herederos** (módulo M3) antes de configurar la regla.
Verificación: El dashboard muestra la cifra **Regla de liberación activa** en 1 y la tarjeta «Tu regla en acción» con el límite de días elegido.
:::

:::paso 7.5.2 Sugerir los días de inactividad según los ingresos del propietario
Objetivo: Proponer un plazo razonable para que el propietario no reciba alertas innecesarias ni retrase demasiado la entrega.
Acción: Crear `ReglaService.sugerencia`, que lee los inicios de sesión de los últimos 12 meses y calcula el percentil 90 de los intervalos entre ingresos.
Comando:
```
// service/ReglaService.java (fragmento)
/** Percentil 90 de los intervalos entre ingresos de los últimos 12 meses × 3, redondeado a un plazo habitual. */
if (intervalos.size() < 5) {
    return new Sugerencia(90, null, intervalos.size(), false);
}
Collections.sort(intervalos);
long p90 = intervalos.get((int) Math.ceil(0.9 * intervalos.size()) - 1);
long valor = p90 * 3;
int dias90 = (int) valor;
for (int plazo : new int[] {15, 30, 90, 180, 365}) {
    if (valor <= plazo) {
        dias90 = plazo;
        break;
    }
}
return new Sugerencia(Math.max(7, Math.min(3650, dias90)), (int) p90, intervalos.size(), true);
```
Explicación: Se cuentan los días distintos con evento `INICIO_SESION` en `actividad_usuario`. Con menos de 5 intervalos no hay historial suficiente y se propone 90 días. Con historial, se triplica el intervalo «normal más largo» (percentil 90) y se redondea al plazo habitual siguiente (15, 30, 90, 180 o 365), siempre entre 7 y 3650 días. La sugerencia solo rellena el formulario cuando el propietario aún no tiene regla.
Evidencia:
![Bloque de sugerencia de días en la pantalla de reglas](docs/capturas/7-5-sugerencia-dias.png)
Resultado esperado: Un propietario nuevo ve 90 días sugeridos; uno con historial ve el plazo calculado y la cantidad de intervalos usados.
Error frecuente: La sugerencia siempre dice 90 días.
Solución: Es lo esperado mientras haya menos de 5 intervalos entre ingresos en días distintos; con más ingresos la cifra cambia.
Verificación: Con la cuenta de demostración del propietario, la pantalla `/reglas` muestra el texto de la sugerencia sin errores.
:::

:::paso 7.5.3 Programar el monitoreo cada hora con @Scheduled y TransactionTemplate
Objetivo: Revisar la inactividad de todos los propietarios de forma automática, sin que nadie tenga que pulsar un botón.
Acción:
1. Activar las tareas programadas con `@EnableScheduling` en `LegadoSeguroApplication`.
2. Declarar en `application.properties` el retraso inicial y la frecuencia.
3. Crear el método `programado()` en `MonitoreoService`, que abre la transacción con `TransactionTemplate`.
Comando:
```
# src/main/resources/application.properties
legadoseguro.monitoreo.retraso-inicial=PT1M
legadoseguro.monitoreo.cada=PT1H

// service/MonitoreoService.java (fragmento)
@Scheduled(initialDelayString = "${legadoseguro.monitoreo.retraso-inicial:PT1M}",
        fixedDelayString = "${legadoseguro.monitoreo.cada:PT1H}")
public void programado() {
    // Se llama desde la misma clase: @Transactional no aplica, por eso se abre la transacción a mano
    Resumen r = transaccion.execute(estado -> ejecutar());
    log.info("Monitoreo programado: {}", r);
}
```
Explicación: La primera revisión ocurre un minuto después de arrancar y luego cada hora (`fixedDelay`: la siguiente empieza una hora después de que termina la anterior, así nunca se solapan). Spring aplica `@Transactional` mediante un proxy; como `programado()` llama a `ejecutar()` dentro del mismo objeto, el proxy no intervendría y las entidades perezosas (`LAZY`) fallarían. Por eso se usa `TransactionTemplate.execute(...)`, que abre y confirma la transacción de forma explícita. El resumen queda en `logs/legadoseguro.log`.
Evidencia:
resultado: Anotaciones del monitoreo en el código (búsqueda de solo lectura)
```resultado
> grep -rn "EnableScheduling\|@Scheduled" src/main/java
src/main/java/com/legadoseguro/LegadoSeguroApplication.java:7:@org.springframework.scheduling.annotation.EnableScheduling
src/main/java/com/legadoseguro/service/MonitoreoService.java:73:    @Scheduled(initialDelayString = "${legadoseguro.monitoreo.retraso-inicial:PT1M}",

> grep -n "monitoreo" src/main/resources/application.properties
15:# Zona horaria de Perú para fechas y para el monitoreo
31:legadoseguro.monitoreo.retraso-inicial=PT1M
32:legadoseguro.monitoreo.cada=PT1H
```
Resultado esperado: Un minuto después de arrancar aparece en el log la línea `Monitoreo programado: N usuario(s) revisados, ...`.
Error frecuente: `LazyInitializationException` al leer `r.getUsuario()` durante la tarea programada.
Solución: No anotar `programado()` con `@Transactional` esperando que funcione desde la misma clase; envolver la llamada en `transaccion.execute(...)` como en el fragmento.
Verificación: Revisar `logs/legadoseguro.log` y buscar «Monitoreo programado».
:::

:::paso 7.5.4 Ejecutar las cinco etapas del monitoreo
Objetivo: En una sola pasada, resolver alertas, abrir procesos vencidos, alertar a los inactivos, liberar procesos y revisar membresías.
Acción: Crear `MonitoreoService.ejecutar()` con el recorrido de las reglas activas de usuarios activos.
Comando:
```
// service/MonitoreoService.java (fragmento)
// 1. Alertas resueltas: el usuario volvió a entrar después de la alerta
for (AlertaInactividad a : alertas.findByEstado("ENVIADA")) {
    if (actividad.existsByUsuarioIdAndFechaAfter(a.getUsuario().getId(), a.getFechaAlerta())) {
        a.setEstado("RESUELTA");
    }
}
for (ReglaLiberacion r : reglas.activasDeUsuariosActivos()) {
    // ... se omite al usuario que ya tiene un proceso abierto
    if (alerta.isPresent()) {
        // 2. Alerta vencida sin respuesta: se abre el proceso
        if (!alerta.get().getFechaLimite().isAfter(ahora)) {
            liberacion.crearProceso(u, r, "Inactividad superior a " + r.getDiasInactividad() + " días", ...);
            alerta.get().setEstado("VENCIDA");
            iniciados++;
        }
        continue;
    }
    // 3. ¿Está inactivo? Última actividad (o fecha de registro) anterior a los días de la regla
    LocalDateTime ultima = actividad.ultimaActividad(u.getId()).orElse(u.getFechaRegistro());
    if (ultima.isBefore(ahora.minusDays(r.getDiasInactividad()))) {
        enviarAlerta(u, r, ultima);
        nuevasAlertas++;
    }
}
// 4. Liberar los procesos cuya espera final terminó (sin objeciones abiertas)
for (ProcesoLiberacion p : liberacion.listosParaLiberar()) {
    liberados += liberacion.liberar(p);
}
// 5. Membresías mensuales
int membresias = suscripciones.revisarMembresias();
```
Explicación: La última actividad es el último evento de `actividad_usuario` (inicio de sesión o «sigo aquí»); si nunca entró, se usa la fecha de registro. El propietario recibe primero una alerta con plazo de gracia (etapa 3); solo cuando ese plazo vence sin respuesta se abre el proceso (etapa 2). Si inicia sesión en el plazo, la etapa 1 marca la alerta como `RESUELTA`. El método devuelve un `Resumen` con las cinco cifras, que el administrador ve al ejecutarlo a mano (procedimiento 7.11.4).
Evidencia:
resultado: Proceso abierto por el monitoreo y liberado al final del flujo (consulta a PostgreSQL)
```resultado
> SELECT id_proceso, estado, motivo FROM proceso_liberacion;
 id_proceso |  estado  |             motivo             
------------+----------+--------------------------------
          1 | LIBERADO | Inactividad superior a 90 días
(1 fila)
```
Resultado esperado: Con un usuario inactivo, la primera ejecución crea una alerta `ENVIADA`; al vencer la gracia, la siguiente abre el proceso con el motivo «Inactividad superior a N días».
Error frecuente: Se abren dos procesos para el mismo propietario.
Solución: Mantener la comprobación `procesos.existsByPropietarioIdAndFechaFinIsNull(...)` al inicio del recorrido: un propietario con un proceso abierto se salta.
Verificación: En **Administración → Monitoreo**, pulsar **Ejecutar monitoreo ahora** y leer el resumen (usuarios revisados, alertas, procesos iniciados, liberados y cambios de membresía).
:::

:::paso 7.5.5 Enviar la alerta «¿Sigues ahí?» y confirmar con un clic
Objetivo: Que el propietario pueda decir que está bien sin recordar su contraseña, para evitar aperturas falsas del proceso.
Acción:
1. En `enviarAlerta`, generar un enlace aleatorio, guardar solo su huella SHA-256 y enviarlo en la notificación.
2. Crear `GET /sigo-aqui` (muestra el botón) y `POST /sigo-aqui` (confirma) en `LoginController`.
3. Crear `MonitoreoService.sigoAqui(token)` y la vista `sigo-aqui.html`.
Comando:
```
// service/MonitoreoService.java (fragmento)
String token = cifrado.tokenAleatorio();
a.setFechaLimite(LocalDateTime.now().plusDays(r.getDiasGracia()));
a.setTokenHash(Cifrado.sha256(token));
// ... "Confirma con un clic: " + urlBase + "/sigo-aqui?t=" + token

public String sigoAqui(String token) {
    if (token == null || !token.matches("^[0-9a-f]{64}$")) {
        throw new ReglaNegocioException("El enlace no es válido");
    }
    AlertaInactividad a = alertas.findByTokenHash(Cifrado.sha256(token))
            .orElseThrow(() -> new ReglaNegocioException("El enlace no es válido"));
    if (a.getFechaToken() != null || !"ENVIADA".equals(a.getEstado())) {
        throw new ReglaNegocioException("Este enlace ya se usó: tu contador ya está al día");
    }
    if (!a.getFechaLimite().isAfter(LocalDateTime.now())) {
        throw new ReglaNegocioException("El enlace venció. Inicia sesión en LegadoSeguro para confirmar que estás bien");
    }
    a.setEstado("RESUELTA");
    a.setFechaToken(LocalDateTime.now());
    // ... se registra la actividad SIGO_AQUI (reinicia el contador) y la auditoría
}
```
Explicación: En la base solo queda la huella del enlace, igual que con los códigos de verificación. El enlace sirve una sola vez y vence con el plazo de gracia. Abrir el enlace no lo gasta: hace falta pulsar **Sí, sigo aquí** (un `POST`), porque algunos servicios de correo abren los enlaces solos para revisarlos. La dirección base sale de la variable `URL_BASE`.
Evidencia:
![Página «¿Sigues ahí?» con el botón Sí, sigo aquí](docs/capturas/7-5-sigo-aqui.png)
Resultado esperado: La alerta pasa a `RESUELTA`, `actividad_usuario` recibe un evento `SIGO_AQUI` y la auditoría registra `SIGO_AQUI`.
Error frecuente: La página dice «El enlace venció».
Solución: El plazo de gracia ya terminó; iniciar sesión normalmente y, si se abrió un proceso, cancelarlo desde **Procesos**.
Verificación: En **Mi historial** aparece la acción «Confirmó que sigue aquí».
:::

### 7.6 M5 Proceso de liberación

**Objetivo del módulo:** llevar el legado desde la detección hasta la entrega con una máquina de estados controlada: `DETECTADO → EN_CONFIRMACION → EN_ESPERA → LIBERADO`, o `CANCELADO` desde cualquier estado abierto. **Archivos principales:** `service/LiberacionService.java`, `service/PortalService.java`, `controller/ProcesoController.java`, `controller/PortalController.java`, `controller/ValidadorController.java`, `service/ValidadorPortalService.java`, `templates/procesos.html`, `templates/portal/inicio.html`, `templates/validador/*.html` y `static/js/rostro.js`.

Tabla: Estados del proceso de liberación
| Estado | Quién lo provoca | Qué significa |
|---|---|---|
| `DETECTADO` | `crearProceso` | El proceso se acaba de crear (dura solo dentro de la transacción) |
| `EN_CONFIRMACION` | `avisarInicio` | Se avisó al propietario y a los herederos; se esperan confirmaciones |
| `EN_ESPERA` | `reevaluar` | Confirmaron los herederos mínimos de la regla; corre la espera final |
| `LIBERADO` | `liberar` (monitoreo) | Terminó la espera sin objeciones; se crean las entregas |
| `CANCELADO` | Propietario o administrador | El titular está bien o una objeción lo detuvo |

:::paso 7.6.1 Crear el proceso y avisar a los participantes
Objetivo: Abrir el proceso con una foto fija de los activos y una confirmación pendiente por cada pareja activo-heredero.
Acción: Crear `LiberacionService.crearProceso`, que usan el monitoreo (inactividad) y `FallecimientoService.aprobar` (reporte de fallecimiento aprobado).
Comando:
```
// service/LiberacionService.java (fragmento)
public ProcesoLiberacion crearProceso(Usuario propietario, ReglaLiberacion regla, String motivo, String descripcion,
        ReporteFallecimiento reporte) {
    ProcesoLiberacion p = new ProcesoLiberacion();
    p.setPropietario(propietario);
    p.setRegla(regla);
    p.setMotivo(motivo);
    p.setReporteOrigen(reporte);
    procesos.save(p);
    for (ActivoDigital a : activos.findByUsuarioIdAndEstadoOrderByIdAsc(propietario.getId(), "ACTIVO")) {
        ProcesoActivo pa = new ProcesoActivo();
        pa.setProceso(p);
        pa.setActivo(a);
        procesoActivos.save(pa);
    }
    for (ActivoBeneficiario ab : asignaciones.asignacionesDelPropietario(propietario.getId())) {
        ConfirmacionBeneficiario c = new ConfirmacionBeneficiario();
        c.setProceso(p);
        c.setActivo(ab.getActivo());
        c.setBeneficiario(ab.getBeneficiario());
        confirmaciones.save(c);
    }
    auditoria.registrarSistema("INICIAR_PROCESO", "proceso_liberacion", p.getId(), descripcion);
    avisarInicio(p);   // notifica y deja el estado en EN_CONFIRMACION
    return p;
}
```
Explicación: La clase entera está anotada con `@Transactional`: o se guardan el proceso, sus activos y sus confirmaciones, o no se guarda nada. `avisarInicio` notifica al propietario (puede cancelar si está bien) y a cada heredero. Al heredero con correo sin verificar se le envía un texto neutro («tienes una solicitud pendiente»), para mantener reservada la designación hasta que valide su DNI.
Evidencia:
![Lista de procesos de liberación del propietario](docs/informe/capturas/05-procesos.png)
Resultado esperado: El proceso aparece en **Procesos** con estado `EN_CONFIRMACION` y los herederos ven la solicitud en su portal.
Error frecuente: El proceso se crea sin confirmaciones.
Solución: El propietario no había asignado herederos a sus activos; las confirmaciones salen de `activo_beneficiario`. Asignarlos en **Mis activos**.
Verificación: El detalle del proceso lista los activos y una confirmación `PENDIENTE` por cada heredero asignado.
:::

:::paso 7.6.2 Validar el DNI del heredero en el portal
Objetivo: Comprobar que quien entra al portal es la persona designada (segunda de tres capas: correo, DNI y selfie).
Acción: Crear `PortalService.validarDni` y la ruta `POST /portal/solicitudes/{p}/{b}/dni`.
Comando:
```
// service/PortalService.java (fragmento)
public String validarDni(String correo, Integer idProceso, Integer idBeneficiario, String dni) {
    Beneficiario b = participante(correo, idProceso, idBeneficiario);
    if (dni == null || !dni.matches("\\d{8}")) {
        throw new ReglaNegocioException("El DNI debe tener 8 dígitos");
    }
    if (!dni.equals(b.getDni())) {
        throw new ReglaNegocioException("El DNI no coincide con el registrado");
    }
    VerificacionBeneficiario v = verificacion(idProceso, b);
    v.setDniValidado(true);
    v.setFechaDni(LocalDateTime.now());
    verificaciones.save(v);
    b.setCorreoVerificado(true);
    auditoria.registrarSistema("VALIDAR_DNI", "beneficiario", b.getId(), "El heredero " + b.getCorreo() + " validó su DNI");
    return "****" + dni.substring(4);
}
```
Explicación: La primera capa (correo) ya se cumplió al entrar al portal con el código de 6 dígitos. `participante(...)` comprueba que ese correo pertenece al heredero de ese proceso; así nadie puede validar por otro cambiando los números de la ruta. Al validar el DNI, la designación deja de estar reservada y la pantalla solo muestra los últimos 4 dígitos.
Evidencia:
![Portal del heredero con los tres pasos de verificación](docs/informe/capturas/06-portal-heredero.png)
Resultado esperado: El paso 2 queda marcado como completado y se habilita el paso 3 (selfie).
Error frecuente: «El DNI no coincide con el registrado».
Solución: El propietario escribió otro DNI al designar al heredero; debe corregirlo en **Mis herederos**.
Verificación: En la auditoría del administrador aparece `VALIDAR_DNI` con el correo del heredero.
:::

:::paso 7.6.3 Tomar la selfie y revisarla con el detector de rostros (MediaPipe)
Objetivo: Pedir una selfie bien encuadrada como evidencia, revisada en el navegador antes de enviarla.
Acción:
1. Crear `static/js/rostro.js` con la función `revisar(foto)`, que usa el detector de rostros (MediaPipe) cargado por CDN.
2. En `portal/inicio.html`, abrir la cámara, dibujar la foto en un `canvas` de 320 px, revisarla y enviarla como JPEG en base64.
3. Crear `PortalService.guardarSelfie`, que exige el consentimiento y guarda la foto cifrada.
Comando:
```
// static/js/rostro.js (fragmento)
const rostros = d.detect(foto).detections;
if (rostros.length === 0) return 'No se detecta ningún rostro. Toma una selfie donde se vea tu cara de frente.';
if (rostros.length > 1) return 'Se detecta más de un rostro. En la foto debes salir solo tú.';
const caja = rostros[0].boundingBox;
const ancho = caja.width / foto.width;
if (ancho < 0.25) return 'Tu rostro se ve muy pequeño. Acércate a la cámara.';
if (ancho > 0.85) return 'Tu rostro ocupa demasiado espacio. Aléjate un poco para que se vea completo.';
// ... el centro del rostro debe estar en la zona central de la foto
return null;

// service/PortalService.java (fragmento)
if (!consentimiento) {
    throw new ReglaNegocioException("Debes aceptar el tratamiento de tu foto para continuar");
}
if (imagen == null || !imagen.startsWith("data:image/jpeg;base64,") || imagen.length() > 400_000) {
    throw new ReglaNegocioException("La foto no es válida: tómala de nuevo");
}
v.setSelfieCifrada(cifrado.cifrar(imagen));
v.setIpConsentimiento(Web.ip());
```
Explicación: El detector corre en el navegador: la imagen no sale del equipo para esta revisión. Si el modelo no carga en 30 segundos, la foto **no** se acepta sin revisar y se pide reintentar. El servidor vuelve a validar el formato y el tamaño, registra la fecha y la IP del consentimiento (Ley 29733) y guarda la foto con AES-256-GCM. El heredero puede retirar su consentimiento (`/selfie/borrar`): la foto se borra y sus confirmaciones vuelven a `PENDIENTE`. La revisión es una ayuda para encuadrar, no una verificación biométrica.
Evidencia:
![Selfie revisada: mensaje «Rostro detectado y bien encuadrado»](docs/capturas/7-6-selfie-rostro.png)
Resultado esperado: Con una sola cara centrada aparece «✓ Rostro detectado y bien encuadrado» y se habilita **Enviar**.
Error frecuente: «No se pudo cargar la revisión de tu rostro».
Solución: Revisar la conexión y desactivar el bloqueador de anuncios o la protección estricta contra rastreo para el sitio, que bloquean jsdelivr o el modelo de Google Storage.
Verificación: El paso 3 queda «Completado» y la auditoría registra `GUARDAR_SELFIE`.
:::

:::paso 7.6.4 Confirmar la participación y pasar a la espera final
Objetivo: Que el proceso avance a `EN_ESPERA` cuando confirmen los herederos mínimos de la regla.
Acción: Crear `PortalService.confirmar` y `LiberacionService.reevaluar`.
Comando:
```
// service/LiberacionService.java (fragmento)
public void reevaluar(ProcesoLiberacion p, boolean avisar) {
    if (!abierto(p)) {
        return;
    }
    long confirmaron = confirmaciones.herederosQueConfirmaron(p.getId());
    boolean alcanza = confirmaron >= p.getRegla().getMinConfirmaciones();
    if (alcanza && !EN_ESPERA.equals(p.getEstado())) {
        p.setEstado(EN_ESPERA);
        p.setFechaEspera(LocalDateTime.now());
        // ... avisa al propietario: "comenzó la espera final de N días"
    } else if (!alcanza && EN_ESPERA.equals(p.getEstado())) {
        p.setEstado(EN_CONFIRMACION);
        p.setFechaEspera(null);
    }
}
```
Explicación: `confirmar` exige las tres verificaciones y que el heredero no tenga una objeción abierta; marca todas sus filas como `CONFIRMADA` y llama a `reevaluar`. Si luego un heredero objeta o retira su selfie, `reevaluar` puede devolver el proceso a `EN_CONFIRMACION`. Al entrar en espera, el propietario recibe un último aviso para cancelar si está bien.
Evidencia:
![Proceso en EN_ESPERA con la fecha de inicio de la espera final](docs/capturas/7-6-proceso-en-espera.png)
Resultado esperado: Con las confirmaciones mínimas, el proceso muestra `EN_ESPERA`.
Error frecuente: El botón **Confirmar participación** está desactivado.
Solución: Falta validar el DNI o tomar la selfie; el botón se habilita solo con ambos pasos completos.
Verificación: La auditoría registra `CONFIRMAR_PARTICIPACION` y el propietario recibe la notificación de espera final.
:::

:::paso 7.6.5 Presentar objeciones y cancelar el proceso
Objetivo: Dar una salida al heredero que no está de acuerdo y al propietario que sigue activo.
Acción:
1. Crear `PortalService.objetar` y la ruta `POST /portal/solicitudes/{p}/{b}/objecion`.
2. Crear `POST /procesos/{id}/cancelar` y `POST /procesos/{id}/objeciones/{idObjecion}/resolver` en `ProcesoController`.
Comando:
```
// service/PortalService.java (fragmento)
if (m.length() < 10 || m.length() > 300) {
    throw new ReglaNegocioException("Explica el motivo de tu objeción (entre 10 y 300 caracteres)");
}
Objecion o = new Objecion();
o.setProceso(p);
o.setBeneficiario(b);
o.setMotivo(m);
objeciones.save(o);
for (ConfirmacionBeneficiario c : confirmaciones.findByProcesoIdAndBeneficiarioId(idProceso, b.getId())) {
    c.setResultado("OBJETADA");
    c.setFecha(LocalDateTime.now());
}
liberacion.reevaluar(p, false);

// service/LiberacionService.java (fragmento)
public void cancelarPorPropietario(Usuario u, Integer idProceso) {
    ProcesoLiberacion p = procesos.findById(idProceso).filter(x -> x.getPropietario().getId().equals(u.getId()))
            .filter(LiberacionService::abierto)
            .orElseThrow(() -> new ReglaNegocioException("El proceso no existe o ya terminó"));
    p.setEstado(CANCELADO);
    p.setFechaFin(LocalDateTime.now());
    auditoria.registrar(u, "CANCELAR_PROCESO", "proceso_liberacion", p.getId(), "Proceso de liberación cancelado por el propietario");
}
```
Explicación: Una objeción `ABIERTA` bloquea la liberación: `listosParaLiberar()` descarta los procesos que la tengan. El propietario recibe un aviso y puede resolverla; si el titular falleció o no responde, la resuelve el administrador (procedimiento 7.11.2). Solo el dueño del proceso puede cancelarlo y solo mientras esté abierto (`fecha_fin` vacía).
Evidencia:
![Detalle del proceso con una confirmación OBJETADA y la objeción ABIERTA](docs/capturas/7-6-proceso-objecion.png)
Resultado esperado: La confirmación del heredero pasa a `OBJETADA`, la objeción queda `ABIERTA` y el propietario la ve en **Procesos**.
Error frecuente: «Tienes una objeción abierta: no puedes confirmar hasta que se resuelva».
Solución: Es el comportamiento esperado; el heredero podrá confirmar cuando el propietario o el administrador resuelvan la objeción.
Verificación: Al cancelar, el proceso muestra `CANCELADO` y en **Mi historial** aparece «Proceso cancelado».
:::

:::paso 7.6.6 Liberar el legado y pedir la revisión del validador externo
Objetivo: Al terminar la espera final, crear las entregas y retener los activos financieros hasta que el validador externo los revise.
Acción:
1. Crear `LiberacionService.liberar`, que llama el monitoreo (etapa 4).
2. Crear `solicitarValidacion` y `decidirValidacion`.
3. Crear el portal del validador: `GET /validador/ingreso`, `POST /validador/ingreso/codigo`, `POST /validador/ingreso/entrar`, `GET /validador` y `POST /validador/{id}/decision`.
Comando:
```
// service/LiberacionService.java (fragmento)
for (ConfirmacionBeneficiario c : parejas.values()) {
    Entrega e = new Entrega();
    e.setProceso(p);
    e.setActivo(c.getActivo());
    e.setBeneficiario(c.getBeneficiario());
    e.setTokenAccesoHash(Cifrado.sha256(cifrado.tokenAleatorio()));
    boolean retenida = conValidador && c.getActivo().getTipo().isFinanciero();
    e.setEstado(retenida ? "PENDIENTE_VALIDADOR" : "AUTORIZADA");
    entregas.save(e);
}
// ...
if (pendientesValidador > 0) {
    solicitarValidacion(p);   // crea la validación PENDIENTE y escribe al validador
}
```
Explicación: Solo se entregan las parejas activo-heredero `CONFIRMADA`. Si la regla pide validador externo, las entregas de activos financieros quedan en `PENDIENTE_VALIDADOR`. El validador entra con su correo y un código, y aprueba (pasan a `AUTORIZADA`) o rechaza con un motivo de 10 a 300 caracteres (`RECHAZADA`); los herederos reciben el resultado. Los activos digitales no financieros se entregan de inmediato.
Evidencia:
![Portal del heredero con los documentos y las entregas del legado liberado](docs/informe/capturas/07-portal-documentos.png)
![Portal del validador externo con la solicitud pendiente](docs/capturas/7-6-validador-externo.png)
Resultado esperado: El proceso queda `LIBERADO`, los herederos ven lo que reciben y, si hay validador, los activos financieros esperan su decisión.
Error frecuente: El log muestra «El proceso N requiere validador pero el titular no tiene uno activo».
Solución: El propietario desactivó a su validador después de guardar la regla; registrar uno nuevo en **Reglas** y volver a ejecutar el monitoreo.
Verificación: La auditoría registra `LIBERAR_PROCESO` y, tras la decisión, `APROBAR_VALIDACION` o `RECHAZAR_VALIDACION`.
:::

### 7.7 M6 Orientación legal

**Objetivo del módulo:** para los activos financieros LegadoSeguro **no entrega accesos**: genera un paquete de orientación legal por entidad para que el heredero los reclame por la vía legal. **Archivos principales:** `service/GuiaLegalSemilla.java`, `config/DatosIniciales.java`, `model/GuiaLegal.java`, `model/OrientacionLegalGenerada.java` y el método `generarOrientacion` de `LiberacionService`.

:::paso 7.7.1 Sembrar los temas de la guía legal
Objetivo: Tener en la tabla `guia_legal` los textos de orientación que se copian al paquete del heredero.
Acción:
1. Declarar los nombres de los temas como constantes en `GuiaLegalSemilla`.
2. En `DatosIniciales`, insertar los cuatro temas solo si la tabla está vacía.
Comando:
```
// service/GuiaLegalSemilla.java
public final class GuiaLegalSemilla {
    public static final String HEREDEROS_INFORMADOS = "Cómo saber en qué entidades tenía cuentas el titular (SBS — Herederos Informados)";
    public static final String CUENTA_BANCARIA = "Cuentas bancarias de una persona fallecida";
    public static final String TARJETAS = "Tarjetas de crédito y débito de una persona fallecida";
    public static final String CRIPTO = "Billeteras de criptomonedas";
}

// config/DatosIniciales.java (fragmento)
if (guias.count() == 0) {
    guias.saveAll(List.of(
            guia(GuiaLegalSemilla.HEREDEROS_INFORMADOS, "La SBS ofrece el servicio gratuito «Herederos Informados»: ..."),
            guia(GuiaLegalSemilla.CUENTA_BANCARIA, "Para cobrar el saldo de una cuenta del titular fallecido necesitas: ..."),
            guia(GuiaLegalSemilla.TARJETAS, "Comunica el fallecimiento a la entidad emisora para bloquear las tarjetas. ..."),
            guia(GuiaLegalSemilla.CRIPTO, "Las criptomonedas solo se recuperan con la frase de recuperación (semilla) ...")));
}
```
Explicación: Usar constantes evita escribir el mismo título en dos lugares: si cambia un tema, se cambia una sola vez. Los textos citan la SBS (Herederos Informados), SUNARP (sucesión intestada) y el Código Civil (art. 661 para las deudas de tarjeta). La misma tabla guarda las preguntas frecuentes del asistente virtual (procedimiento 7.14.2).
Evidencia:
resultado: Tabla guia_legal creada en PostgreSQL (extracto de \dt)
```resultado
> \dt
 public  | guia_legal                 | tabla | postgres
 public  | orientacion_legal_generada | tabla | postgres
```
Resultado esperado: Al arrancar con la base vacía, `guia_legal` contiene los cuatro temas legales y los temas del asistente.
Error frecuente: Los textos se duplican en cada arranque.
Solución: Mantener la condición `if (guias.count() == 0)`; los temas del asistente se comprueban uno por uno con `findFirstByTema`.
Verificación: Abrir el asistente virtual y comprobar que la lista de temas no tiene repetidos.
:::

:::paso 7.7.2 Generar el paquete de orientación al liberar un activo financiero
Objetivo: Asociar a cada activo financiero liberado la guía que corresponde a su tipo y la entidad a la que debe acudir el heredero.
Acción:
1. Crear `generarOrientacion` en `LiberacionService`, llamado desde `liberar` para cada activo liberado.
2. Mostrar el bloque **Paquete de orientación legal** en `portal/inicio.html`.
Comando:
```
// service/LiberacionService.java (fragmento)
private void generarOrientacion(ProcesoLiberacion p, ActivoDigital a) {
    if (!a.getTipo().isFinanciero()) {
        return;
    }
    String tema = switch (a.getTipo().getNombre()) {
        case "Cuenta bancaria" -> GuiaLegalSemilla.CUENTA_BANCARIA;
        case "Tarjeta de crédito", "Tarjeta de débito" -> GuiaLegalSemilla.TARJETAS;
        case "Billetera de cripto" -> GuiaLegalSemilla.CRIPTO;
        default -> GuiaLegalSemilla.HEREDEROS_INFORMADOS;
    };
    // ... se busca la guía, y si no existe se usa HEREDEROS_INFORMADOS
    o.setEntidadReferencial(a.getEntidad() != null ? a.getEntidad().getNombre()
            : "SBS — Plataforma Herederos Informados");
    orientaciones.save(o);
}
```
Explicación: La entidad referencial sale del banco elegido al registrar el activo (`entidad_financiera`); si no hay, se remite a la plataforma de la SBS. El portal muestra «Activo — acude a: Entidad», el tema y el contenido, con la nota de que la plataforma no entrega accesos financieros.
Evidencia:
![Paquete de orientación legal en el portal del heredero](docs/capturas/7-7-paquete-orientacion.png)
Resultado esperado: Por cada activo financiero liberado aparece una tarjeta con la entidad y los pasos legales.
Error frecuente: El paquete no aparece para una cuenta bancaria.
Solución: El heredero no confirmó ese activo (no hubo entrega) o el tipo del activo no está marcado como financiero en `tipo_activo`.
Verificación: Tras liberar un proceso con una cuenta bancaria, el portal del heredero muestra la guía «Cuentas bancarias de una persona fallecida».
:::

### 7.8 M7 Notificaciones

**Objetivo del módulo:** avisar a cada persona por tres vías: la bandeja dentro de la aplicación, el correo y las notificaciones push del celular o la computadora (app instalable). **Archivos principales:** `service/NotificacionService.java`, `service/CorreoService.java`, `config/CorreoConfig.java`, `service/NotificacionPushService.java`, `controller/PushController.java`, `templates/notificaciones.html`, el fragmento `avisos` de `templates/fragments/layout.html`, `static/js/push.js`, `static/sw.js` y `static/manifest.webmanifest`.

:::paso 7.8.1 Guardar cada aviso en la bandeja y repartirlo por los canales
Objetivo: Tener un único punto de entrada para avisar a un propietario o a un heredero.
Acción: Crear `NotificacionService` con `aUsuario` y `aHeredero`, y la pantalla `GET /notificaciones` en `ReporteController`.
Comando:
```
// service/NotificacionService.java (fragmento)
public void aUsuario(Usuario destino, ProcesoLiberacion proceso, String asunto, String mensaje) {
    guardar(destino, null, proceso, asunto, mensaje, destino.getCorreo());
    push.aUsuario(destino, asunto, mensaje, "/notificaciones");
}

private void guardar(Usuario u, Beneficiario b, ProcesoLiberacion p, String asunto, String mensaje, String correoDestino) {
    Notificacion n = new Notificacion();
    // ...
    n.setAsunto(StringUtils.abbreviate(asunto, 150));
    n.setMensaje(StringUtils.abbreviate(mensaje, 500));
    if (correo.configurado()) {
        n.setCanal("CORREO");
        n.setEstado(correo.enviar(correoDestino, asunto, mensaje) ? "ENVIADA" : "FALLIDA");
    } else {
        n.setCanal("SISTEMA");
        n.setEstado("ENVIADA");
        correo.enviar(correoDestino, asunto, mensaje); // queda en el log
    }
    repo.save(n);
}
```
Explicación: Todos los módulos (monitoreo, liberación, membresía, objeciones) llaman a este servicio y no al correo directamente. La fila en `notificacion` es la evidencia de que se avisó; `StringUtils.abbreviate` (Apache Commons Lang) recorta el texto al tamaño de la columna. La bandeja muestra las 50 más recientes.
Evidencia:
![Bandeja de notificaciones del propietario con la tarjeta «Notificaciones y app»](docs/capturas/7-8-bandeja-notificaciones.png)
Resultado esperado: Cada aviso aparece en la bandeja con su asunto, fecha y canal.
Error frecuente: «value too long for type character varying(150)» al guardar.
Solución: Recortar asunto y mensaje con `StringUtils.abbreviate` antes de guardarlos, como en el fragmento.
Verificación: Después de ejecutar el monitoreo con un usuario inactivo, su bandeja muestra «LegadoSeguro: ¿sigues ahí? Confirma que estás bien».
:::

:::paso 7.8.2 Enviar el correo por SMTP en segundo plano
Objetivo: Enviar los correos sin que la pantalla espere al servidor SMTP.
Acción:
1. Crear `CorreoConfig`, que construye el `JavaMailSender` solo si existe `SMTP_HOST`.
2. Crear `CorreoService.enviar`, que encola el envío en hilos virtuales de Java 21.
Comando:
```
// config/CorreoConfig.java (fragmento)
@Bean
@ConditionalOnExpression("'${SMTP_HOST:}' != ''")
JavaMailSender javaMailSender(@Value("${SMTP_HOST}") String host, @Value("${SMTP_PORT:587}") int puerto, ...) {
    // ... 465 usa SSL; cualquier otro puerto, STARTTLS
}

// service/CorreoService.java (fragmento)
private final ExecutorService envios = Executors.newVirtualThreadPerTaskExecutor();

public boolean enviar(String destino, String asunto, String cuerpo) {
    JavaMailSender sender = mailSender.getIfAvailable();
    if (sender == null || destino == null || destino.toLowerCase().endsWith("@legadoseguro.pe")) {
        log.info("[correo no enviado: sin SMTP o cuenta de prueba] Para: {} | Asunto: {}", destino, asunto);
        return sender != null;
    }
    envios.submit(() -> enviarAhora(sender, destino, asunto, cuerpo));
    return true;
}
```
Explicación: Sin `SMTP_HOST` el bean no existe, `ObjectProvider.getIfAvailable()` devuelve `null` y el correo queda en el log (modo demostración). Las cuentas de prueba `@legadoseguro.pe` no tienen buzón, así que no se les envía nada. El envío real ocurre en un hilo virtual: si el SMTP tarda o falla, el error queda en el log y el usuario no lo nota, porque el aviso ya está en la bandeja.
Evidencia:
![Correo de aviso de LegadoSeguro recibido en la bandeja de entrada](docs/capturas/7-8-correo-recibido.png)
Resultado esperado: El correo llega en segundos y la pantalla responde de inmediato.
Error frecuente: `AuthenticationFailedException` en el log.
Solución: Revisar `SMTP_USER` y `SMTP_PASS` en el `.env`; con Gmail se usa una contraseña de aplicación, no la contraseña normal.
Verificación: El log muestra «Correo enviado a ...» después de provocar un aviso con un correo real.
:::

:::paso 7.8.3 Firmar y enviar las notificaciones push con VAPID
Objetivo: Avisar en el dispositivo aunque la aplicación esté cerrada.
Acción:
1. Crear `NotificacionPushService` con la librería `web-push` y el proveedor criptográfico Bouncy Castle (`bcprov-jdk18on`).
2. Crear `PushController` con las rutas de clave pública, suscribir, prueba y quitar.
Comando:
```
// service/NotificacionPushService.java (fragmento)
if (!publica.isBlank() && !privada.isBlank()) {
    if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
        Security.addProvider(new BouncyCastleProvider());
    }
    p = new PushService(publica, privada, asunto);
}
// ...
int estado = push.send(new Notification(sub, datos)).getStatusLine().getStatusCode();
if (estado == 404 || estado == 410) {
    quitar(endpoint);   // el navegador dio de baja la suscripción
}
```
Explicación: Las claves salen de `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` y `VAPID_SUBJECT`; sin ellas todo funciona igual pero sin push. Cada dispositivo se guarda en `suscripcion_push` (endpoint, `p256dh` y `auth`), del propietario o del correo del heredero. El envío nunca lanza error: si falla, el correo y la bandeja ya tienen el aviso. La prueba responde 503 si el servidor no tiene claves y 409 si el dispositivo aún no se activó.
Evidencia:
resultado: Rutas del controlador de notificaciones push (búsqueda de solo lectura)
```resultado
> grep -n "Mapping" src/main/java/com/legadoseguro/controller/PushController.java
25:    @GetMapping("/push/clave")
32:    @PostMapping({"/notificaciones/push/suscribir", "/portal/push/suscribir"})
41:    @PostMapping({"/notificaciones/push/prueba", "/portal/push/prueba"})
59:    @PostMapping({"/notificaciones/push/quitar", "/portal/push/quitar"})
```
Resultado esperado: Con las claves en el `.env`, `GET /push/clave` devuelve la clave pública; sin ellas devuelve `{"clave":null}`.
Error frecuente: El log dice «Notificaciones push desactivadas, claves VAPID inválidas».
Solución: Generar un par de claves VAPID nuevo y copiar ambas completas, sin espacios ni comillas, en el `.env`.
Verificación: Pulsar **Enviar prueba** y recibir «Prueba de notificación» en el dispositivo.
:::

:::paso 7.8.4 Mostrar la tarjeta «Notificaciones y app» con push.js
Objetivo: Ofrecer en el dashboard, la bandeja y el portal del heredero los botones **Activar notificaciones**, **Enviar prueba**, **Desactivar** e **Instalar app**.
Acción:
1. Crear el fragmento `avisos(ruta, texto)` en `fragments/layout.html`, con el token CSRF en atributos `data-`.
2. Incluirlo en `dashboard.html`, `notificaciones.html` y `portal/inicio.html`.
3. Crear `static/js/push.js`, que decide qué botones se ven y llama a las rutas del procedimiento anterior.
Comando:
```
<!-- templates/fragments/layout.html (fragmento) -->
<section th:fragment="avisos(ruta, texto)" class="avisos" data-avisos aria-labelledby="titulo-avisos"
         th:attr="data-push=${ruta},data-csrf=${_csrf.token},data-csrf-header=${_csrf.headerName}">
  ...
  <button type="button" class="sec instalar" hidden>Instalar app</button>
  <button type="button" class="sec probar" hidden>Enviar prueba</button>
  <button type="button" class="sec desactivar" hidden>Desactivar</button>
  <button type="button" class="pri activar" hidden>Activar notificaciones</button>
</section>

// static/js/push.js (fragmento)
if (await Notification.requestPermission() !== 'granted') {
  decir('El navegador tiene bloqueadas las notificaciones de este sitio: habilítalas en el candado junto a la dirección.', false);
  return;
}
const s = await registro.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: aBytes(clave.clave) });
const r = await fetch(ruta + '/suscribir', { method: 'POST', headers: cabeceras, body: JSON.stringify(s.toJSON()) });
```
Explicación: La ruta base cambia según quién mira (`/notificaciones/push` o `/portal/push`), así el mismo fragmento sirve al propietario y al heredero. Las peticiones llevan la cabecera CSRF que Spring Security exige. **Instalar app** solo aparece cuando el navegador dispara `beforeinstallprompt`. Si la página se abre en un navegador sin soporte, la tarjeta lo explica en lugar de mostrar botones.
Evidencia:
resultado: Pantallas que incluyen la tarjeta de notificaciones (búsqueda de solo lectura)
```resultado
> grep -rn "avisos(" src/main/resources/templates
src/main/resources/templates/dashboard.html:18:      <section th:replace="~{fragments/layout :: avisos('/notificaciones/push', 'Recibe los avisos de inactividad («¿Sigues ahí?») y de tu legado en este dispositivo, además del correo.')}"></section>
src/main/resources/templates/fragments/layout.html:108:<section th:fragment="avisos(ruta, texto)" class="avisos" data-avisos aria-labelledby="titulo-avisos"
src/main/resources/templates/notificaciones.html:15:      <section th:replace="~{fragments/layout :: avisos('/notificaciones/push', 'Recibe los avisos de inactividad («¿Sigues ahí?») y de tu legado en este dispositivo, además del correo.')}"></section>
src/main/resources/templates/portal/inicio.html:13:  <section th:replace="~{fragments/layout :: avisos('/portal/push', 'Recibe los avisos cuando se abra o se libere un legado en este dispositivo, además del correo.')}"></section>
```
![Tarjeta «Notificaciones y app» con los botones Enviar prueba y Desactivar](docs/capturas/7-8-tarjeta-notificaciones.png)
Resultado esperado: Al activar, la tarjeta dice «✓ Te avisaremos en este dispositivo.» y aparecen **Enviar prueba** y **Desactivar**.
Error frecuente: El `fetch` responde 403.
Solución: Falta la cabecera CSRF; comprobar que el fragmento tiene `data-csrf` y `data-csrf-header` y que `push.js` los usa en `cabeceras`.
Verificación: Pulsar **Desactivar** borra la fila de `suscripcion_push` y la tarjeta vuelve a mostrar **Activar notificaciones**.
:::

:::paso 7.8.5 Hacer la aplicación instalable (PWA) con sw.js y el manifiesto
Objetivo: Que LegadoSeguro se pueda instalar como app y reciba los push con la página cerrada.
Acción:
1. Crear `static/manifest.webmanifest` con nombre, colores e íconos de 72 a 512 px (incluido uno `maskable`).
2. Crear `static/sw.js` con los eventos `push` y `notificationclick`.
3. Enlazar el manifiesto en el fragmento `head` y registrar el service worker en `push.js`.
Comando:
```
// static/sw.js (fragmento)
self.addEventListener('push', evento => {
  let datos = {};
  try { datos = evento.data ? evento.data.json() : {}; } catch { datos = { body: evento.data?.text() }; }
  evento.waitUntil(self.registration.showNotification(datos.title || 'LegadoSeguro', {
    body: datos.body || '',
    icon: '/icons/icono-192.png',
    badge: '/icons/icono-96.png',
    lang: 'es-PE',
    data: { url: datos.url || '/' }
  }));
});

<!-- templates/fragments/layout.html (fragmento del head) -->
<link rel="manifest" href="/manifest.webmanifest">
<meta name="theme-color" content="#1A4E8A">
```
Explicación: El service worker vive en la raíz (`/sw.js`) para controlar todas las rutas. Al tocar el aviso abre o enfoca la pantalla indicada en `url` (`/notificaciones` para el propietario, `/portal` para el heredero). El manifiesto usa `display: standalone` y el azul institucional `#1A4E8A`. Los push solo funcionan en `localhost` o con HTTPS.
Evidencia:
resultado: Íconos de la app instalable (listado de solo lectura)
```resultado
> ls src/main/resources/static/icons
apple-touch-icon.png
icono-128.png
icono-144.png
icono-152.png
icono-192.png
icono-384.png
icono-512.png
icono-72.png
icono-96.png
maskable-512.png
```
![Notificación push de prueba recibida en el celular](docs/capturas/7-8-push-celular.png)
Resultado esperado: El navegador ofrece **Instalar app** y la notificación de prueba llega con el ícono de LegadoSeguro.
Error frecuente: Los cambios en `sw.js` no se reflejan.
Solución: El navegador guarda el service worker anterior; en DevTools → **Application → Service workers** pulsar **Update** o **Unregister** y recargar.
Verificación: En DevTools → **Application → Manifest** no aparecen advertencias y el service worker figura como activo.
:::

:::paso 7.8.6 Enviar el correo por la API de Brevo cuando el servidor bloquea SMTP
Objetivo: Que los códigos y avisos lleguen también desde Render, cuyo plan gratuito bloquea los puertos SMTP 25, 465 y 587.
Acción:
1. Agregar a `CorreoService` la variable `BREVO_API_KEY` (y `BREVO_URL`, que por defecto es `https://api.brevo.com`).
2. Si `BREVO_API_KEY` tiene valor, enviar con `enviarPorBrevo`: un `POST /v3/smtp/email` por HTTPS con la misma plantilla HTML; si no, seguir con SMTP (procedimiento 7.8.2).
3. Agregar `BREVO_API_KEY` a `render.yaml` (`sync: false`) y a `.env.example`.
4. Crear la cuenta gratuita en brevo.com, verificar como remitente el correo de `SMTP_FROM`, crear la clave en *SMTP & API → API keys* y ponerla en Render como `BREVO_API_KEY`.
Código:
```java
boolean enviarPorBrevo(String destino, String asunto, String cuerpo, String nombreAdjunto, byte[] adjunto) {
    InternetAddress de = new InternetAddress(remitente);          // SMTP_FROM: "LegadoSeguro <correo>"
    ObjectNode datos = json.createObjectNode();
    datos.putObject("sender").put("email", de.getAddress()).put("name", de.getPersonal());
    datos.putArray("to").addObject().put("email", destino);
    datos.put("subject", asunto);
    datos.put("htmlContent", plantillaHtml(asunto, cuerpo));
    HttpRequest req = HttpRequest.newBuilder(URI.create(brevoUrl + "/v3/smtp/email"))
            .header("api-key", brevoClave).header("content-type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(datos))).build();
    HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
    return r.statusCode() / 100 == 2;                            // 201 = Brevo aceptó el correo
}
```
Explicación: Render dejó de permitir en sus servicios gratuitos la salida a los puertos SMTP (anuncio del 16/09/2025): la conexión a `smtp.gmail.com:587` termina en *timeout* y el código no llega, aunque las variables `SMTP_*` estén bien. Brevo recibe el correo por HTTPS (puerto 443, que no está bloqueado) y lo entrega. El envío sigue en un hilo virtual y los errores quedan en el log, igual que con SMTP. En la laptop `BREVO_API_KEY` puede quedar vacía y se usa SMTP.
Evidencia:
```resultado
> .\mvnw.cmd test -Dtest=CorreoServiceTest
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in com.legadoseguro.service.CorreoServiceTest
```
Resultado esperado: La prueba levanta un servidor local que hace de Brevo y comprueba la clave `api-key`, el remitente, el destino, el asunto y que el código va en el HTML; si Brevo responde 401, el envío devuelve `false` sin romper la pantalla.
Error frecuente: En el log de Render aparece «No se pudo enviar el correo … (Brevo 401)» o «(Brevo 400) … sender is not valid».
Solución: 401: la clave está mal copiada en `BREVO_API_KEY`. 400 con *sender*: el correo de `SMTP_FROM` no está verificado como remitente en Brevo.
Verificación: En el log de Render aparece «Correo enviado a … (Brevo)» y el código llega al buzón (revisar también Spam).
:::

### 7.9 M8 Auditoría y reportes

**Objetivo del módulo:** dejar constancia de quién hizo qué y cuándo (RNF-05), y ofrecer al propietario y al administrador reportes que se pueden descargar en Excel. **Archivos principales:** `service/AuditoriaService.java`, `service/ReporteService.java`, `controller/ReporteController.java`, `templates/reportes.html`, `templates/historial.html` y `templates/admin/auditoria.html`.

:::paso 7.9.1 Registrar la auditoría desde todos los servicios
Objetivo: Guardar en la tabla `auditoria` cada acción importante con su usuario, entidad, descripción e IP.
Acción: Crear `AuditoriaService` con `registrar` (acción de un usuario) y `registrarSistema` (monitoreo, heredero o validador sin cuenta).
Comando:
```
// service/AuditoriaService.java (fragmento)
@Transactional(propagation = Propagation.REQUIRED)
public void registrar(Usuario usuario, String accion, String entidad, Integer idEntidad, String descripcion) {
    Auditoria a = new Auditoria();
    a.setUsuario(usuario);
    a.setAccion(accion);
    a.setEntidad(entidad);
    a.setIdEntidad(idEntidad);
    a.setDescripcion(StringUtils.abbreviate(descripcion, 300));
    a.setIpOrigen(Web.ip());
    repo.save(a);
}

public void registrarSistema(String accion, String entidad, Integer idEntidad, String descripcion) {
    registrar(null, accion, entidad, idEntidad, descripcion);
}
```
Explicación: Con `Propagation.REQUIRED` el registro entra en la misma transacción que la acción: si la acción falla y se revierte, la auditoría también. Las acciones usan nombres fijos en mayúsculas (`GUARDAR_REGLA`, `INICIAR_PROCESO`, `PAGO_PLAN`, `SIGO_AQUI`...) y `ReporteService.legible` las traduce a texto para las pantallas. La IP sale de `util/Web.ip()`.
Evidencia:
![Auditoría del administrador con filtros por acción, texto y fechas](docs/capturas/7-9-admin-auditoria.png)
Resultado esperado: Cada acción del sistema aparece en la auditoría con fecha, usuario (o vacío si fue el sistema) e IP.
Error frecuente: La auditoría guarda una acción que en realidad falló.
Solución: No capturar la excepción dentro del servicio que audita; dejar que se propague para que la transacción se revierta completa.
Verificación: Guardar una regla y comprobar que la fila `GUARDAR_REGLA` aparece en **Administración → Auditoría**.
:::

:::paso 7.9.2 Mostrar el reporte y el historial del propietario
Objetivo: Resumir el legado del propietario y mostrarle sus últimas 100 acciones.
Acción: Crear `ReporteService.reporte` y `ReporteService.historial`, y las rutas `GET /reportes` y `GET /historial`.
Comando:
```
// service/ReporteService.java (fragmento)
public List<Fila> historial(Usuario u) {
    List<Fila> filas = new ArrayList<>();
    auditoria.findByUsuarioIdOrderByFechaDesc(u.getId(), PageRequest.of(0, 100))
            .forEach(a -> filas.add(new Fila(a.getFecha(), legible(a.getAccion()), a.getDescripcion(), a.getIpOrigen())));
    actividad.findTop10ByUsuarioIdOrderByFechaDesc(u.getId())
            .forEach(a -> filas.add(new Fila(a.getFecha(), legible(a.getTipoEvento()), null, a.getIpOrigen())));
    filas.sort(Comparator.comparing(Fila::fecha).reversed());
    return filas.size() > 100 ? filas.subList(0, 100) : filas;
}
```
Explicación: El reporte cuenta activos por tipo (marcando los financieros), suma los montos por moneda, cuenta herederos verificados y procesos por estado. El historial mezcla la auditoría con los últimos ingresos de `actividad_usuario` y los ordena del más reciente al más antiguo. Los records de Java (`Fila`, `Reporte`) llevan los datos a Thymeleaf sin crear clases extra.
Evidencia:
![Pantalla de reportes del propietario](docs/capturas/7-9-reportes.png)
Resultado esperado: La pantalla muestra las cifras del legado y el historial lista las acciones con texto legible («Regla guardada», «Inicio de sesión»).
Error frecuente: En el historial aparece el código `ADELANTAR_ESPERA` en lugar de un texto.
Solución: Agregar el caso correspondiente al `switch` de `legible`; las acciones sin traducción se muestran tal cual.
Verificación: Iniciar sesión y comprobar que «Inicio de sesión» aparece primero en `/historial`.
:::

:::paso 7.9.3 Exportar a Excel con Apache POI
Objetivo: Descargar el legado del propietario (y la auditoría del administrador) en un archivo `.xlsx`.
Acción:
1. Agregar la dependencia `poi-ooxml` al `pom.xml`.
2. Crear `excelPropietario` y `excelAuditoria` en `ReporteService`.
3. Crear `GET /reportes/excel` y `GET /admin/auditoria/excel`.
Comando:
```
// service/ReporteService.java (fragmento)
try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
    CellStyle titulo = estiloTitulo(libro);
    Sheet hoja = libro.createSheet("Activos");
    encabezado(hoja, titulo, "Activo", "Tipo", "Banco", "Moneda", "Monto", "Herederos");
    // ... hojas "Herederos" e "Historial"
    libro.write(out);
    return out.toByteArray();
}

// controller/ReporteController.java (fragmento)
return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"LegadoSeguro_mi_legado.xlsx\"")
        .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(reportes.excelPropietario(actual.de(p)));
```
Explicación: El libro tiene tres hojas (Activos, Herederos, Historial) con encabezado en negrita y columnas ajustadas. Los datos cifrados se descifran solo al construir el archivo, en el servidor. `try-with-resources` cierra el libro aunque ocurra un error. La auditoría del administrador respeta los filtros elegidos en pantalla.
Evidencia:
resultado: Dependencia de Apache POI en el pom.xml (extracto de las dependencias)
```resultado
=== > dependencias del pom (artifactId)
spring-boot-starter-parent legadoseguro spring-boot-h2console spring-boot-starter-actuator spring-boot-starter-data-jpa spring-boot-starter-validation spring-boot-starter-webmvc h2 postgresql spring-boot-starter-mail poi-ooxml guava commons-lang3 web-push bcprov-jdk18on ...
```
![Archivo LegadoSeguro_mi_legado.xlsx abierto en Excel con sus tres hojas](docs/capturas/7-9-excel-propietario.png)
Resultado esperado: Se descarga `LegadoSeguro_mi_legado.xlsx` y Excel lo abre sin reparaciones.
Error frecuente: Excel avisa que el archivo está dañado.
Solución: Llamar a `libro.write(out)` antes de `out.toByteArray()` y no escribir nada más en la respuesta.
Verificación: El archivo contiene las hojas **Activos**, **Herederos** e **Historial** con los mismos datos que la pantalla.
:::

### 7.10 M9 Suscripciones y pagos

**Objetivo del módulo:** ofrecer el plan Básico (gratuito, 1 heredero), el Premium (S/ 9.90 al mes, hasta 2 herederos) y el Familiar (S/ 19.90 al mes, sin límite), cobrar con Niubiz en ambiente de pruebas (sandbox) y manejar el ciclo de la membresía: vence al mes, avisa, da 7 días de gracia y se puede renovar, cancelar y reanudar. **Archivos principales:** `service/PlanService.java`, `service/SuscripcionService.java`, `controller/SuscripcionController.java`, `controller/NiubizController.java`, `service/NiubizService.java`, `templates/suscripcion.html`, `templates/suscripcion-pago.html` y `templates/comprobante.html`.

:::paso 7.10.1 Sembrar los planes y aplicar el límite de herederos
Objetivo: Tener los tres planes en la base y respetar el límite del plan vigente.
Acción:
1. Sembrar los planes en `DatosIniciales`.
2. Crear `PlanService` con `suscripcionVigente`, `planActual`, `limiteDeHerederos` y `verificarLimiteHerederos`.
Comando:
```
// service/PlanService.java (fragmento)
public static final int DIAS_GRACIA = 7;
// ...
public Integer limiteDeHerederos(Integer idUsuario) { ... }   // null = sin límite
```
Explicación: Un plan con `limite_herederos` vacío no tiene límite. Si el propietario no tiene una suscripción vigente, su plan es el Básico. Una suscripción de pago sigue vigente hasta `fecha_fin` más los 7 días de gracia (si no la canceló). El límite se revisa al designar herederos y al guardar la regla (procedimiento 7.5.1).
Evidencia:
resultado: Planes sembrados en PostgreSQL
```resultado
> SELECT nombre, precio, limite_herederos, estado FROM plan ORDER BY precio;
  nombre  | precio | limite_herederos | estado 
----------+--------+------------------+--------
 Básico   |   0.00 |                1 | ACTIVO
 Premium  |   9.90 |                2 | ACTIVO
 Familiar |  19.90 |                  | ACTIVO
(3 filas)
```
Resultado esperado: La pantalla **Suscripción** muestra los tres planes y el propietario Básico no puede designar un segundo heredero: **+ Designar heredero** muestra el aviso «Llegaste al límite de tu plan» con el botón **Ver planes**, que lleva a `/suscripcion`.
Error frecuente: Un plan desactivado por el administrador sigue apareciendo para la compra.
Solución: Filtrar por `estado = 'ACTIVO'` al listar (`planesActivos()`) y al iniciar el pago.
Verificación: Con el plan Básico y un heredero activo, pulsar **+ Designar heredero** muestra el aviso del límite (captura del paso 7.4.4) y la prueba `conElPlanLlenoDesignarHerederoOfreceMejorarElPlan` pasa.
:::

:::paso 7.10.2 Iniciar el pago con términos aceptados y tipo de comprobante
Objetivo: Crear la suscripción y el pago `PENDIENTE` con el monto tomado de la base, nunca del navegador.
Acción: Crear `SuscripcionService.iniciarPago` y la ruta `POST /suscripcion/pagar`.
Comando:
```
// service/SuscripcionService.java (fragmento)
if (!aceptoTerminos) {
    throw new ReglaNegocioException("Acepta los términos y condiciones para continuar");
}
boolean factura = "FACTURA".equals(tipoComprobante);
if (factura) {
    if (!rucLimpio.matches("^(10|15|17|20)\\d{9}$")) {
        throw new ReglaNegocioException("El RUC debe tener 11 dígitos y empezar con 10, 15, 17 o 20");
    }
    // ... razón social entre 3 y 150 caracteres
}
// ...
Pago p = new Pago();
p.setSuscripcion(s);
p.setMonto(plan.getPrecio());
p.setEstado("PENDIENTE");
p.setNumeroPedido(1000 + (int) (pagos.count() + 1));
p.setTipoComprobante(factura ? "FACTURA" : "BOLETA");
pagos.save(p);
auditoria.registrar(u, "ACEPTAR_TERMINOS", "pago", p.getId(), "Aceptó los términos y condiciones antes de pagar el pedido " + p.getNumeroPedido());
```
Explicación: La aceptación de términos queda en la auditoría como evidencia. Para factura, el botón **Buscar** consulta el RUC en SUNAT (procedimiento 8.1) y rellena la razón social. Si había un intento anterior `PENDIENTE`, pasa a `EXPIRADO` para no tener dos pedidos abiertos. Con una membresía vigente, solo se puede renovar desde 7 días antes del vencimiento.
Evidencia:
![Ventana de compra del plan Premium con boleta o factura y aceptación de términos](docs/capturas/7-10-compra-premium.png)
Resultado esperado: Se crea un pedido con número correlativo (desde 1001) y el usuario pasa a la pantalla de pago.
Error frecuente: «Tu plan vence el ...: podrás renovarlo desde 7 días antes».
Solución: Es la regla de renovación (`DIAS_PARA_RENOVAR = 7`); para la demostración, el administrador puede adelantar el vencimiento (procedimiento 7.11.4).
Verificación: La auditoría registra `ACEPTAR_TERMINOS` con el número de pedido.
:::

:::paso 7.10.3 Aprobar el pago, activar la membresía mensual y emitir el comprobante
Objetivo: Activar el plan por un mes (o sumar un mes si es renovación) y numerar la boleta o factura de demostración.
Acción:
1. Crear `confirmarPagoSimulado` (sin credenciales de Niubiz) y `confirmarNiubiz` (procedimiento 8.2).
2. Crear el método privado `aprobar`, común a ambos.
3. Crear la vista `comprobante.html` y la ruta `GET /suscripcion/comprobante/{id}`.
Comando:
```
// service/SuscripcionService.java (fragmento de aprobar)
LocalDateTime base = renovacion && anterior.get().getFechaFin().isAfter(ahora) ? anterior.get().getFechaFin() : ahora;
s.setEstado("ACTIVA");
s.setFechaInicio(ahora);
s.setFechaFin(base.plusMonths(1));
String serie = "FACTURA".equals(p.getTipoComprobante()) ? "F001" : "B001";
ComprobanteSerie cs = series.bloquear(serie).orElseThrow(() -> new IllegalStateException("Falta la serie " + serie));
cs.setUltimo(cs.getUltimo() + 1);
p.setSerie(serie);
p.setNumeroComprobante(cs.getUltimo());
p.setEstado("COMPLETADO");
p.setCodigoAccion("000");
```
Explicación: Si es una renovación anticipada, el mes nuevo se suma a la fecha en que vencía el anterior, así no se pierden días pagados. El correlativo se toma con bloqueo de fila (`series.bloquear`) para que dos pagos simultáneos no reciban el mismo número; el comprobante se muestra como `B001-00000001`. La boleta indica que es un **documento de demostración**: ambiente de pruebas, sin cobro real y sin validez tributaria. Se puede imprimir o guardar en PDF con el navegador.
Evidencia:
![Boleta de demostración B001 con subtotal, IGV y total](docs/capturas/7-10-boleta-demostracion.png)
Resultado esperado: El plan Premium queda vigente por un mes, la bandeja recibe «Tu boleta B001-... de LegadoSeguro» y el comprobante se puede imprimir.
Error frecuente: «Falta la serie B001».
Solución: La tabla `comprobante_serie` está vacía; `DatosIniciales` la siembra con `B001` y `F001` al arrancar con la base vacía.
Verificación: La auditoría registra `PAGO_PLAN` y el dashboard muestra «Plan Premium».
:::

:::paso 7.10.4 Avisar el vencimiento, aplicar los 7 días de gracia, cancelar y reanudar
Objetivo: Manejar el fin de cada mes sin que el propietario pierda sus datos.
Acción:
1. Crear `revisarMembresias`, que el monitoreo llama en su etapa 5.
2. Crear `cancelar` y `reanudar` con las rutas `POST /suscripcion/cancelar` y `POST /suscripcion/reanudar`.
Comando:
```
// service/SuscripcionService.java (fragmento)
public static final int DIAS_AVISO = 3;
public static final int DIAS_PARA_RENOVAR = 7;

if ((cancelada && !fin.isAfter(ahora)) || (!cancelada && !fin.plusDays(PlanService.DIAS_GRACIA).isAfter(ahora))) {
    s.setEstado(cancelada ? "CANCELADA" : "VENCIDA");          // pasa al plan Básico
} else if (!cancelada && s.getAvisoVencida() == null && !fin.isAfter(ahora)) {
    s.setAvisoVencida(ahora);                                 // "tu plan venció; lo conservas 7 días más"
} else if (!cancelada && s.getAvisoPorVencer() == null && fin.isAfter(ahora) && !fin.isAfter(ahora.plusDays(DIAS_AVISO))) {
    s.setAvisoPorVencer(ahora);                               // "tu plan vence el ..."
}
```
Explicación: Cada aviso se envía una sola vez gracias a las columnas `aviso_por_vencer` y `aviso_vencida`. Si el propietario cancela, conserva el plan hasta el fin del mes pagado y luego pasa al Básico sin gracia; si no renueva, tiene 7 días de gracia. En ningún caso pierde activos ni herederos: solo no puede designar más de los que permite el Básico. **Reanudar** quita la marca de cancelación mientras el mes siga vigente.
Evidencia:
![Pantalla de suscripción con la membresía por vencer y los botones Renovar y Cancelar membresía](docs/capturas/7-10-membresia-por-vencer.png)
Resultado esperado: El propietario recibe «tu plan vence el ...» 3 días antes, «tu plan venció» al vencer y «ahora tienes el plan Básico» al terminar la gracia.
Error frecuente: Los avisos no llegan aunque la fecha ya pasó.
Solución: Los avisos los envía el monitoreo; esperar la siguiente hora o ejecutarlo a mano desde **Administración → Monitoreo**.
Verificación: Usar **Adelantar membresía** (procedimiento 7.11.4) tres veces seguidas de **Ejecutar monitoreo ahora** y revisar la bandeja después de cada paso.
:::

### 7.11 M10 Administración y disputas

**Objetivo del módulo:** dar al administrador un panel para gestionar usuarios, planes, documentos, reportes de fallecimiento, objeciones, reclamos y el monitoreo, con herramientas para demostrar los plazos sin esperar días. **Archivos principales:** `controller/AdminController.java`, `service/AdminService.java`, `service/FallecimientoService.java`, `service/ReclamoService.java`, `controller/ReclamoController.java` y `templates/admin/*.html`.

:::paso 7.11.1 Proteger el panel y revisar los reportes de fallecimiento
Objetivo: Que solo el rol ADMINISTRADOR entre a `/admin/**` y pueda aprobar o rechazar los reportes de fallecimiento de los herederos.
Acción:
1. Restringir las rutas en `SecurityConfig`.
2. Crear en `AdminController` las rutas `GET /admin/fallecimientos`, `POST /admin/fallecimientos/{id}/aprobar` y `POST /admin/fallecimientos/{id}/rechazar`.
3. Crear `FallecimientoService.aprobar` y `rechazar`.
Comando:
```
// config/SecurityConfig.java (fragmento)
.requestMatchers("/admin/**", "/api/admin/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
        "/actuator/**").hasRole(ADMINISTRADOR)

// service/FallecimientoService.java (fragmento)
ReglaLiberacion regla = reglas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ACTIVA")
        .orElseThrow(() -> new ReglaNegocioException("El titular no tiene una regla de liberación activa: no se puede abrir el proceso"));
if (procesos.existsByPropietarioIdAndFechaFinIsNull(titular.getId())) {
    throw new ReglaNegocioException("El titular ya tiene un proceso de liberación en curso");
}
r.setEstado("APROBADO");
r.setRevisor(admin);
liberacion.crearProceso(titular, regla, "Fallecimiento reportado por un heredero y revisado por el administrador",
        "Se abrió el proceso por un reporte de fallecimiento aprobado", r);
```
Explicación: Un heredero puede reportar el fallecimiento del titular con la fecha y el documento; el administrador lo revisa. Al aprobar, se abre el proceso de liberación sin esperar la inactividad (el proceso guarda el reporte de origen). Al rechazar, se exige una observación y se avisa al heredero.
Evidencia:
![Panel del administrador con las cifras generales](docs/informe/capturas/08-admin.png)
Resultado esperado: El reporte pasa a `APROBADO` y aparece un proceso nuevo con el motivo «Fallecimiento reportado por un heredero...».
Error frecuente: Un propietario que entra a `/admin` ve la página de acceso denegado.
Solución: Es lo correcto: solo el rol ADMINISTRADOR pasa la regla `hasRole(ADMINISTRADOR)`.
Verificación: La auditoría registra `APROBAR_REPORTE` y luego `INICIAR_PROCESO`.
:::

:::paso 7.11.2 Resolver objeciones cuando el titular falleció o no responde
Objetivo: Que el administrador decida sobre una objeción abierta: desestimarla o cancelar el proceso.
Acción: Crear `LiberacionService.resolverObjecionAdmin`, la ruta `POST /admin/objeciones/{id}/resolver` y la vista `admin/objeciones.html`.
Comando:
```
// service/LiberacionService.java (fragmento)
if (n.length() < 10 || n.length() > 250) {
    throw new ReglaNegocioException("Escribe una nota de entre 10 y 250 caracteres");
}
if ("DESESTIMAR".equals(decision)) {
    o.setEstado("RESUELTA");
    o.setFechaResolucion(LocalDateTime.now());
    auditoria.registrar(admin, "RESOLVER_OBJECION_ADMIN", "objecion", o.getId(), "Desestimada por el administrador: " + n);
    // ... avisa al heredero que puede volver a confirmar
} else if ("CANCELAR_PROCESO".equals(decision)) {
    // ... resuelve todas las objeciones abiertas, cancela el proceso y avisa a todos los herederos
    p.setEstado(CANCELADO);
    p.setFechaFin(LocalDateTime.now());
} else {
    throw new ReglaNegocioException("Elige desestimar la objeción o cancelar el proceso");
}
```
Explicación: Si el titular está vivo, él mismo resuelve la objeción en **Procesos**; si falleció o no responde, la disputa quedaría bloqueada para siempre, por eso la resuelve el administrador. La nota es obligatoria porque se envía a los herederos como motivo. Al desestimar, el proceso continúa; al cancelar, termina para todos.
Evidencia:
![Objeciones del administrador con las opciones Desestimar y Cancelar el proceso](docs/capturas/7-11-admin-objeciones.png)
Resultado esperado: La objeción pasa a `RESUELTA` y, según la decisión, el proceso continúa o queda `CANCELADO`.
Error frecuente: «La objeción ya fue resuelta o el proceso terminó».
Solución: El propietario la resolvió antes o el proceso ya se canceló; recargar la lista.
Verificación: La auditoría registra `RESOLVER_OBJECION_ADMIN` (y `CANCELAR_PROCESO_ADMIN` si se canceló).
:::

:::paso 7.11.3 Atender el libro de reclamaciones
Objetivo: Recibir reclamos públicos y responderlos dentro de 15 días hábiles.
Acción:
1. Crear `ReclamoController` (formulario público `/reclamaciones`) y `ReclamoService.registrar`.
2. Crear en `AdminController` las rutas `GET /admin/reclamos`, `POST /admin/reclamos/{id}/en-proceso` y `POST /admin/reclamos/{id}/respuesta`.
Comando:
```
// service/ReclamoService.java (fragmento)
/** 15 días hábiles (sin sábados ni domingos). */
public static LocalDateTime fechaLimite(LocalDateTime registro) {
    // ... avanza día a día y solo cuenta de lunes a viernes
    while (habiles < 15) {
        ...
    }
}
```
Explicación: Cualquier persona, sin cuenta, puede dejar un reclamo; recibe la constancia y el plazo máximo de respuesta. El administrador ve primero los pendientes con su fecha límite, los marca **En proceso** y guarda la respuesta, que se envía por correo. El panel cuenta los reclamos no resueltos.
Evidencia:
![Reclamos del administrador con la fecha límite de cada uno](docs/capturas/7-11-admin-reclamos.png)
Resultado esperado: El reclamo aparece en el panel con su fecha límite y cambia de estado al responder.
Error frecuente: La fecha límite cae en sábado.
Solución: Contar solo días de lunes a viernes, como en `fechaLimite`.
Verificación: Un reclamo registrado un lunes muestra como límite el lunes de tres semanas después.
:::

Tabla: Botones de demostración del administrador
| Botón | Ruta | Efecto |
|---|---|---|
| Simular inactividad | `POST /admin/usuarios/{id}/simular-inactividad` | Envía ya la alerta «¿sigues ahí?» |
| Adelantar plazo | `POST /admin/alertas/{id}/adelantar` | Vence el plazo de gracia de la alerta |
| Adelantar espera | `POST /admin/procesos/{id}/adelantar-espera` | Termina la espera final del proceso |
| Adelantar membresía | `POST /admin/usuarios/{id}/adelantar-membresia` | Por vencer → vencida → fin de la gracia |
| Ejecutar monitoreo ahora | `POST /admin/monitoreo/ejecutar` | Corre las cinco etapas y muestra el resumen |

:::paso 7.11.4 Usar el monitoreo con los botones de demostración
Objetivo: Mostrar todo el ciclo (alerta, proceso, liberación y membresía) en minutos durante la exposición.
Acción: Crear en `AdminController` y `AdminService` las acciones de prueba y la vista `admin/monitoreo.html`.
Comando:
```
// service/AdminService.java (fragmento)
public void adelantarAlerta(Usuario admin, Integer id) {
    AlertaInactividad a = alertas.findById(id).filter(x -> "ENVIADA".equals(x.getEstado()))
            .orElseThrow(() -> new ReglaNegocioException("La alerta no existe o ya no está pendiente"));
    a.setFechaLimite(LocalDateTime.now());
    auditoria.registrar(admin, "ADELANTAR_ALERTA", "alerta_inactividad", id, "(prueba) Se venció el plazo de gracia");
}

public void adelantarEspera(Usuario admin, Integer id) {
    ProcesoLiberacion p = procesos.findById(id).filter(x -> LiberacionService.EN_ESPERA.equals(x.getEstado()))
            .orElseThrow(() -> new ReglaNegocioException("El proceso no está en espera final"));
    p.setFechaEspera(LocalDateTime.now().minusDays(p.getRegla().getDiasPeriodoEspera()));
    auditoria.registrar(admin, "ADELANTAR_ESPERA", "proceso_liberacion", id, "(prueba) Se terminó la espera final");
}
```
Explicación: Los botones no saltan las reglas: solo adelantan una fecha y luego hay que pulsar **Ejecutar monitoreo ahora**, que corre exactamente el mismo código que la tarea de cada hora. Cada uso queda en la auditoría con el texto «(prueba)». La tabla «Botones de demostración del administrador» resume las cinco acciones.
Evidencia:
![Monitoreo del administrador con alertas, procesos y botones de prueba](docs/informe/capturas/10-admin-monitoreo.png)
![Usuarios del administrador con Simular inactividad y Adelantar membresía](docs/informe/capturas/09-admin-usuarios.png)
Resultado esperado: La secuencia Simular inactividad → Adelantar plazo → Ejecutar → (confirmaciones) → Adelantar espera → Ejecutar termina con el proceso `LIBERADO`.
Error frecuente: «Ese usuario no tiene una regla de liberación activa».
Solución: Iniciar sesión como ese propietario y guardar su regla antes de simular.
Verificación: La consulta `SELECT id_proceso, estado, motivo FROM proceso_liberacion;` muestra el proceso `LIBERADO` (ver procedimiento 7.5.4).
:::

### 7.12 Mensajes póstumos y caja con llave compartida

**Objetivo del módulo:** que el propietario deje cartas o audios para sus herederos y guarde secretos que solo se abren cuando varios herederos juntan sus partes de la llave. **Archivos principales:** `service/MensajeService.java`, `service/CajaService.java`, `controller/MensajeController.java`, `templates/mensajes.html`, `static/js/llave.js` y el bloque de cajas de `templates/portal/inicio.html`.

:::paso 7.12.1 Guardar cartas y audios cifrados
Objetivo: Registrar hasta 10 mensajes póstumos por propietario, cifrados con AES, que se entregan al liberarse el legado.
Acción: Crear `MensajeService.crear` y las rutas `GET /mensajes`, `POST /mensajes` y `POST /mensajes/{id}/eliminar`.
Comando:
```
// service/MensajeService.java (fragmento)
public static final int MAXIMO = 10;
public static final int MAX_AUDIO = 900_000;
private static final Pattern AUDIO =
        Pattern.compile("^data:audio/(webm|ogg|mp4|mpeg)(;codecs=[a-z0-9.]+)?;base64,[A-Za-z0-9+/=]+$");

if (clase.equals("AUDIO")) {
    if (!AUDIO.matcher(c).matches() || c.length() > MAX_AUDIO) {
        throw new ReglaNegocioException("El audio no es válido o es demasiado largo (máximo un minuto y medio)");
    }
} else if (c.length() < 10 || c.length() > 5000) {
    throw new ReglaNegocioException("Escribe la carta (entre 10 y 5000 caracteres)");
}
// ...
m.setTipo(clase);
m.setContenidoCifrado(cifrado.cifrar(c));
```
Explicación: Una carta (`TEXTO`) tiene entre 10 y 5000 caracteres. Un audio (`AUDIO`) llega como *data URL* en base64 y la expresión regular acepta solo formatos de audio, con un máximo de 900 000 caracteres (unos 650 KB, más de un minuto y medio de voz). Ambos se cifran con AES-256-GCM (`util/Cifrado`). El mensaje puede ir para un heredero concreto o para todos.
Evidencia:
resultado: Así se guardan los datos cifrados en PostgreSQL (mismo formato enc: que usan los mensajes)
```resultado
> SELECT nombre, left(descripcion, 45) AS descripcion_guardada FROM activo_digital ORDER BY id_activo;
      nombre       |             descripcion_guardada              
-------------------+-----------------------------------------------
 Facebook personal | enc:smeTFxIquRyjnhjE:4FSVOr4lMmQqzKgdFNOtJQ==
 Gmail principal   | enc:tblLWc/lW3nMxeaI:etPFRPgjW4ydeQc2g+itHQ==
 Cuenta de ahorros | enc:IWi4J2f32KWz+h5u:my/hIGexr0XJRSd50Unf3w==
(3 filas)
```
Resultado esperado: El mensaje aparece en la lista y en la base solo se ve el texto `enc:...`.
Error frecuente: «Puedes guardar hasta 10 mensajes».
Solución: Eliminar un mensaje antiguo antes de crear otro.
Verificación: La auditoría registra `CREAR_MENSAJE` con el tipo (carta o audio) y el título.
:::

:::paso 7.12.2 Grabar el audio en el navegador y ampliar el tamaño del formulario
Objetivo: Grabar hasta 90 segundos de voz con el micrófono y enviarlos en el mismo formulario.
Acción:
1. En `mensajes.html`, grabar con `MediaRecorder` a 32 kbps y convertir el resultado a data URL.
2. Subir el límite de formularios de Tomcat a 3 MB en `application.properties`.
Comando:
```
// templates/mensajes.html (fragmento del script)
const MAXIMO = 90;
const flujo = await navigator.mediaDevices.getUserMedia({ audio: true });
const formato = ['audio/webm;codecs=opus', 'audio/ogg;codecs=opus', 'audio/mp4'].find(t => MediaRecorder.isTypeSupported(t)) || '';
const r = new MediaRecorder(flujo, { mimeType: formato || undefined, audioBitsPerSecond: 32000 });

# src/main/resources/application.properties
# Mensajes póstumos de audio (data URL en base64 de hasta ~900 000 caracteres)
server.tomcat.max-http-form-post-size=3MB
```
Explicación: Se elige el primer formato que soporte el navegador (Chrome y Edge graban `webm`, Safari `mp4`). Al llegar a 90 segundos la grabación se detiene sola. Tomcat rechaza por defecto los formularios de más de 2 MB; aunque el audio cabe, el límite se sube a 3 MB para dejar margen al resto de campos. El servidor sigue validando el tamaño con `MAX_AUDIO`.
Evidencia:
resultado: Límite de formularios configurado (búsqueda de solo lectura)
```resultado
> grep -n "max-http-form-post-size" src/main/resources/application.properties
61:server.tomcat.max-http-form-post-size=3MB
```
![Mensaje póstumo: selector Carta o Audio y botón Grabar (máximo 1 minuto y medio)](docs/capturas/7-12-grabar-audio.png)
Resultado esperado: Tras grabar se puede escuchar el audio antes de guardarlo y luego aparece en la lista con su reproductor.
Error frecuente: «Este navegador no permite grabar audio».
Solución: Abrir el sitio en `localhost` o con HTTPS y permitir el micrófono en el candado de la barra de direcciones.
Verificación: El audio guardado se reproduce desde **Mensajes** y la base guarda solo el texto cifrado.
:::

:::paso 7.12.3 Cerrar y abrir la caja con la llave repartida (Shamir)
Objetivo: Guardar un secreto que ni el servidor puede leer y que solo se abre cuando se juntan *k* de *N* partes de la llave.
Acción:
1. Crear `static/js/llave.js` con `cerrarCaja` y `abrirCaja`, usando Web Crypto y la librería `shamir-secret-sharing`.
2. Crear `POST /mensajes/cajas` (JSON) y `CajaService.crear`, que guarda solo el texto cifrado y la huella SHA-256 de cada parte.
3. En el portal del heredero, pedir las partes y llamar a `abrirCaja`.
Comando:
```
// static/js/llave.js (fragmento)
import { combine, split } from 'https://cdn.jsdelivr.net/npm/shamir-secret-sharing@0.0.4/+esm';

export async function cerrarCaja(secreto, total, minimo) {
  const llave = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, true, ['encrypt']);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const cifrado = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, llave, new TextEncoder().encode(secreto)));
  const bruta = new Uint8Array(await crypto.subtle.exportKey('raw', llave));
  const partes = await split(bruta, total, minimo);
  bruta.fill(0); // la llave completa no se guarda en ningún lado
  const generadas = [];
  for (const p of partes) generadas.push({ codigo: aCodigo(p), huella: await huella(p) });
  return { contenido: aBase64(cifrado), iv: aBase64(iv), partes: generadas };
}
```
Explicación: Todo ocurre en el navegador: se crea una llave AES-256 al azar, se cifra el secreto con AES-GCM y la llave se parte con el esquema de Shamir. El propietario entrega cada parte (un código `LS1-xxxxxx-...`) a un heredero distinto. El servidor valida que haya entre 2 y 10 partes, un mínimo entre 2 y el total, y huellas de 64 caracteres hexadecimales; nunca ve la llave. Al abrir, cada parte se compara con su huella para avisar cuál está mal escrita, y AES-GCM detecta cualquier alteración del contenido.
Evidencia:
resultado: Librerías que se cargan por CDN en los scripts del navegador (búsqueda de solo lectura)
```resultado
> grep -n "jsdelivr\|googleapis" src/main/resources/static/js/rostro.js src/main/resources/static/js/llave.js
src/main/resources/static/js/rostro.js:5:const LIBRERIA = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/vision_bundle.mjs`;
src/main/resources/static/js/rostro.js:6:const WASM = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/wasm`;
src/main/resources/static/js/rostro.js:7:const MODELO = 'https://storage.googleapis.com/mediapipe-models/face_detector/blaze_face_short_range/float16/1/blaze_face_short_range.tflite';
src/main/resources/static/js/llave.js:10:import { combine, split } from 'https://cdn.jsdelivr.net/npm/shamir-secret-sharing@0.0.4/+esm';
```
![Caja cerrada: partes de la llave generadas para cada heredero](docs/capturas/7-12-caja-partes.png)
![Portal del heredero: caja abierta al juntar las partes](docs/capturas/7-12-caja-abierta.png)
Resultado esperado: Con el mínimo de partes correctas el portal muestra el secreto; con menos, avisa «Faltan partes: se necesitan k distintas».
Error frecuente: «La parte 2 no corresponde a esta caja: revisa que esté bien escrita».
Solución: El código se copió incompleto o con un carácter cambiado; volver a copiarlo completo (los guiones y espacios se ignoran).
Verificación: En la tabla `caja_cifrada` solo hay texto en base64 y en `parte_llave` solo huellas, nunca las partes.
:::

### 7.13 Interfaz: vistas Thymeleaf y sistema de diseño

**Objetivo del módulo:** construir todas las pantallas con plantillas Thymeleaf que comparten un mismo esqueleto y un sistema de diseño propio sobre Bootstrap 5.3, adaptable al celular. **Archivos principales:** `templates/**`, `templates/fragments/layout.html`, `static/css/app.css`, `static/css/paginas/*.css`, `templates/landing.html` y `static/js/contrasena.js`.

:::paso 7.13.1 Crear los fragmentos comunes en layout.html
Objetivo: Escribir una sola vez la cabecera, el menú lateral, los mensajes y la barra de los portales.
Acción:
1. Crear `templates/fragments/layout.html` con los fragmentos `head(titulo)`, `sidebar(activo)`, `panelAzul(titulo, lema)`, `mensajes`, `avisos(ruta, texto)` y `barraPortal(titulo, salir)`.
2. En cada pantalla, reemplazar las partes repetidas con `th:replace`.
Comando:
```
<!-- templates/fragments/layout.html (fragmento) -->
<head th:fragment="head(titulo)">
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title th:text="${titulo} + ' · LegadoSeguro'">LegadoSeguro</title>
  <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css">
  <link rel="stylesheet" th:href="@{/css/app.css}">
  <link rel="stylesheet" th:href="@{/css/paginas/acceso.css}">
  ...
  <script th:src="@{/js/accesibilidad.js}"></script>
  <script th:src="@{/js/asistente.js}" defer></script>
  <script th:src="@{/js/contrasena.js}" defer></script>
  <script th:src="@{/js/push.js}" defer></script>
</head>

<!-- templates/dashboard.html (fragmento) -->
<head th:replace="~{fragments/layout :: head('Dashboard')}"></head>
<aside th:replace="~{fragments/layout :: sidebar('dashboard')}"></aside>
```
Explicación: El parámetro `activo` del menú marca la opción de la pantalla actual. `accesibilidad.js` se carga sin `defer` para aplicar el tema antes de dibujar la página y evitar el parpadeo; los demás scripts esperan a que el HTML termine de cargar. El menú lateral usa `sec:authorize` (Thymeleaf Extras Spring Security) para mostrar las opciones según el rol.
Evidencia:
resultado: Plantillas Thymeleaf del proyecto (extracto del listado)
```resultado
> ls src/main/resources/templates
activos
admin
comprobante.html
dashboard.html
error
fragments
herederos
historial.html
landing.html
login.html
mensajes.html
notificaciones.html
...
```
Resultado esperado: Todas las pantallas comparten la misma cabecera y menú; cambiar un fragmento cambia todas.
Error frecuente: `TemplateInputException: Error resolving fragment`.
Solución: Revisar la ruta y el nombre del fragmento (`~{fragments/layout :: sidebar('dashboard')}`) y que la cantidad de parámetros coincida.
Verificación: Abrir dos pantallas distintas y comprobar que el menú resalta la opción correcta en cada una.
:::

:::paso 7.13.2 Definir el sistema de diseño en app.css y los estilos por pantalla
Objetivo: Tener colores, tipografía y componentes comunes, y separar los estilos propios de cada pantalla.
Acción:
1. En `static/css/app.css`, declarar las variables de color en `:root` y sobrescribir las de Bootstrap (`--bs-primary`, `--bs-body-font-family`).
2. Crear `static/css/paginas/acceso.css`, `propietario.css`, `cuenta.css`, `portal.css` y `admin.css`.
3. Poner en el `<main>` (o contenedor) de cada pantalla la clase `.pg-<pantalla>` y escribir sus reglas bajo esa clase.
Comando:
```
/* static/css/app.css (fragmento) */
:root {
  --bs-primary: #1A4E8A;
  --bs-body-font-family: 'Inter', system-ui, sans-serif;
  --azul: #1A4E8A;
  --azul-oscuro: #0F2350;
  --dorado: #C9962C;
  --exito: #1E6B36;
  --advertencia: #D68A26;
  --error: #B23A3A;
  --bg-pagina: #F2F5FA;
  --bg-card: #FFFFFF;
}

/* static/css/paginas/propietario.css (fragmento) */
/* Estilos de las pantallas: propietario (cada regla va bajo la clase .pg-<pantalla>) */
.pg-activo-form .ventana,
.pg-heredero-form .ventana { max-width: 720px; margin: 0 auto; }

<!-- templates/dashboard.html -->
<main class="contenido pg-dashboard">
```
Explicación: Los colores institucionales (azul `#1A4E8A`, azul oscuro `#0F2350` y dorado `#C9962C`) viven en un solo lugar; los componentes usan las variables, así el tema oscuro solo redefine las variables. El prefijo `.pg-` evita que el estilo de una pantalla afecte a otra aunque usen el mismo nombre de clase. Los archivos se agrupan por tipo de usuario.
Evidencia:
resultado: Hojas de estilo por grupo de pantallas (listado de solo lectura)
```resultado
> ls src/main/resources/static/css/paginas
acceso.css
admin.css
cuenta.css
portal.css
propietario.css
```
![Pantalla de activos con el sistema de diseño aplicado](docs/informe/capturas/03-activos.png)
Resultado esperado: Todas las pantallas usan la tipografía Inter y los mismos colores, botones y tarjetas.
Error frecuente: Un cambio de estilo en una pantalla rompe otra.
Solución: Escribir la regla bajo su clase `.pg-<pantalla>` en lugar de usar el selector global.
Verificación: Buscar en `paginas/*.css` reglas sin prefijo `.pg-`; solo deben quedar las compartidas documentadas en el comentario de cada bloque.
:::

:::paso 7.13.3 Crear la portada pública y el diseño adaptable
Objetivo: Mostrar en `/` una portada para visitantes y que todas las pantallas se vean bien en el celular.
Acción:
1. En `LoginController`, mapear `GET /`: sin sesión muestra `landing.html` con los planes activos; con sesión redirige al panel del rol.
2. Agregar los puntos de quiebre de 640, 768 y 900 px en `app.css` y el botón hamburguesa en el menú lateral.
Comando:
```
// controller/LoginController.java (fragmento)
/** Portada pública (landing). Con sesión iniciada lleva directo al panel que corresponde al rol. */
@GetMapping("/")
public String inicio(Authentication auth, Model model) {
    if (!conSesion(auth)) {
        model.addAttribute("planes", planes.findAllByOrderByPrecioAsc().stream()
                .filter(p -> "ACTIVO".equals(p.getEstado())).toList());
        return "landing";
    }
    if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMINISTRADOR"))) {
        return "redirect:/admin";
    }
    // ...
}
```
Explicación: Los precios de la portada salen de la tabla `plan`, así un cambio del administrador se refleja sin tocar el HTML. En pantallas angostas el menú lateral se oculta tras el botón hamburguesa, el panel azul de las pantallas de acceso desaparece (`max-width: 900px`) y los títulos bajan de tamaño (`max-width: 640px`). La regla `@media print` oculta botones, asistente y accesibilidad al imprimir.
Evidencia:
![Portada pública de LegadoSeguro](docs/informe/capturas/00-landing.png)
resultado: Puntos de quiebre del diseño adaptable (búsqueda de solo lectura)
```resultado
> grep -n "@media" src/main/resources/static/css/app.css
73:@media (max-width: 640px) { :root { --fs-2xl: 1.625rem; --fs-3xl: 1.875rem; --fs-4xl: 2.125rem; } }
160:@media (max-width: 768px) {
175:@media (max-width: 640px) {
213:@media (max-width: 900px) { .panel-azul { display: none; } }
229:@media print { .no-imprimir { display: none !important; } body { background: #fff; } }
280:@media (max-width: 768px) { .contenido { padding-bottom: 150px; } }
281:@media print { .asistente, .accesibilidad { display: none !important; } }
```
![Dashboard en un celular con el menú hamburguesa](docs/capturas/7-13-dashboard-celular.png)
![Celular de 390 px: el menú lateral se oculta y solo queda el botón hamburguesa](docs/capturas/7-13-movil-menu-cerrado.png)
![Al tocar el botón hamburguesa se despliega el menú completo con los datos del usuario](docs/capturas/7-13-movil-menu-abierto.png)
Resultado esperado: Un visitante ve la portada; un propietario con sesión entra directo a su dashboard; en el celular no hay desplazamiento horizontal.
Error frecuente: Los botones flotantes tapan el final del contenido en el celular.
Solución: Mantener el `padding-bottom: 150px` de `.contenido` en pantallas de hasta 768 px.
Verificación: En DevTools, modo dispositivo de 375 o 390 px, recorrer dashboard, activos y portal sin barras horizontales; el menú lateral queda oculto y se abre y cierra con el botón hamburguesa (`.sidebar.abierto`).
:::

:::paso 7.13.4 Agregar el ojo para mostrar u ocultar la contraseña
Objetivo: Que el usuario pueda revisar lo que escribió en cualquier campo de contraseña.
Acción: Crear `static/js/contrasena.js`, que envuelve cada `input[type=password]` y agrega un botón con un ícono de ojo.
Comando:
```
// static/js/contrasena.js (fragmento)
boton.addEventListener('click', () => {
  campo.type = campo.type === 'password' ? 'text' : 'password';
  pintar();
  campo.focus();
});
// Al enviar el formulario la contraseña vuelve a ocultarse (el navegador no la guarda como texto visible)
if (campo.form) campo.form.addEventListener('submit', () => { campo.type = 'password'; pintar(); });
```
Explicación: Se aplica solo a todos los campos de contraseña de todas las pantallas (login, registro, recuperar, perfil) sin tocar sus plantillas. El botón cambia su `aria-label` y `aria-pressed` («Mostrar contraseña» / «Ocultar contraseña») para los lectores de pantalla. Antes de enviar, el campo vuelve a tipo `password`.
Evidencia:
![Inicio de sesión con el ojo junto al campo de contraseña](docs/informe/capturas/01-login.png)
Resultado esperado: Al pulsar el ojo la contraseña se ve; al pulsar otra vez o enviar, se oculta.
Error frecuente: Aparecen dos ojos en el mismo campo.
Solución: Marcar el campo con `data-con-ojo` la primera vez y salir si ya lo tiene, como hace `agregar`.
Verificación: En el login, escribir una contraseña, pulsar el ojo y comprobar el cambio de ícono.
:::

:::paso 7.13.5 Unificar el diseño de las tablas en todos los roles
Objetivo: Que las 14 tablas del sistema (administrador, propietario, heredero y validador) se lean igual y con orden: cada dato en su lugar, estados reconocibles de un vistazo y acciones en una sola fila.
Acción:
1. En `static/css/app.css`, reemplazar el estilo de `.tabla` por el diseño común: cabecera en una banda gris suave con esquinas redondeadas, celdas con margen interno, fila resaltada al pasar el mouse y números con cifras alineadas (`.num`).
2. Poner el dato principal arriba y el secundario debajo en gris (`<small>`, `.correo-chico`, `.tipo`, `.banco`): nombre y DNI, correo y rol, plan y tipo.
3. Separar fecha y hora: la fecha en la celda `.fecha` y la hora debajo en `<span class="hora">`.
4. Mostrar los estados como etiqueta de color con punto (`.etiqueta` con `ok`, `mal`, `alerta` o `info`; también `.estado-pago` e `.insignia`) en vez de texto plano, y quitar los guiones bajos (`EN_ESPERA` → `EN ESPERA`).
5. Agrupar las acciones de demostración en el menú desplegable **Pruebas** (`<details class="menu-pruebas">`) para que no se apilen botones en la fila, y poner la nota de ayuda de la tabla en una caja informativa (`.nota-tabla`).
6. Quitar de `admin.css` y `cuenta.css` los estilos antiguos de estado y las reglas que partían los correos a media palabra (`overflow-wrap: anywhere`).
Comando:
```
/* static/css/app.css (fragmento) */
.tabla th {
  text-align: left; font-size: var(--fs-kicker); text-transform: uppercase; letter-spacing: 0.05em; font-weight: 700;
  color: var(--tx-suave); background: var(--bg-suave); padding: 10px 12px; border-bottom: 0; vertical-align: bottom;
}
.tabla td { padding: 14px 12px; border-bottom: 1px solid var(--borde); vertical-align: middle; color: var(--tx); }
.tabla .hora { display: block; margin-top: 2px; font-size: var(--fs-help); color: var(--tx-suave); }
.etiqueta, .estado-pago, .insignia, .estado {
  display: inline-flex; align-items: center; gap: 6px; padding: 3px 10px 3px 8px; border-radius: 999px;
  font-size: var(--fs-kicker); font-weight: 700; ...
}
.etiqueta::before, .estado-pago::before, .tabla .insignia::before {
  content: ""; width: 6px; height: 6px; border-radius: 50%; background: currentColor;
}
```
```
<!-- templates/admin/usuarios.html (fragmento) -->
<td class="fecha" data-label="Registro"><span th:text="${#temporals.format(u.fechaRegistro, 'dd/MM/yyyy')}"></span>
  <span class="hora" th:text="${#temporals.format(u.fechaRegistro, 'HH:mm')} + (${u.ipRegistro} != null ? ' · IP ' + ${u.ipRegistro} : '')"></span></td>
<td data-label="Estado"><span class="etiqueta" th:classappend="${u.estado == 'ACTIVO'} ? 'ok' : 'mal'"
    th:text="${u.estado == 'ACTIVO'} ? 'Activo' : 'Inactivo'"></span></td>
<td class="botones-fila" data-label="">
  <details class="menu-pruebas" th:if="${u.rol.nombre == 'PROPIETARIO'}">
    <summary>Pruebas</summary>
    <div class="opciones"> ... Simular inactividad · Adelantar membresía ... </div>
  </details>
  ...
</td>
```
Explicación: Antes cada tabla tenía su propio estilo: celdas sin margen, estados en texto plano, el correo partido a media palabra, «IP —» cuando no había IP y los botones de prueba apilados, lo que hacía la lectura desordenada. Ahora todas comparten las mismas reglas de `app.css`, así un cambio de diseño se hace en un solo lugar. En el celular (hasta 640 px) cada fila sigue convirtiéndose en una tarjeta con el nombre del dato encima (`data-label`), el correo ocupa todo el ancho y la fila de acciones vacía se oculta. Los colores salen de las variables, así que el tema oscuro funciona sin reglas extra.
Evidencia:
![Usuarios del administrador con el diseño común: nombre y DNI, correo y rol, fecha con la hora debajo y estado como etiqueta](docs/informe/capturas/09-admin-usuarios.png)
![Menú «Pruebas» con Simular inactividad y Adelantar membresía, sin apilar botones en la fila](docs/capturas/7-13-tabla-menu-pruebas.png)
![Mis activos con la sensibilidad y el estado como etiquetas de color](docs/informe/capturas/03-activos.png)
Resultado esperado: Las tablas de administrador (panel, usuarios, monitoreo, fallecimientos, objeciones, planes y pagos, documentos, reclamos y auditoría), propietario (activos, historial de montos, suscripción e historial) y validador se ven con el mismo orden, y ninguna se sale de su tarjeta a 1280 px de ancho.
Error frecuente: El menú **Pruebas** se corta dentro de la tarjeta.
Solución: La tarjeta tiene `overflow-x: auto` para las tablas anchas; en la tabla de usuarios se le agrega la clase `sin-recorte` (`overflow: visible`) porque cabe completa.
Verificación: Recorrer las pantallas de cada rol en 1280 px, en 390 px (celular) y con el tema oscuro; ejecutar `.\mvnw.cmd test` (las 36 pruebas pasan, incluida la que abre todas las pantallas).
:::

### 7.14 Accesibilidad y asistente virtual

**Objetivo del módulo:** que cualquier persona pueda usar LegadoSeguro (tema, tamaño de letra, contraste y lectura en voz alta) y resolver sus dudas con una guía de preguntas frecuentes. **Archivos principales:** `static/js/accesibilidad.js`, `static/js/asistente.js`, `controller/AsistenteController.java`, `service/AsistenteService.java` y `resources/datos/guia-asistente.txt`.

:::paso 7.14.1 Crear el panel de accesibilidad
Objetivo: Ofrecer tema claro u oscuro, letra del 100 al 150 %, alto contraste y lectura en voz alta en todas las pantallas.
Acción: Crear `static/js/accesibilidad.js`, que dibuja un botón flotante con el panel y aplica las preferencias sobre `<html>`.
Comando:
```
// static/js/accesibilidad.js (fragmento)
const CLAVE = 'lg_accesibilidad';
const ESCALAS = [100, 115, 130, 150];

function aplicar() {
  raiz.setAttribute('data-tema', estado.tema);
  raiz.setAttribute('data-bs-theme', estado.tema === 'oscuro' ? 'dark' : 'light');
  raiz.setAttribute('data-contraste', estado.contrasteAlto ? 'alto' : 'normal');
  raiz.style.fontSize = estado.escala + '%';
  try { localStorage.setItem(CLAVE, JSON.stringify(estado)); } catch (e) { /* solo dura esta visita */ }
  pintar();
}
```
Explicación: La primera vez se respeta la preferencia del sistema operativo (`prefers-color-scheme` y `prefers-contrast`); luego se guarda en `localStorage`. `data-bs-theme` activa el modo oscuro de Bootstrap y `data-tema='oscuro'` el de `app.css`. La lectura usa `speechSynthesis` con una voz en español, lee el contenido de `<main>` por trozos de unos 200 caracteres (los navegadores cortan los textos largos) y el botón solo aparece si el navegador la soporta.
Evidencia:
![Panel de accesibilidad con tema oscuro y letra al 130 %](docs/capturas/7-14-accesibilidad.png)
Resultado esperado: Los cambios se aplican al instante y se mantienen al pasar a otra pantalla.
Error frecuente: Al recargar, la página parpadea en claro antes de pasar a oscuro.
Solución: Cargar `accesibilidad.js` en el `<head>` sin `defer`, como en el fragmento `head` (procedimiento 7.13.1).
Verificación: Activar el tema oscuro, cerrar el navegador, volver a abrir y comprobar que sigue oscuro.
:::

:::paso 7.14.2 Cargar la guía de 12 temas del asistente
Objetivo: Tener las preguntas frecuentes en la base para que el asistente las busque.
Acción:
1. Escribir `src/main/resources/datos/guia-asistente.txt`: cada tema empieza con `### `, la segunda línea empieza con `>>> ` y lleva las palabras clave, y luego va la respuesta.
2. En `DatosIniciales.cargarGuiaAsistente`, leer el archivo y guardar en `guia_legal` los temas que falten.
Comando:
```
# src/main/resources/datos/guia-asistente.txt (fragmento)
### ¿Qué pasa si dejo de entrar al sistema?
>>> inactividad dejo de entrar no entro alerta plazo de gracia proceso liberación regla desaparezco fallezco
Cuando pasan los días de inactividad que definiste en tu regla, te enviamos una alerta por correo y tienes un plazo de gracia para entrar. ...

// config/DatosIniciales.java (fragmento)
for (String bloque : texto.split("(?m)^### ")) {
    String[] lineas = bloque.strip().split("\\R", 3);
    if (lineas.length < 3) {
        continue;
    }
    // ... busca el tema por título; si no existe lo crea y, si el texto cambió, lo actualiza (procedimiento 7.15.1)
    guias.save(g);
}
```
Explicación: Tener la guía en un archivo de texto permite corregir una respuesta sin tocar Java. Los temas se buscan por su título: los que faltan se insertan y los que cambiaron en el archivo se actualizan, así reiniciar la aplicación no duplica nada. Las palabras clave incluyen sinónimos («desaparezco», «fallezco») para encontrar la respuesta aunque el usuario no use el término exacto.
Evidencia:
resultado: Temas de la guía del asistente (búsqueda de solo lectura)
```resultado
> grep -c "^### " src/main/resources/datos/guia-asistente.txt
12
```
Resultado esperado: El asistente muestra los 12 temas como sugerencias al abrirse.
Error frecuente: Un tema nuevo no aparece.
Solución: Revisar que el bloque tenga tres partes (título, línea `>>>` y respuesta) y reiniciar la aplicación.
Verificación: `GET /asistente/temas` devuelve los temas legales y los 12 temas del asistente.
:::

:::paso 7.14.3 Buscar la respuesta y mostrar el asistente virtual
Objetivo: Responder preguntas escritas con la mejor coincidencia de la guía y sugerir dos temas relacionados.
Acción:
1. Crear `AsistenteService.buscar`, que puntúa cada tema por las palabras que coinciden.
2. Crear `AsistenteController` con `GET /asistente/temas`, `GET /asistente/temas/{id}` y `GET /asistente/buscar?q=` (máximo 30 por minuto).
3. Crear `static/js/asistente.js`, que dibuja el botón flotante y el panel de conversación.
Comando:
```
// service/AsistenteService.java (fragmento)
/** Puntúa cada tema por las palabras que coinciden (título ×3, palabras clave ×2, contenido ×1). */
for (GuiaLegal g : guias.findAllByOrderByIdAsc()) {
    List<String> tema = palabras(g.getTema());
    List<String> clave = palabras(g.getPalabrasClave());
    List<String> contenido = palabras(g.getContenido());
    int valor = 0;
    for (String p : palabras) {
        valor += 3 * coincide(tema, p) + 2 * coincide(clave, p) + coincide(contenido, p);
    }
    if (valor > 0) {
        lista.add(new Puntaje(g, valor));
    }
}
```
Explicación: La pregunta se pasa a minúsculas, se le quitan las tildes (conservando la ñ) y se descartan las palabras comunes («como», «que», «puedo»). Dos palabras coinciden si son iguales o comparten una raíz de 5 letras («herederos» ~ «heredero»). Es una búsqueda local en la base: no guarda las preguntas ni usa servicios externos. El panel recuerda que es orientación general y no reemplaza a un abogado.
Evidencia:
resultado: Rutas públicas del asistente (búsqueda de solo lectura)
```resultado
> grep -n "Mapping" src/main/java/com/legadoseguro/controller/AsistenteController.java
10:@RequestMapping("/asistente")
21:    @GetMapping("/temas")
26:    @GetMapping("/temas/{id}")
31:    @GetMapping("/buscar")
```
![Asistente virtual respondiendo «¿qué pasa si dejo de entrar?»](docs/capturas/7-14-asistente-virtual.png)
Resultado esperado: La pregunta «qué pasa si fallezco» devuelve el tema «¿Qué pasa si dejo de entrar al sistema?» y dos temas relacionados.
Error frecuente: «Escribe tu pregunta (entre 3 y 300 caracteres)».
Solución: La pregunta es demasiado corta o larga; el campo del panel ya limita a 300 caracteres.
Verificación: Abrir `/asistente/buscar?q=selfie` en el navegador y comprobar que la respuesta es «¿Qué es la selfie del heredero y por qué se pide?».
:::

:::paso 7.14.4 Agregar el enlace «Saltar al contenido»
Objetivo: Que quien navega con teclado o lector de pantalla pueda pasar directo al contenido sin recorrer todo el menú lateral.
Acción:
1. En `static/js/accesibilidad.js`, crear la función `enlaceSaltar` y llamarla al inicio de `construir()`.
2. En `static/css/app.css`, ocultar el enlace fuera de la pantalla y mostrarlo solo cuando recibe el foco (`.saltar:focus`).
Comando:
```
// static/js/accesibilidad.js (fragmento)
function enlaceSaltar() {
  const principal = document.querySelector('main') || document.querySelector('.portal, .pg-landing');
  if (!principal || document.querySelector('.saltar')) return;
  if (!principal.id) principal.id = 'contenido-principal';
  principal.setAttribute('tabindex', '-1');
  const a = document.createElement('a');
  a.className = 'saltar';
  a.href = '#' + principal.id;
  a.textContent = 'Saltar al contenido';
  a.addEventListener('click', e => { e.preventDefault(); principal.focus(); principal.scrollIntoView(); });
  document.body.prepend(a);
}
```
Explicación: El enlace se crea con JavaScript, así aparece en todas las pantallas sin editar cada plantilla. Se inserta como primer elemento del `<body>`, por eso es lo primero que alcanza la tecla Tab. `tabindex="-1"` permite enviar el foco a `<main>` aunque no sea un control, y el lector de pantalla empieza a leer desde ahí. Es la técnica «saltar bloques» de las pautas WCAG 2.1 (criterio 2.4.1).
Evidencia:
resultado: Función del enlace y su llamada (búsqueda de solo lectura)
```resultado
> grep -n "enlaceSaltar" src/main/resources/static/js/accesibilidad.js
94:  function enlaceSaltar() {
108:    enlaceSaltar();
```
Resultado esperado: Al cargar cualquier pantalla y pulsar Tab una vez, aparece arriba a la izquierda el botón azul «Saltar al contenido».
Error frecuente: El enlace se ve siempre en la parte superior de la página.
Solución: Falta la regla `.saltar` de `app.css` (posición absoluta con `top: -60px`) o la hoja de estilos no se cargó.
Verificación: Pulsar Tab y luego Enter: el foco pasa al contenido principal y el siguiente Tab va al primer control de la pantalla, no al menú.
:::

### 7.15 Paridad con la versión web: planes, tarjeta, textos legales, comprobante PDF y correos

**Objetivo de la subsección:** igualar la versión Spring Boot con LegadoSeguro JS (la versión web hecha en Angular y Express) en los planes, la tarjeta de emergencia, los textos legales, el comprobante en PDF, los correos con formato de la marca y el detalle de pagos del administrador. **Archivos principales:** `config/DatosIniciales.java`, `controller/TarjetaController.java`, `templates/terminos.html`, `templates/privacidad.html`, `service/ComprobantePdfService.java`, `service/CorreoService.java`, `service/SuscripcionService.java`, `controller/AdminController.java` y `templates/admin/planes.html`.

:::paso 7.15.1 Igualar los planes y mantener la guía del asistente al día
Objetivo: Tener los mismos tres planes que la versión web (Básico gratis con 1 heredero, Premium S/ 9.90 con 2 y Familiar S/ 19.90 ilimitado) y que la guía del asistente siga al archivo de texto.
Acción:
1. Cambiar la semilla de planes en `DatosIniciales.java`.
2. Cambiar `cargarGuiaAsistente` para que actualice un tema existente si su texto o sus palabras clave cambiaron.
3. Actualizar en `resources/datos/guia-asistente.txt` las respuestas que hablan de los planes.
4. En una base que ya tiene planes, cambiarlos desde **Administración → Planes** (o con SQL), porque la semilla solo actúa con la tabla vacía.
Comando:
```
// config/DatosIniciales.java (fragmento)
if (planes.count() == 0) {
    planes.saveAll(List.of(plan("Básico", "FREE", "0.00", "Gratis. 1 heredero", 1),
            plan("Premium", "PREMIUM", "9.90", "Hasta 2 herederos", 2),
            plan("Familiar", "PREMIUM", "19.90", "Herederos ilimitados", null)));
}

// cargarGuiaAsistente (fragmento)
String contenido = lineas[2].strip();
String claves = lineas[1].replaceFirst("^>>> ", "").strip();
// Si el tema ya existe y el texto del archivo cambió, se actualiza (así la guía sigue al archivo)
GuiaLegal g = guias.findFirstByTema(lineas[0].strip()).orElseGet(() -> guia(lineas[0].strip(), contenido));
if (g.getId() != null && contenido.equals(g.getContenido()) && claves.equals(g.getPalabrasClave())) {
    continue;
}
g.setContenido(contenido);
g.setPalabrasClave(claves);
guias.save(g);

# resources/datos/guia-asistente.txt (fragmento)
El plan Básico es gratis e incluye 1 heredero; el Premium permite hasta 2 y el Familiar, herederos ilimitados.
```
Explicación: `limite_herederos` vacío significa sin límite, así el Familiar no necesita un número especial; `PlanService` ya aplica el límite que diga cada plan (procedimiento 7.10.1). La semilla de planes es idempotente (`planes.count() == 0`) y por eso no toca una base que ya tenía el Básico y el Premium anteriores: en ese caso el administrador edita el precio y el límite en **Administración → Planes** y crea el Familiar, o se hace una sola vez con `UPDATE plan ...` e `INSERT INTO plan ...`. La guía, en cambio, se compara tema por tema en cada arranque: si la respuesta del archivo cambió, se guarda el texto nuevo, de modo que el asistente nunca contradice a la pantalla **Suscripción**.
Evidencia:
resultado: Planes vigentes en PostgreSQL
```resultado
> SELECT nombre, precio, limite_herederos, estado FROM plan ORDER BY precio;
  nombre  | precio | limite_herederos | estado 
----------+--------+------------------+--------
 Básico   |   0.00 |                1 | ACTIVO
 Premium  |   9.90 |                2 | ACTIVO
 Familiar |  19.90 |                  | ACTIVO
(3 filas)
```
Resultado esperado: La pantalla **Suscripción** muestra los tres planes y el asistente responde a «¿qué incluye el plan Premium?» con los mismos precios y límites.
Error frecuente: Después de cambiar `DatosIniciales`, la base sigue mostrando el Premium a S/ 29.90 y solo dos planes.
Solución: La semilla no se vuelve a cargar en una base con datos; actualizar los planes desde **Administración → Planes** o con SQL.
Verificación: Con el plan Básico, intentar designar un segundo heredero muestra «Tu plan permite hasta 1 heredero».
:::

:::paso 7.15.2 Crear la tarjeta de emergencia imprimible con QR
Objetivo: Darle al propietario una hoja que pueda dejar con sus papeles y que diga a sus herederos qué hacer, con un QR al portal del heredero.
Acción:
1. Crear `controller/TarjetaController.java` con `GET /tarjeta`.
2. Crear `templates/tarjeta.html` con los pasos para el heredero, la lista de designados y el QR generado en el navegador con `qrcode-generator`.
3. Agregar el botón **Tarjeta de emergencia** en `templates/herederos/lista.html`.
4. Permitir `/tarjeta` solo al rol PROPIETARIO en `config/SecurityConfig.java`.
Comando:
```
// controller/TarjetaController.java (fragmento)
@GetMapping("/tarjeta")
public String tarjeta(Principal p, Model model) {
    Usuario u = actual.de(p);
    List<Beneficiario> lista = herederos.activosDe(u).stream()
            .sorted(Comparator.comparing(Beneficiario::getNombres, Comparator.nullsLast(String::compareToIgnoreCase)))
            .toList();
    String designados = lista.stream()
            .map(b -> b.getNombres() + " (" + b.getParentesco() + ")")
            .collect(Collectors.joining(", "));
    model.addAttribute("titular", u.getNombres() + " " + u.getApellidos());
    model.addAttribute("designados", designados);
    model.addAttribute("portal", urlBase + "/portal/ingreso");
    return "tarjeta";
}

<!-- templates/tarjeta.html (fragmento) -->
<img id="qrPortal" th:attr="data-url=${portal}" alt="Código QR que abre el portal del heredero" width="180" height="180">
<script src="https://cdn.jsdelivr.net/npm/qrcode-generator@1.4.4/qrcode.js"></script>
<script>
  var qr = qrcode(0, 'M');
  qr.addData(img.getAttribute('data-url'));
  qr.make();
  img.src = qr.createDataURL(6, 4);
</script>

// config/SecurityConfig.java (fragmento)
"/suscripcion/**", "/reportes/**", "/historial", "/tarjeta", "/api/propietario/**").hasRole(PROPIETARIO)
```
Explicación: La tarjeta no contiene datos sensibles: solo el nombre del titular y el nombre y parentesco de sus herederos activos. No da acceso a nada por sí sola, porque cada heredero entra con su correo y un código. La URL del portal se arma con `legadoseguro.url-base`, así el QR apunta al dominio publicado y no a `localhost`. El QR se dibuja en el navegador (sin enviar la URL a otro servicio) y el botón **Imprimir o guardar en PDF** usa `window.print()`; las partes con clase `no-imprimir` (menú y botones) no salen en el papel.
Evidencia:
![Tarjeta de emergencia imprimible con QR al portal del heredero](docs/capturas/7-15-tarjeta-emergencia.png)
Resultado esperado: Desde **Herederos → Tarjeta de emergencia** se ve la hoja con el nombre del titular, los cuatro pasos, los herederos designados y el QR.
Error frecuente: El QR no aparece y queda solo el texto alternativo.
Solución: El navegador no pudo descargar `qrcode-generator` desde el CDN (sin internet o bloqueado); revisar la conexión y recargar. Los pasos y la dirección del portal siguen escritos en la hoja.
Verificación: Escanear el QR con el celular y comprobar que abre `/portal/ingreso`; entrar a `/tarjeta` con una cuenta de administrador devuelve acceso denegado.
:::

:::paso 7.15.3 Publicar los términos y condiciones (Español / English) y la política de privacidad
Objetivo: Tener los textos legales que el usuario acepta al pagar y la política de privacidad exigida por la Ley N.° 29733 de Protección de Datos Personales.
Acción:
1. Reescribir `templates/terminos.html` con dos fragmentos, `terminosEs` y `terminosEn`, y un selector **Español / English**.
2. Crear `templates/privacidad.html` con los diez apartados de la política.
3. Agregar `GET /privacidad` en `controller/LoginController.java` y declararla pública en `SecurityConfig` junto a `/terminos`.
4. Enlazar ambas páginas en la portada (`landing.html`), el libro de reclamaciones y el pie del panel azul (`fragments/layout.html`).
5. En `templates/suscripcion.html`, agregar el desplegable **Leer los términos y condiciones** que reutiliza el fragmento en español.
Comando:
```
<!-- templates/terminos.html (fragmento) -->
<div class="idiomas" role="group" aria-label="Idioma del documento">
  <button type="button" class="activo" aria-pressed="true" data-idioma="es">Español</button>
  <button type="button" aria-pressed="false" data-idioma="en">English</button>
</div>
<div class="doc-legal" lang="es" data-doc="es" th:fragment="terminosEs"> ... </div>
<div class="doc-legal" lang="en" data-doc="en" hidden th:fragment="terminosEn"> ... </div>

// controller/LoginController.java (fragmento)
@GetMapping("/privacidad")
public String privacidad() {
    return "privacidad";
}

<!-- templates/suscripcion.html (fragmento) -->
<details class="leer-terminos">
  <summary>Leer los términos y condiciones</summary>
  <div class="caja-terminos" tabindex="0" role="region" aria-label="Texto de los términos y condiciones">
    <div th:replace="~{terminos :: terminosEs}"></div>
  </div>
  <a class="otra-version" th:href="@{/terminos}" target="_blank">Ver en la página de términos (Español / English)</a>
</details>
```
Explicación: Cada texto lleva su atributo `lang`, así el lector de pantalla y la lectura en voz alta usan la pronunciación correcta; el selector solo cambia el atributo `hidden` y `aria-pressed`. Con `th:fragment` el texto en español se escribe una sola vez y se reutiliza dentro de la ventana de compra, de modo que el usuario lee lo mismo que acepta. La política de privacidad explica qué datos se tratan, para qué, con quién se comparten (alojamiento, consulta de DNI, envío de correos y pagos con Niubiz), el consentimiento de la selfie, el plazo de conservación, cómo se protegen y cómo ejercer los derechos de acceso, rectificación, cancelación y oposición.
Evidencia:
resultado: Pantallas que enlazan la política de privacidad (búsqueda de solo lectura)
```resultado
> grep -rn 'th:href="@{/privacidad}"' src/main/resources/templates
src/main/resources/templates/fragments/layout.html:95
src/main/resources/templates/landing.html:141
src/main/resources/templates/reclamaciones-ok.html:20
src/main/resources/templates/reclamaciones.html:83
src/main/resources/templates/reclamaciones.html:90
src/main/resources/templates/terminos.html:72
```
![Términos y condiciones con selector Español / English](docs/capturas/7-15-terminos.png)
![Política de privacidad](docs/capturas/7-15-privacidad.png)
Resultado esperado: `/terminos` y `/privacidad` se abren sin iniciar sesión; el botón **English** muestra la versión en inglés y en **Suscripción** el desplegable muestra el texto completo antes de aceptar.
Error frecuente: `/privacidad` redirige al inicio de sesión.
Solución: Falta agregar `"/privacidad"` a la lista de rutas públicas (`permitAll`) de `SecurityConfig`.
Verificación: Abrir `/privacidad` en una ventana privada y pulsar el enlace **Privacidad** del pie en la pantalla de inicio de sesión.
:::

:::paso 7.15.4 Generar el comprobante en PDF con OpenPDF
Objetivo: Que la boleta o factura de demostración se descargue como un PDF con formato de ticket de 80 mm, igual que en la versión web.
Acción:
1. Agregar la dependencia `com.github.librepdf:openpdf:2.0.5` en `pom.xml`.
2. Crear `service/ComprobantePdfService.java`, que arma el ticket con una tabla y calcula subtotal e IGV.
3. Agregar `GET /suscripcion/comprobante/{id}/pdf` en `SuscripcionController`.
4. Agregar el botón **Descargar PDF** en `templates/comprobante.html`.
Comando:
```
<!-- pom.xml (fragmento) -->
<dependency>
    <groupId>com.github.librepdf</groupId>
    <artifactId>openpdf</artifactId>
    <version>2.0.5</version>
</dependency>

// service/ComprobantePdfService.java (fragmento)
private static final float ANCHO = 226.77f; // 80 mm
private static final BigDecimal FACTOR_IGV = new BigDecimal("1.18"); // el precio del plan ya incluye el IGV
// ...
if (!"COMPLETADO".equals(p.getEstado()) || p.getSerie() == null) {
    throw new ReglaNegocioException("Solo los pagos aprobados tienen comprobante");
}
BigDecimal subtotal = total.divide(FACTOR_IGV, 2, RoundingMode.HALF_UP);
BigDecimal igv = total.subtract(subtotal);
// ... el alto de la página se calcula sumando el alto de las filas de la tabla
Document doc = new Document(new Rectangle(ANCHO, alto + 2 * MARGEN + 12), MARGEN, MARGEN, MARGEN, MARGEN);

// controller/SuscripcionController.java (fragmento)
@GetMapping("/comprobante/{id}/pdf")
public ResponseEntity<byte[]> comprobantePdf(@PathVariable Integer id, Principal p) {
    Pago pago = suscripciones.pagoPropio(actual.de(p), id);
    ComprobantePdfService.Archivo pdf = comprobantesPdf.generar(pago.getId());
    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.nombre() + "\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf.contenido());
}
```
Explicación: OpenPDF es una biblioteca libre (LGPL/MPL) para crear PDF desde Java sin depender de un navegador. El ancho de 226.77 puntos equivale a 80 mm, el de un ticket de caja, y el alto se ajusta al contenido. Como el precio del plan ya incluye el IGV, el subtotal es el total entre 1.18 y el IGV es la diferencia. `pagoPropio` comprueba que el pago sea del usuario conectado, así nadie descarga el comprobante de otro cambiando el número en la URL. El archivo se llama como en la versión web: `Boleta_B001-00000001.pdf` o `Factura_F001-00000001.pdf`, y lleva la leyenda de documento de demostración.
Evidencia:
resultado: Comprobante descargado en PDF (texto extraído del archivo)
```resultado
> curl -OJ http://localhost:8086/suscripcion/comprobante/1/pdf
Content-Type: application/pdf
Content-Disposition: attachment; filename="Boleta_B001-00000001.pdf"
Tamaño de página: 226.77 x 328.5 puntos (80 mm de ancho)
LEGADOSEGURO | Proyecto académico UTP | R.U.C.: 20999999999 | BOLETA DE VENTA ELECTRÓNICA | B001-00000001
Cliente: PARDO ACOSTA KATHERYN | DNI: 70123456 | Pedido: 1001 | Tarjeta: VISA 411111******1111
1   SUSCRIPCIÓN PLAN PREMIUM (1 MES)   S/ 9.90 | SUB TOTAL 8.39 | IGV (18.00)% 1.51 | TOTAL S/ 9.90
DOCUMENTO DE DEMOSTRACIÓN | Ambiente de pruebas: no se cobró dinero real y este documento no tiene validez tributaria.
```
Resultado esperado: En la pantalla del comprobante, **Descargar PDF** baja `Boleta_B001-00000001.pdf` con los mismos datos que la vista.
Error frecuente: «Solo los pagos aprobados tienen comprobante».
Solución: El pago está `PENDIENTE`, `RECHAZADO` o `EXPIRADO`; solo los `COMPLETADO` tienen serie y número.
Verificación: Abrir el PDF y comprobar que SUB TOTAL más IGV suma el TOTAL (8.39 + 1.51 = 9.90).
:::

:::paso 7.15.5 Enviar correos HTML de la marca con el comprobante adjunto
Objetivo: Que los correos lleguen con el diseño de LegadoSeguro, conserven una versión en texto plano y que el correo de pago aprobado lleve la boleta o factura en PDF.
Acción:
1. En `service/CorreoService.java`, armar el mensaje con `MimeMessageHelper` (texto plano + HTML) y agregar una sobrecarga de `enviar` con nombre y contenido del adjunto.
2. En `service/NotificacionService.java`, agregar `aUsuario(..., nombreAdjunto, adjunto)`, que guarda la notificación y pasa el adjunto al correo.
3. En `SuscripcionService.aprobar`, generar el PDF y enviarlo adjunto en el aviso de pago aprobado.
Comando:
```
// service/CorreoService.java (fragmento)
public boolean enviar(String destino, String asunto, String cuerpo, String nombreAdjunto, byte[] adjunto) {
    JavaMailSender sender = mailSender.getIfAvailable();
    if (sender == null || destino == null || destino.toLowerCase().endsWith("@legadoseguro.pe")) {
        log.info("[correo no enviado: sin SMTP o cuenta de prueba] Para: {} | Asunto: {}{}", destino, asunto,
                adjunto != null ? " | Adjunto: " + nombreAdjunto : "");
        return sender != null;
    }
    envios.submit(() -> enviarAhora(sender, destino, asunto, cuerpo, nombreAdjunto, adjunto));
    return true;
}
// enviarAhora (fragmento)
MimeMessageHelper h = new MimeMessageHelper(m, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, "UTF-8");
h.setText(cuerpo == null ? "" : cuerpo, plantillaHtml(asunto, cuerpo));
if (adjunto != null && nombreAdjunto != null) {
    h.addAttachment(nombreAdjunto, new ByteArrayResource(adjunto),
            nombreAdjunto.toLowerCase().endsWith(".pdf") ? "application/pdf" : "application/octet-stream");
}

// service/SuscripcionService.java (fragmento de aprobar)
ComprobantePdfService.Archivo pdf = null;
try {
    pdf = comprobantesPdf.generar(p);
} catch (RuntimeException e) {
    // ... se registra en el log y el aviso sale sin adjunto
}
notificar.aUsuario(u, null, "Tu " + tipo + " " + comprobante(p) + " de LegadoSeguro", /* cuerpo */ ...,
        pdf != null ? pdf.nombre() : null, pdf != null ? pdf.contenido() : null);
```
Explicación: `setText(texto, html)` crea un mensaje con dos alternativas: los clientes de correo que no muestran HTML (o los lectores de pantalla configurados así) leen el texto plano. `plantillaHtml` escapa el texto, convierte los enlaces en botones de la marca y muestra los códigos de verificación en grande. El envío se hace en segundo plano (`envios.submit`) para no demorar la respuesta. Si el PDF fallara, el aviso de pago sale igual sin adjunto: el pago ya quedó aprobado y no se deshace. Las cuentas de demostración `@legadoseguro.pe` no tienen buzón, por eso esos correos se omiten y solo quedan en el log y en la bandeja interna; para probar el envío real hay que registrarse con un correo propio y configurar el SMTP en `.env` (procedimientos 7.8.2 y 8.3).
Evidencia:
![Correo de pago aprobado con el comprobante PDF adjunto](docs/capturas/7-8-correo-recibido.png)
Resultado esperado: Con un correo propio y SMTP configurado, al aprobar el pago llega «Tu boleta B001-... de LegadoSeguro» con el diseño de la marca y el archivo `Boleta_B001-....pdf` adjunto.
Error frecuente: El correo no llega y el log muestra «[correo no enviado: sin SMTP o cuenta de prueba]».
Solución: Faltan las variables SMTP en `.env` o el destino es una cuenta de demostración `@legadoseguro.pe`; usar un correo real y revisar la configuración del procedimiento 8.3.
Verificación: En el cliente de correo, abrir el adjunto y comprobar que es el mismo comprobante que se descarga desde **Suscripción**.
:::

:::paso 7.15.6 Mostrar el detalle de Niubiz y el PDF en Administración → Planes y pagos
Objetivo: Que el administrador vea la respuesta de Niubiz de cada pago (código, transacción y autorización) y descargue su comprobante.
Acción:
1. En `templates/admin/planes.html`, agregar a la tabla de pagos las columnas **Niubiz** y **Comprobante**.
2. En `controller/AdminController.java`, agregar `GET /admin/pagos/{id}/comprobante`, protegida por la regla `/admin/**` (solo ADMINISTRADOR).
Comando:
```
<!-- templates/admin/planes.html (fragmento) -->
<td data-label="Niubiz">
  <span th:if="${p.codigoAccion != null}" th:text="'Código ' + ${p.codigoAccion}" th:title="${p.descripcionAccion}"></span>
  <span class="correo-chico" th:if="${p.descripcionAccion != null}" th:text="${p.descripcionAccion}"></span>
  <span class="correo-chico" th:if="${p.idTransaccion != null}" th:text="'Transacción ' + ${p.idTransaccion}"></span>
  <span class="correo-chico" th:if="${p.codigoAutorizacion != null}" th:text="'Autorización ' + ${p.codigoAutorizacion}"></span>
</td>
<td data-label="Comprobante">
  <a th:if="${p.estado == 'COMPLETADO' and p.serie != null}" class="btn btn-sm btn-outline-secondary"
     th:href="@{/admin/pagos/{id}/comprobante(id=${p.id})}" title="Descargar comprobante (PDF)"
     th:text="${p.serie} + '-' + ${#numbers.formatInteger(p.numeroComprobante, 8)} + ' (PDF)'"></a>
</td>

// controller/AdminController.java (fragmento)
@GetMapping("/pagos/{id}/comprobante")
public ResponseEntity<byte[]> comprobantePago(@PathVariable Integer id) {
    ComprobantePdfService.Archivo pdf = comprobantesPdf.generar(id);
    return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.nombre() + "\"")
            .contentType(MediaType.APPLICATION_PDF)
            .body(pdf.contenido());
}
```
Explicación: Los datos de Niubiz ya se guardaban en `pago` al confirmar (procedimiento 8.2); ahora se muestran para atender reclamos de cobro sin entrar a la base. La tarjeta aparece enmascarada (`411111******1111`): LegadoSeguro nunca recibe el número completo. A diferencia de la ruta del propietario, el administrador puede descargar el comprobante de cualquier pago, por eso no se llama a `pagoPropio`. Los pagos rechazados o pendientes muestran «—» en la columna **Comprobante**.
Evidencia:
resultado: Tabla de pagos y descarga del comprobante como administrador
```resultado
> GET /admin/planes  (tabla de pagos)
Fecha y hora | Pedido | Usuario | Plan | Monto | Tarjeta | Estado | Niubiz | Comprobante
04/12/2026 11:26 | 1001 | propietario@legadoseguro.pe | Premium | S/ 9.90 | 411111******1111 | COMPLETADO | Código 000 Aprobado y completado con éxito (simulación) · Transacción SIM-0EB712E7 · Autorización 391575 | B001-00000001 (PDF)
> GET /admin/pagos/1/comprobante
HTTP 200 · Content-Type: application/pdf
```
Resultado esperado: Cada pago muestra el código de acción, la descripción, la transacción y la autorización, y el botón `B001-00000001 (PDF)` descarga el comprobante.
Error frecuente: «Solo los pagos aprobados tienen comprobante» al abrir la ruta a mano.
Solución: Ese pago no está `COMPLETADO`; la tabla solo muestra el botón en los pagos aprobados.
Verificación: Pasar el puntero sobre «Código 000» para ver la descripción completa y abrir la misma ruta con una cuenta de propietario: devuelve acceso denegado.
:::

## 8. Integraciones externas

Las integraciones son servicios de terceros que el sistema usa desde el servidor o desde el navegador. Las claves y tokens de cada uno viven solo en el archivo `.env` (que está en `.gitignore`) o en las variables de entorno del servidor; en este manual solo se nombran, nunca se muestran sus valores. Spring Boot lo lee con `spring.config.import=optional:file:.env[.properties]`. Si falta una variable, la función correspondiente queda desactivada o en modo demostración, pero el sistema arranca igual.

Tabla: Variables del .env por integración
| Integración | Variables | Sin ellas |
|---|---|---|
| Consulta DNI/RUC (apiperu.dev) | `DNI_PROVIDER`, `DNI_API_TOKEN` | Los nombres se escriben a mano |
| Niubiz (sandbox) | `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD`, `NIUBIZ_ENV` | El pago se simula |
| Comprobantes | `COMERCIO_RUC` | La boleta muestra «por definir» |
| Correo SMTP | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM` | El correo queda en el log |
| Correo por Brevo | `BREVO_API_KEY` (remitente: `SMTP_FROM`) | Se usa SMTP |
| Notificaciones push | `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | Sin push; bandeja y correo siguen |
| Enlace «sigo aquí» | `URL_BASE` | `http://localhost:8080` |
| Cifrado y sesión | `ENCRYPTION_KEY`, `JWT_SECRET` | Ver sección de seguridad |

:::paso 8.1 Consultar DNI y RUC con apiperu.dev
Objetivo: Rellenar los nombres desde RENIEC (por DNI) y la razón social desde SUNAT (por RUC).
Acción:
1. Crear la cuenta en apiperu.dev y copiar el token en `DNI_API_TOKEN`; poner `DNI_PROVIDER=apiperu`.
2. Crear `ConsultaPeruService` y `ConsultaController` (`GET /consulta/dni/{dni}` y `GET /consulta/ruc/{ruc}`).
3. Crear `static/js/consulta.js` y agregarlo a `registro.html`, `herederos/form.html` y `suscripcion.html`.
Comando:
```
// service/ConsultaPeruService.java (fragmento)
public Persona dni(String dni) {
    if (dni == null || !dni.matches("[0-9]{8}")) {
        throw new ErrorConsulta(400, "El DNI debe tener 8 dígitos");
    }
    JsonNode d = consultar(apiperu() ? "https://apiperu.dev/api/dni" : "https://api.apis.net.pe/v2/reniec/dni",
            "dni", dni, "DNI");
    // ... nombres y apellido_paterno + apellido_materno
}

// static/js/consulta.js (fragmento)
aviso.textContent = 'Buscando en RENIEC…';
const r = await fetch('/consulta/dni/' + dni);
const d = await r.json().catch(() => ({}));
if (!r.ok) { aviso.textContent = d.error || 'No se pudo consultar'; return; }
f.querySelector('[name=nombres]').value = d.nombres;
f.querySelector('[name=apellidos]').value = d.apellidos;
aviso.textContent = '✓ Datos de RENIEC';
```
Explicación: El token se envía como `Authorization: Bearer` desde el servidor con `HttpClient` de Java (8 segundos de espera máxima); el navegador nunca lo ve. Cada error lleva su código HTTP: 400 (formato), 404 (no existe), 502 (falla del proveedor) y 503 (sin configurar). Las rutas son públicas porque se usan en el registro, y están limitadas a 10 consultas por minuto con `LimitePorMinuto`. También se acepta el proveedor apis.net.pe.
Evidencia:
resultado: Rutas de consulta (búsqueda de solo lectura)
```resultado
> grep -n "Mapping" src/main/java/com/legadoseguro/controller/ConsultaController.java
14:@RequestMapping("/consulta")
25:    @GetMapping("/dni/{dni}")
35:    @GetMapping("/ruc/{ruc}")
```
![Registro: los nombres se rellenan desde RENIEC al buscar el DNI](docs/capturas/8-consulta-dni.png)
Resultado esperado: Al pulsar **Buscar** se rellenan nombres y apellidos; en la factura, la razón social con el estado y la condición del RUC.
Error frecuente: «La consulta de DNI no está configurada».
Solución: Falta `DNI_API_TOKEN` en el `.env`; agregarlo y reiniciar la aplicación.
Verificación: Un DNI inexistente responde «No se encontró ese DNI» y un RUC válido muestra, por ejemplo, «✓ ACTIVO · HABIDO».
:::

:::paso 8.2 Cobrar con Niubiz en el ambiente de pruebas (sandbox)
Objetivo: Cobrar el plan Premium con el formulario de Pago Web de Niubiz sin que la tarjeta pase por el servidor.
Acción:
1. Completar `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD` y `NIUBIZ_ENV=test` en el `.env`.
2. Crear `NiubizService` con `tokenSeguridad`, `crearSesion` y `autorizar`, y leer las direcciones y los códigos de acción de `datos/niubiz.json`.
3. En `suscripcion-pago.html`, cargar el `checkout.js` de Niubiz con la sesión; crear `NiubizController` (`POST /pago/niubiz/respuesta`).
Comando:
```
// service/NiubizService.java (fragmento)
/** Paso 4: autorización con el token que devolvió el formulario. Aprobado = código de acción "000". */
public Resultado autorizar(String tokenTransaccion, int numeroPedido, BigDecimal monto) throws Exception {
    String cuerpo = json.writeValueAsString(Map.of("captureType", "manual", "channel", "web", "countable", true,
            "order", Map.of("amount", monto, "currency", "PEN", "purchaseNumber", String.valueOf(numeroPedido),
                    "tokenId", tokenTransaccion)));
    HttpResponse<String> r = http.send(HttpRequest.newBuilder(
            URI.create(api + "/api.authorization/v3/authorization/ecommerce/" + merchantId))
            .header("Content-Type", "application/json").header("Authorization", tokenSeguridad())
            .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).timeout(Duration.ofSeconds(30)).build(),
            HttpResponse.BodyHandlers.ofString());
    // ... ACTION_CODE, tarjeta enmascarada, marca, id de transacción y monto autorizado
}

// service/SuscripcionService.java (fragmento de confirmarNiubiz)
if (!"PENDIENTE".equals(p.getEstado())) {
    return p;
}
p.setEstado("PROCESANDO");
pagos.saveAndFlush(p);
```
Explicación: (1) el servidor pide a Niubiz un token de seguridad con las credenciales del comercio; (2) crea una sesión de pago de 30 minutos para el monto del plan; (3) el navegador muestra el formulario de Niubiz y el cliente escribe la tarjeta de prueba; (4) Niubiz devuelve un `transactionToken` a `/pago/niubiz/respuesta`; (5) el servidor pide la autorización y activa el plan solo con el código `000` y si el monto autorizado coincide con el precio. La ruta de respuesta es pública y está exenta de CSRF porque la llama el formulario de Niubiz; el paso `PENDIENTE → PROCESANDO` evita procesar dos veces el mismo pedido. Los mensajes para el cliente salen de los códigos de acción de `niubiz.json`. Sin credenciales, la pantalla ofrece un pago simulado (aprobar o denegar) y el comprobante sigue siendo de demostración.
Evidencia:
resultado: Ambientes y códigos de acción de Niubiz (búsqueda de solo lectura)
```resultado
> grep -n '"api"\|"script"' src/main/resources/datos/niubiz.json
9:      "api": "https://apitestenv.vnforapps.com",
10:      "script": "https://static-content-qas.vnforapps.com/v2/js/checkout.js?qa=true"
13:      "api": "https://apiprod.vnforapps.com",
14:      "script": "https://static-content.vnforapps.com/v2/js/checkout.js"
> grep -c '"mensajeCliente"' src/main/resources/datos/niubiz.json
98
```
![Formulario de pago de Niubiz en ambiente de pruebas](docs/capturas/8-niubiz-formulario.png)
Resultado esperado: Con una tarjeta de prueba aprobada, el pago queda `COMPLETADO`, el plan Premium se activa y se emite la boleta de demostración; no se cobra dinero real.
Error frecuente: «No se pudo abrir el pago con Niubiz: Niubiz rechazó las credenciales (HTTP 401)».
Solución: Revisar las cuatro variables `NIUBIZ_*` del `.env` (credenciales de integración, no de producción) y reiniciar.
Verificación: ==Pendiente: prueba completa con las credenciales y tarjetas de prueba del sandbox de Niubiz; hasta entonces se verificó el flujo con el pago simulado.==
:::

:::paso 8.3 Configurar el correo SMTP y las claves VAPID
Objetivo: Activar el envío real de correos y las notificaciones push.
Acción:
1. Completar `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS` y `SMTP_FROM` (con Gmail, una contraseña de aplicación).
2. Generar un par de claves VAPID y completar `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` y `VAPID_SUBJECT` (un `mailto:`).
3. Reiniciar la aplicación.
Comando:
```
# .env (solo los nombres; los valores no se publican)
SMTP_HOST=...
SMTP_PORT=587
SMTP_USER=...
SMTP_PASS=...
SMTP_FROM=...
VAPID_PUBLIC_KEY=...
VAPID_PRIVATE_KEY=...
VAPID_SUBJECT=mailto:...
```
Explicación: `CorreoConfig` crea el `JavaMailSender` solo si `SMTP_HOST` tiene valor; el puerto 465 usa SSL y el 587 STARTTLS (procedimiento 7.8.2). `NotificacionPushService` firma los push con las claves VAPID (procedimiento 7.8.3); la clave pública se entrega al navegador en `/push/clave` y la privada nunca sale del servidor. Son las mismas variables de la versión web de LegadoSeguro, así un `.env` sirve para ambas.
Evidencia:
![Prueba de notificación recibida en el escritorio](docs/capturas/8-push-escritorio.png)
Resultado esperado: Los avisos llegan al correo real y **Enviar prueba** responde «Enviamos la prueba a 1 dispositivo.».
Error frecuente: Hotmail u Outlook rechazan el inicio de sesión SMTP.
Solución: Usar una cuenta de Gmail con verificación en dos pasos y una contraseña de aplicación. En Render, además, completar `BREVO_API_KEY` (procedimiento 7.8.6), porque su plan gratuito bloquea SMTP.
Verificación: En el log aparece «Correo enviado a ...» y no aparece «Notificaciones push desactivadas».
:::

:::paso 8.4 Cargar el detector de rostros (MediaPipe) y Shamir desde CDN
Objetivo: Usar en el navegador las librerías de detección de rostros y de reparto de la llave sin instalarlas en el servidor.
Acción:
1. En `rostro.js`, importar `@mediapipe/tasks-vision` 1.2.3 desde jsdelivr y el modelo `blaze_face_short_range` desde Google Storage.
2. En `llave.js`, importar `shamir-secret-sharing` 0.0.4 desde jsdelivr.
3. Cargar ambos archivos como módulos (`<script type="module">`).
Comando:
```
// static/js/rostro.js (fragmento)
const VERSION = '1.2.3';
const LIBRERIA = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/vision_bundle.mjs`;
const ESPERA_MS = 30000;

function cargar() {
  detector ??= import(LIBRERIA).then(async ({ FaceDetector, FilesetResolver }) => {
    const archivos = await FilesetResolver.forVisionTasks(WASM);
    return FaceDetector.createFromOptions(archivos, {
      baseOptions: { modelAssetPath: MODELO },
      runningMode: 'IMAGE',
      minDetectionConfidence: 0.6
    });
  });
  return detector;
}
```
Explicación: Las versiones quedan fijas en la dirección para que una actualización de la librería no cambie el comportamiento. El modelo se descarga una sola vez y se guarda en la variable `detector`; si falla, se limpia para reintentar. No requieren variables del `.env`, pero sí conexión a internet en el equipo del usuario. La detección exige una confianza mínima de 0,6.
Evidencia:
resultado: Direcciones de las librerías externas del navegador (búsqueda de solo lectura)
```resultado
> grep -n "jsdelivr\|googleapis" src/main/resources/static/js/rostro.js src/main/resources/static/js/llave.js
src/main/resources/static/js/rostro.js:5:const LIBRERIA = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/vision_bundle.mjs`;
src/main/resources/static/js/rostro.js:6:const WASM = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/wasm`;
src/main/resources/static/js/rostro.js:7:const MODELO = 'https://storage.googleapis.com/mediapipe-models/face_detector/blaze_face_short_range/float16/1/blaze_face_short_range.tflite';
src/main/resources/static/js/llave.js:10:import { combine, split } from 'https://cdn.jsdelivr.net/npm/shamir-secret-sharing@0.0.4/+esm';
```
Resultado esperado: En la pestaña **Red** de DevTools se ven las descargas de `vision_bundle.mjs`, los archivos `wasm` y el modelo `.tflite` al tomar la primera selfie.
Error frecuente: La consola muestra el error de bloqueo `ERR_BLOCKED_BY_CLIENT`.
Solución: Un bloqueador de anuncios impide la descarga; desactivarlo para el sitio.
Verificación: Tomar una selfie en el portal y ver el mensaje «✓ Rostro detectado y bien encuadrado».
:::

## 9. Dashboard y reportes

El dashboard es la primera pantalla del propietario después de iniciar sesión: resume el estado de su legado y le indica qué falta. Los reportes y la exportación a Excel se construyeron en el procedimiento 7.9.

:::paso 9.1 Calcular la salud del legado y los próximos pasos
Objetivo: Medir de 0 a 100 qué tan protegido está el legado y decir qué falta.
Acción: Crear `DashboardService.propietario`, que devuelve el record `Resumen`, y `DashboardController` con `GET /dashboard`.
Comando:
```
// service/DashboardService.java (fragmento)
List<Paso> pasos = new ArrayList<>();
pasos.add(new Paso(!misActivos.isEmpty(), "Registra tu primer activo digital", "/activos"));
pasos.add(new Paso(!misActivos.isEmpty() && sinHeredero == 0, sinHeredero > 0
        ? "Asigna herederos a " + sinHeredero + " activo(s)" : "Todos tus activos tienen heredero", "/activos"));
pasos.add(new Paso(!herederos.isEmpty(), "Designa a tus herederos", "/herederos"));
pasos.add(new Paso(!herederos.isEmpty() && pendientes == 0, ..., "/herederos"));
pasos.add(new Paso(regla.isPresent(), "Activa tu regla de liberación", "/reglas"));
int salud = (int) pasos.stream().filter(Paso::hecho).count() * 20;
var ingresos = actividad.findTop10ByUsuarioIdOrderByFechaDesc(u.getId()).stream()
        .filter(a -> "INICIO_SESION".equals(a.getTipoEvento())).toList();
Long diasAnterior = ingresos.size() >= 2
        ? ChronoUnit.DAYS.between(ingresos.get(1).getFecha(), LocalDateTime.now()) : null;
```
Explicación: Son cinco pasos de 20 puntos cada uno. `diasDesdeIngresoAnterior` usa el **penúltimo** inicio de sesión, porque el último es el que se acaba de hacer para ver el dashboard. El mismo servicio arma el `ResumenAdmin` del panel del administrador (usuarios, activos, procesos abiertos y liberados, reportes pendientes, objeciones abiertas, reclamos pendientes, suscripciones pagadas y total cobrado).
Evidencia:
![Dashboard del propietario con la salud del legado y los próximos pasos](docs/informe/capturas/02-dashboard.png)
Resultado esperado: Un propietario con todo completo ve 100 y el título «Tu legado está completo».
Error frecuente: La salud no llega a 100 aunque todo parece completo.
Solución: Revisar los próximos pasos pendientes: suele faltar un activo sin heredero o un heredero sin validar.
Verificación: Asignar heredero al último activo pendiente y recargar: la salud sube 20 puntos.
:::

:::paso 9.2 Dibujar el medidor, las cifras animadas y «Tu regla en acción»
Objetivo: Presentar el resumen de forma visual y fácil de leer.
Acción:
1. En `dashboard.html`, dibujar el medidor de salud con un círculo SVG cuyo `stroke-dashoffset` depende de la salud.
2. Mostrar las cuatro cifras, la tarjeta «Tu regla en acción» con la barra de días, la actividad reciente y la tarjeta de notificaciones.
3. Agregar el script que anima las cifras y convierte las fechas en «Hace X».
Comando:
```
<!-- templates/dashboard.html (fragmento) -->
<circle class="valor" cx="64" cy="64" r="54" stroke-dasharray="339.29"
        th:attr="stroke-dashoffset=${339.29 * (100 - r.salud) / 100}"/>

// templates/dashboard.html (fragmento del script)
const reducir = matchMedia('(prefers-reduced-motion: reduce)').matches;
// ...
const paso = ahora => {
  const t = Math.min((ahora - inicio) / 1000, 1);
  pintar(1 - Math.pow(1 - t, 3));
  if (t < 1) requestAnimationFrame(paso);
};
// ...
if (minutos < 1) texto = 'Hace un momento';
else if (minutos < 60) texto = `Hace ${minutos} min`;
else if (minutos < 1440) { const h = Math.floor(minutos / 60); texto = `Hace ${h} ${h === 1 ? 'hora' : 'horas'}`; }
else { const d = Math.floor(minutos / 1440); texto = `Hace ${d} ${d === 1 ? 'día' : 'días'}`; }
```
Explicación: 339,29 es la circunferencia del círculo (2π × 54): con salud 100 el desplazamiento es 0 y el círculo queda lleno. Las cifras suben desde 0 en un segundo con una curva que empieza rápido y termina suave; si el usuario pidió reducir el movimiento, no se animan. La barra de «Tu regla en acción» se pinta verde, naranja (desde 50 %) o roja (desde 80 %) según los días transcurridos frente al límite de la regla. La fecha exacta queda en el `title` de cada fila de actividad. La tarjeta de notificaciones es el fragmento `avisos` (procedimiento 7.8.4).
Evidencia:
![Tarjeta «Tu regla en acción» y actividad reciente con «Hace X»](docs/capturas/9-regla-en-accion.png)
Resultado esperado: Al entrar, las cifras y el medidor se llenan en un segundo y la actividad muestra «Hace 5 min», «Hace 2 horas», etc.
Error frecuente: La actividad muestra «NaN» o no cambia el texto.
Solución: El atributo `data-fecha` debe llevar la fecha ISO de la auditoría (`th:attr="data-fecha=${a.fecha}"`); si no se puede leer, el script deja la fecha original.
Verificación: Activar en el sistema operativo «Reducir movimiento» y comprobar que las cifras aparecen sin animación.
:::

:::paso 9.3 Comprobar el dashboard y los reportes con las pruebas automáticas
Objetivo: Confirmar que el dashboard, los reportes y el flujo completo funcionan juntos.
Acción: Revisar el resumen de las pruebas de `target/surefire-reports` (prueba de flujo completo, seguridad por rol y servicio de usuarios).
Comando:
```
.\mvnw.cmd test
```
Explicación: `FlujoCompletoTest` comprueba que cargan todas las pantallas del propietario (entre ellas `/dashboard`, `/reportes`, `/historial` y `/notificaciones`) y la descarga de `/reportes/excel`, las pantallas del administrador y las públicas; además recorre un proceso de liberación de punta a punta con `monitoreo.ejecutar()`, prueba la tarea programada (`monitoreo.programado()`) y que una objeción abierta impide liberar. `SeguridadTest` revisa el acceso por rol. El detalle de las pruebas está en la sección de pruebas del sistema.
Evidencia:
resultado: Resumen de las pruebas automáticas (target/surefire-reports)
```resultado
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 30.99 s -- in com.legadoseguro.FlujoCompletoTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.166 s -- in com.legadoseguro.LegadoSeguroApplicationTests
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 32.99 s -- in com.legadoseguro.config.SeguridadTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.916 s -- in com.legadoseguro.service.UsuarioServiceTest
```
Resultado esperado: 36 pruebas, sin fallos ni errores.
Error frecuente: `/reportes/excel` responde 500 en la prueba.
Solución: Revisar el `try-with-resources` de `excelPropietario` (procedimiento 7.9.3): el libro debe escribirse completo antes de devolver los bytes.
Verificación: Descargar `LegadoSeguro_mi_legado.xlsx` desde **Reportes** con la cuenta de demostración y comparar sus cifras con las del dashboard.
:::


## 10. Pruebas del sistema

LegadoSeguro se probó en tres niveles: **pruebas automáticas** con JUnit 5, Mockito y MockMvc (se ejecutan con Maven y no necesitan PostgreSQL), **pruebas de la API** con la colección de Postman (inicio de sesión, token JWT y respuestas 401 y 403) y **pruebas funcionales por rol** siguiendo el guion de demostración de `docs/INSTALACION.md`. Las pruebas automáticas se corren antes de generar el `.jar`: si una falla, `mvnw.cmd clean package` se detiene y no se despliega.

Tabla: Resumen de las pruebas automáticas
| Clase | Paquete | Tipo | Pruebas | Qué comprueba |
|---|---|---|---|---|
| `SeguridadTest` | `com.legadoseguro.config` | Integración (`@SpringBootTest` + MockMvc) | 17 | Login con BCrypt, JWT en cookie HttpOnly y en cabecera `Authorization: Bearer`, CSRF, permisos por rol, token alterado y logout |
| `FlujoCompletoTest` | `com.legadoseguro` | Integración (`@SpringBootTest` + MockMvc) | 6 | Todas las pantallas cargan por rol y el proceso de liberación funciona de punta a punta |
| `UsuarioServiceTest` | `com.legadoseguro.service` | Unitaria (Mockito) | 4 | Registro, verificación con código y cambio de estado de usuarios |
| `LegadoSeguroApplicationTests` | `com.legadoseguro` | Arranque (`@SpringBootTest`) | 1 | El contexto de Spring Boot levanta sin errores |
| **Total** | | | **28** | 0 fallos, 0 errores, 0 omitidas |

### 10.1 Pruebas automáticas (JUnit 5, Mockito y MockMvc)

:::paso 10.1.1 Ejecutar todas las pruebas con el Maven Wrapper
Objetivo: Comprobar en un solo paso que las 36 pruebas del proyecto pasan.
Acción: Abrir PowerShell en la raíz del repositorio y ejecutar el Maven Wrapper con la fase `test`.
Comando:
```powershell
.\mvnw.cmd test
```
Explicación: El wrapper (`mvnw.cmd`) descarga Maven 3.10 si no está y ejecuta las pruebas con el plugin Surefire. Cada clase deja su informe en `target/surefire-reports/` y el registro de la aplicación durante las pruebas en `target/pruebas.log`. Las pruebas con Spring (`FlujoCompletoTest`, `LegadoSeguroApplicationTests` y `config/SeguridadTest`) llevan `@ActiveProfiles("pruebas")`: ese perfil reemplaza al perfil por defecto `postgres` y usa la base H2 en memoria de `application.properties`, así que no necesitan PostgreSQL ni tocan los datos reales (procedimiento 10.1.2). `UsuarioServiceTest` usa Mockito y no arranca Spring.
Evidencia:
resultado: Resumen real de las pruebas
```resultado
> resumen de pruebas (target/surefire-reports)
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 30.99 s -- in com.legadoseguro.FlujoCompletoTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.166 s -- in com.legadoseguro.LegadoSeguroApplicationTests
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 32.99 s -- in com.legadoseguro.config.SeguridadTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.916 s -- in com.legadoseguro.service.UsuarioServiceTest
```
resultado: Resultado real de las pruebas y del empaquetado
```resultado
> .\mvnw.cmd clean package
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 54.41 s -- in com.legadoseguro.config.SeguridadTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 63.12 s -- in com.legadoseguro.FlujoCompletoTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.443 s -- in com.legadoseguro.LegadoSeguroApplicationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.175 s -- in com.legadoseguro.service.UsuarioServiceTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building jar: E:\UTP\CICLO 06\INTEGRADOR I\LegadoSeguroWebInt\target\legadoseguro-0.0.1-SNAPSHOT.jar
[INFO] BUILD SUCCESS
[INFO] Total time:  03:04 min
```
resultado: Resultado real después de las observaciones de la revisión (11/12/2026)
```resultado
> .\mvnw.cmd test
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 48.99 s -- in com.legadoseguro.FlujoCompletoTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.248 s -- in com.legadoseguro.LegadoSeguroApplicationTests
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 33.21 s -- in com.legadoseguro.config.SeguridadTest
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.909 s -- in com.legadoseguro.service.CorreoServiceTest
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.254 s -- in com.legadoseguro.service.UsuarioServiceTest
```
Resultado esperado: 36 pruebas ejecutadas (10 + 1 + 17 + 3 + 5), sin fallos, errores ni pruebas omitidas, y el mensaje `BUILD SUCCESS`. Las dos nuevas comprueban el aviso «Mejora tu plan» con el plan lleno y el rechazo de un DNI que ya tiene otra cuenta.
Error frecuente: `JAVA_HOME not found` o `'mvnw.cmd' no se reconoce`.
Solución: Definir `JAVA_HOME` con la ruta del JDK 21 (por ejemplo `C:\Program Files\Java\jdk-21`) y ejecutar el comando desde la raíz del repositorio, anteponiendo `.\`.
Verificación: Abrir `target/surefire-reports/` y comprobar que hay un archivo `.txt` por clase con `Failures: 0, Errors: 0`.
:::

:::paso 10.1.2 Aislar las pruebas de las claves y de los datos reales
Objetivo: Garantizar que las pruebas nunca llamen a RENIEC, Niubiz, el correo ni las notificaciones push reales, ni escriban en la base PostgreSQL.
Acción:
1. Revisar la configuración del plugin `maven-surefire-plugin` en `pom.xml`.
2. Anotar con `@ActiveProfiles("pruebas")` las clases `FlujoCompletoTest`, `LegadoSeguroApplicationTests` y `config/SeguridadTest`.
3. Después de `.\mvnw.cmd test`, buscar en `target/pruebas.log` el aviso de `AvisoBaseDatos`.
Comando:
```java
@org.springframework.test.context.ActiveProfiles("pruebas")
```
```xml
<!-- Las pruebas no leen el .env: nunca llaman a RENIEC, Niubiz, correo ni push reales -->
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration>
        <systemPropertyVariables>
            <spring.config.import>optional:file:sin-claves-en-pruebas.env[.properties]</spring.config.import>
            <logging.file.name>target/pruebas.log</logging.file.name>
        </systemPropertyVariables>
    </configuration>
</plugin>
```
Explicación: La aplicación normal importa el `.env` con `spring.config.import=optional:file:.env[.properties]`. Durante las pruebas esa propiedad se reemplaza por `sin-claves-en-pruebas.env`, un archivo que **no existe** (por eso es `optional:`): las pruebas arrancan sin `SMTP_HOST`, sin `NIUBIZ_*`, sin `DNI_API_TOKEN` y sin `VAPID_*`, y con los datos de demostración que crea `DatosIniciales`. Como la aplicación usa `postgres` por defecto, `@ActiveProfiles("pruebas")` es lo que mantiene las pruebas en la base H2 en memoria: el perfil `pruebas` no tiene archivo propio y toma los valores H2 de `application.properties`. Al terminar de arrancar, `AvisoBaseDatos` deja en el log el aviso de base en memoria.
Evidencia:
resultado: Aviso de base en memoria durante las pruebas (target/pruebas.log)
```resultado
> type target\pruebas.log
2026-12-04T09:29:44.344-05:00  WARN 4724 --- [LegadoSeguro] [main] com.legadoseguro.config.AvisoBaseDatos   : Base de datos EN MEMORIA (H2): lo que se registre se BORRA al reiniciar. Para guardar los datos arranca sin perfil o con --spring.profiles.active=postgres
```
Resultado esperado: Las pruebas pasan aunque el `.env` de la computadora tenga claves reales, ningún correo ni pago sale durante `mvnw.cmd test` y `target/pruebas.log` muestra `Base de datos EN MEMORIA (H2)`, nunca `Base de datos persistente`.
Error frecuente: Crear por error un archivo `sin-claves-en-pruebas.env` con claves reales en la raíz.
Solución: Borrar ese archivo: su ausencia es justamente lo que deja las pruebas sin claves.
Verificación: En `target/surefire-reports/TEST-*.xml` aparece la propiedad `spring.config.import` con el valor `optional:file:sin-claves-en-pruebas.env[.properties]`.
:::

:::paso 10.1.3 Pruebas de seguridad de las páginas web (SeguridadTest)
Objetivo: Verificar la autenticación sin sesiones de las páginas Thymeleaf (JWT en cookie HttpOnly).
Acción: Revisar los 8 casos de `src/test/java/com/legadoseguro/config/SeguridadTest.java` que trabajan con el formulario web.
Comando:
```java
@Test
void loginWeb_emiteElJwtEnUnaCookieHttpOnlyYNoCreaSesion() throws Exception {
    MvcResult r = mvc.perform(post("/login").with(csrf()).param("correo", PROPIETARIO).param("password", CLAVE))
            .andExpect(redirectedUrl("/dashboard"))
            .andExpect(cookie().httpOnly(TokenCookie.NOMBRE, true))
            .andReturn();
    assertNotNull(r.getResponse().getCookie(TokenCookie.NOMBRE));
    assertNull(r.getRequest().getSession(false), "No debe crearse una sesión en el servidor");
}
```
Explicación: `@SpringBootTest` levanta la aplicación completa y `@AutoConfigureMockMvc` permite hacer peticiones HTTP simuladas. La constante `CLAVE` es la contraseña de las cuentas de demostración (la misma de la propiedad `legadoseguro.demo.password`). Los casos son:

Tabla: Casos de SeguridadTest para las páginas web
| Prueba | Qué comprueba |
|---|---|
| `sinToken_elDashboardRedirigeAlLogin` | Sin token, `/dashboard` redirige a `/login` |
| `loginWeb_emiteElJwtEnUnaCookieHttpOnlyYNoCreaSesion` | El login deja el JWT en una cookie HttpOnly y no crea sesión en el servidor |
| `loginWeb_conContrasenaIncorrecta_esRechazado` | Con otra contraseña redirige a `/login?error` y no emite cookie |
| `loginWeb_delAdministrador_vaAlPanel` | El administrador entra a `/admin` |
| `propietarioConSuToken_veSuDashboardPeroNoLaAdministracion` | El propietario ve su dashboard; `/admin/usuarios` y `/portal` responden 403 |
| `administrador_entraALaAdministracion` | El administrador abre `/admin/usuarios` (200) |
| `logout_revocaElToken` | Tras cerrar sesión, la misma cookie ya no abre el dashboard |
| `formularioSinTokenCsrf_esRechazado` | Un `POST /registro` sin token CSRF responde 403 |

Evidencia:
No aplica.
Resultado esperado: Los 8 casos pasan dentro de los 17 de `SeguridadTest`.
Error frecuente: La prueba de logout falla si el token revocado no se guarda en la lista de revocados.
Solución: `JwtService` mantiene una caché (Guava) de identificadores revocados que el validador del token consulta en cada petición.
Verificación: Ejecutar solo esta clase (procedimiento 10.1.9) y revisar que `SeguridadTest` termine con `Failures: 0`.
:::

:::paso 10.1.4 Pruebas de seguridad de la API REST (SeguridadTest)
Objetivo: Verificar que la API acepta el JWT solo en la cabecera `Authorization: Bearer` y respeta los roles.
Acción: Revisar los 9 casos de `SeguridadTest` que llaman a `/api/...`.
Comando:
```java
@Test
void apiConTokenAlterado_devuelve401() throws Exception {
    String t = token(PROPIETARIO);
    String alterado = t.substring(0, t.length() - 3) + (t.endsWith("AAA") ? "BBB" : "AAA");
    mvc.perform(get("/api/propietario/activos").header("Authorization", "Bearer " + alterado))
            .andExpect(status().isUnauthorized());
}
```
Explicación: El método auxiliar `token(correo)` inicia sesión con `POST /api/auth/login` y extrae el JWT de la respuesta JSON. Los casos son:

Tabla: Casos de SeguridadTest para la API
| Prueba | Respuesta esperada |
|---|---|
| `sinToken_elPortalRedirigeAlIngresoConCodigo` | `/portal` sin token redirige a `/portal/ingreso` |
| `apiLogin_devuelveUnJwtConElRol` | 200 con `tipo = Bearer`, `rol = PROPIETARIO` y `token` no vacío |
| `apiLogin_conContrasenaIncorrecta_devuelve401` | 401 |
| `apiSinToken_devuelve401EnJson` | 401 con `{"estado": 401, ...}` en JSON |
| `apiConTokenDePropietario_listaSusActivos` | 200 con los 3 activos de demostración |
| `apiConTokenDePropietario_noEntraALaAdministracion` | 403 con `{"estado": 403, ...}` |
| `apiConTokenDeAdministrador_listaUsuariosYNoSeDesactivaASiMismo` | 200 al listar; 409 al intentar desactivarse a sí mismo |
| `apiConTokenAlterado_devuelve401` | 401: la firma HMAC-SHA256 ya no coincide |
| `apiNoAceptaElTokenEnCookie_soloEnLaCabecera` | 401: la API no lee la cookie de la web |

Evidencia:
No aplica.
Resultado esperado: Los 9 casos pasan; con los 8 del procedimiento anterior suman las 17 pruebas de la clase.
Error frecuente: `apiConTokenDePropietario_listaSusActivos` falla con un número distinto de 3.
Solución: La prueba depende de los datos de demostración: comprobar que `legadoseguro.demo.habilitado=true` en `application.properties` (las pruebas usan H2 vacía y los datos se crean al arrancar).
Verificación: `SeguridadTest` muestra `Tests run: 17, Failures: 0` en el resumen de Surefire.
:::

:::paso 10.1.5 Comprobar que todas las pantallas cargan por rol (FlujoCompletoTest)
Objetivo: Detectar errores de plantilla Thymeleaf (500) en cualquiera de las pantallas.
Acción: Revisar las tres pruebas de carga de `src/test/java/com/legadoseguro/FlujoCompletoTest.java`.
Comando:
```java
@Test
@WithUserDetails(PROPIETARIO)
void todasLasPantallasDelPropietarioCargan() throws Exception {
    for (String url : List.of("/dashboard", "/activos", "/activos/nuevo", "/activos/1/editar", "/activos/3/historial",
            "/herederos", "/herederos/nuevo", "/herederos/1/editar", "/herederos/1/documentos", "/reglas", "/procesos",
            "/mensajes", "/suscripcion", "/reportes", "/historial", "/notificaciones", "/perfil")) {
        mvc.perform(get(url)).andExpect(status().isOk());
    }
    mvc.perform(get("/reportes/excel")).andExpect(status().isOk());
}
```
Explicación: `@WithUserDetails` ejecuta la prueba como un usuario de demostración. `todasLasPantallasDelPropietarioCargan` recorre 17 pantallas y descarga el Excel de reportes (Apache POI); `todasLasPantallasDelAdministradorCargan` recorre las 9 pantallas de `/admin` y el Excel de auditoría; `pantallasPublicasCargan` abre `/login`, `/registro`, `/recuperar`, `/reclamaciones`, `/terminos`, `/portal/ingreso`, `/validador/ingreso` y `/sigo-aqui` sin sesión. `@DirtiesContext` reinicia el contexto después de cada prueba para que una no deje datos a la siguiente.
Evidencia:
No aplica.
Resultado esperado: Todas las pantallas responden 200.
Error frecuente: Una pantalla responde 500 por una expresión Thymeleaf no válida (por ejemplo un `<option>` sin `value` o el uso de `T()`; ver la sección 11).
Solución: Leer la causa en `target/pruebas.log`, corregir la plantilla y volver a ejecutar las pruebas.
Verificación: `FlujoCompletoTest` termina con `Tests run: 6, Failures: 0`.
:::

:::paso 10.1.6 Probar el proceso de liberación de punta a punta
Objetivo: Comprobar en una sola prueba el flujo central del negocio.
Acción: Revisar `procesoDeLiberacionDePuntaAPunta` en `FlujoCompletoTest`.
Comando:
```java
admin.simularInactividad(adminU, titular.getId());
AlertaInactividad alerta = alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ENVIADA").orElseThrow();
admin.adelantarAlerta(adminU, alerta.getId());
assertEquals(1, monitoreo.ejecutar().iniciados());
// ... la heredera valida DNI y selfie y confirma ...
admin.adelantarEspera(adminU, p.getId());
assertEquals(1, monitoreo.ejecutar().liberados());
assertEquals(LiberacionService.LIBERADO, procesos.findById(p.getId()).orElseThrow().getEstado());
```
Explicación: La prueba recorre los seis pasos: (1) se simula la inactividad y vence el plazo de la alerta «¿sigues ahí?»; (2) el monitoreo abre el proceso en `EN_CONFIRMACION`; (3) la heredera Rosa valida su DNI, toma la selfie y confirma, y el proceso pasa a `EN_ESPERA`; (4) termina la espera y el monitoreo lo pasa a `LIBERADO`; (5) la cuenta bancaria queda en `PENDIENTE_VALIDADOR`, se genera el paquete de orientación legal y, cuando el validador externo aprueba, la entrega pasa a `AUTORIZADA`; (6) la heredera ve la descripción descifrada («Cuenta sueldo») con su orientación legal.
Evidencia:
No aplica.
Resultado esperado: Todas las aserciones se cumplen.
Error frecuente: El proceso no se abre porque la alerta todavía no venció.
Solución: La prueba usa `adelantarAlerta` y `adelantarEspera`, los mismos métodos de los botones «Vencer plazo» y «Terminar espera» del panel de monitoreo, para no esperar días reales.
Verificación: La prueba aparece aprobada dentro de las 6 de `FlujoCompletoTest`.
:::

:::paso 10.1.7 Pruebas de regresión del monitoreo y de las objeciones
Objetivo: Evitar que vuelvan a aparecer dos errores del negocio ya corregidos.
Acción: Revisar `elMonitoreoProgramadoAbreElProcesoSinErrores` y `unaObjecionAbiertaImpideLiberar`.
Comando:
```java
/** Regresión: la tarea programada (cada hora) fallaba con LazyInitializationException por no abrir transacción. */
@Test
void elMonitoreoProgramadoAbreElProcesoSinErrores() {
    ...
    monitoreo.programado();
    assertTrue(procesos.existsByPropietarioIdAndFechaFinIsNull(titular.getId()), "La tarea programada debe abrir el proceso");
}
```
Explicación: La primera prueba llama al método `programado()` (el mismo que ejecuta `@Scheduled` cada hora) en lugar de `ejecutar()`, que es el que usa el botón del administrador; así reproduce el error real descrito en el procedimiento 11.1.1. La segunda prueba registra una objeción de la heredera Lucía («Hablé con mi madre ayer y está bien») y comprueba que el titular puede cancelar el proceso, que queda en `CANCELADO`.
Evidencia:
No aplica.
Resultado esperado: Las dos pruebas pasan.
Error frecuente: Si alguien quita el `TransactionTemplate` de `MonitoreoService.programado()`, la primera prueba falla con `LazyInitializationException`.
Solución: Mantener la transacción explícita (ver la sección 11).
Verificación: Resumen de Surefire con `FlujoCompletoTest` en 6 pruebas y 0 errores.
:::

:::paso 10.1.8 Pruebas unitarias del servicio de usuarios con Mockito
Objetivo: Probar las reglas del registro sin levantar Spring ni la base de datos.
Acción: Revisar `src/test/java/com/legadoseguro/service/UsuarioServiceTest.java`.
Comando:
```java
@Test
void registrar_guardaLaCuentaPendienteConLaContrasenaCifradaYEnviaElCodigo() {
    when(usuarioRepository.findByCorreoIgnoreCase("ana@correo.com")).thenReturn(Optional.empty());
    when(rolRepository.findByNombre("PROPIETARIO")).thenReturn(Optional.of(new Rol("PROPIETARIO", "x")));
    when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

    UsuarioResponse respuesta = service.registrar(solicitud());
    ...
    assertTrue(passwordEncoder.matches("ClaveSegura1", guardado.getPasswordHash()));
    assertEquals("PENDIENTE", respuesta.estado());
    verify(codigos).enviar(eq("REGISTRO"), eq("ana@correo.com"), any(), anyString());
}
```
Explicación: Los repositorios y servicios auxiliares son simulados (`@Mock`) y el `PasswordEncoder` es un `BCryptPasswordEncoder` real. Las cuatro pruebas comprueban que: (1) el registro guarda la cuenta en `PENDIENTE` con la contraseña cifrada y envía el código; (2) un correo ya registrado se rechaza sin guardar nada; (3) un código incorrecto no activa la cuenta; (4) el administrador no puede desactivarse a sí mismo.
Evidencia:
No aplica.
Resultado esperado: `UsuarioServiceTest` con 4 pruebas aprobadas en unos 3 segundos (es la clase más rápida porque no arranca Spring).
Error frecuente: Al agregar una dependencia nueva al constructor de `UsuarioService`, la prueba deja de compilar.
Solución: Agregar el nuevo parámetro en `preparar()` (un `@Mock` o `null` si la prueba no lo usa).
Verificación: El resumen de Surefire muestra `Tests run: 4, Failures: 0` para `UsuarioServiceTest`.
:::

:::paso 10.1.9 Ejecutar una sola clase de pruebas
Objetivo: Repetir rápido solo las pruebas relacionadas con un cambio.
Acción: Pasar el nombre de la clase con la opción `-Dtest` de Surefire.
Comando:
```powershell
.\mvnw.cmd test -Dtest=SeguridadTest
.\mvnw.cmd test -Dtest=FlujoCompletoTest#procesoDeLiberacionDePuntaAPunta
```
Explicación: La primera línea ejecuta las 17 pruebas de seguridad; la segunda, un solo método. `LegadoSeguroApplicationTests.contextLoads` es la prueba mínima: si el contexto de Spring no arranca (una propiedad mal escrita, un bean duplicado), falla antes que todas las demás.
Evidencia:
No aplica.
Resultado esperado: Solo se ejecutan las pruebas indicadas y terminan en `BUILD SUCCESS`.
Error frecuente: `No tests matching pattern` por escribir mal el nombre de la clase.
Solución: Usar el nombre simple de la clase, respetando mayúsculas.
Verificación: El resumen muestra únicamente la clase pedida.
:::

### 10.2 Pruebas de la API con Postman

La colección `docs/postman/LegadoSeguro.postman_collection.json` («LegadoSeguro API (JWT)») tiene cuatro carpetas: **1. Autenticación**, **2. Propietario (rol PROPIETARIO)**, **3. Administrador (rol ADMINISTRADOR)** y **4. Pruebas de seguridad**.

Tabla: Peticiones de la colección de Postman
| Carpeta | Petición | Resultado esperado |
|---|---|---|
| 1. Autenticación | Login propietario (guarda `{{token}}`) | 200 con el JWT |
| 1. Autenticación | Login administrador (guarda `{{tokenAdmin}}`) | 200 con el JWT |
| 1. Autenticación | Login con clave incorrecta (401) | 401 |
| 1. Autenticación | Quién soy (datos del token) | 200 con correo y rol |
| 2. Propietario | Dashboard, Mis activos, Registrar activo, Mis herederos, Mi regla de liberación, Mis procesos | 200 (201 al registrar) |
| 3. Administrador | Usuarios, Resumen de la plataforma, Auditoría, Activar o desactivar usuario 2 | 200 |
| 4. Pruebas de seguridad | Sin token (401) | 401 |
| 4. Pruebas de seguridad | Propietario intenta administrar (403) | 403 |
| 4. Pruebas de seguridad | Token alterado (401) | 401 |

:::paso 10.2.1 Importar la colección e iniciar sesión
Objetivo: Obtener un JWT para probar la API.
Acción: En Postman, pulsar **Import**, elegir `docs/postman/LegadoSeguro.postman_collection.json` y ejecutar «Login propietario» y «Login administrador» con la aplicación encendida en `http://localhost:8080`.
Comando:
```http
POST http://localhost:8080/api/auth/login
Content-Type: application/json

{"correo": "propietario@legadoseguro.pe", "password": "<valor de legadoseguro.demo.password>"}
```
Explicación: La respuesta trae `tipo` (`Bearer`), `rol` y `token`. Un script de la petición guarda el token en la variable `{{token}}` (o `{{tokenAdmin}}`), y las demás peticiones lo envían en la cabecera `Authorization: Bearer {{token}}`.
Evidencia:
resultado: Respuesta real del login de la API (el token se muestra recortado)
```resultado
> curl -X POST http://localhost:8084/api/auth/login -H "Content-Type: application/json" -d "{\"correo\":\"propietario@legadoseguro.pe\",\"password\":\"<clave de demostración>\"}"
{"token":"eyJhbGciOiJIUzI…","tipo":"Bearer","expiraEn":"2026-12-04T23:31:54.497670900Z","rol":"PROPIETARIO","usuario":{"id":2,"nombres":"Katheryn","apellidos":"Pardo Acosta","correo":"propietario@legadoseguro.pe","rol":"PROPIETARIO","estado":"ACTIVO","fechaRegistro":"2026-12-03T23:12:44.939181"}}
```
Resultado esperado: Respuesta 200 con el token y el rol `PROPIETARIO`.
Error frecuente: `Could not send request` / `ECONNREFUSED`.
Solución: Encender la aplicación (sección 13) y revisar que el puerto sea 8080.
Verificación: En la pestaña de variables de la colección, `token` tiene un valor que empieza con `eyJ`.
:::

:::paso 10.2.2 Comprobar las respuestas 401 y 403
Objetivo: Demostrar que la API rechaza peticiones sin token, con un rol sin permiso o con un token alterado.
Acción: Ejecutar las tres peticiones de la carpeta «4. Pruebas de seguridad» (o toda la carpeta con **Run**).
Comando:
```http
GET http://localhost:8080/api/admin/usuarios
Authorization: Bearer {{token}}
```
Explicación: La petición anterior usa el token del **propietario** contra una ruta de administrador: Spring Security responde 403 con un JSON que incluye `"estado": 403`. «Sin token» llama a `/api/propietario/activos` sin cabecera (401) y «Token alterado» cambia los últimos caracteres de la firma (401).
Evidencia:
resultado: Respuestas reales de seguridad de la API: sin token (401) y propietario en una ruta de administrador (403)
```resultado
> curl http://localhost:8084/api/propietario/activos
{"estado":401,"error":"No autenticado: envía un JWT válido en la cabecera Authorization: Bearer"}
HTTP 401
> curl http://localhost:8084/api/admin/usuarios -H "Authorization: Bearer <token del propietario>"
{"estado":403,"error":"No tienes permiso: tu rol no puede usar este recurso"}
HTTP 403
```
Resultado esperado: 401, 403 y 401, iguales a los de las pruebas automáticas del procedimiento 10.1.4.
Error frecuente: «Propietario intenta administrar» responde 401 en lugar de 403.
Solución: El token venció o no se guardó: volver a ejecutar «Login propietario».
Verificación: El *Collection Runner* muestra las tres pruebas en verde.
:::

:::paso 10.2.3 Probar la API en Swagger
Objetivo: Probar los mismos servicios sin instalar Postman.
Acción: Entrar como administrador, abrir `http://localhost:8080/swagger-ui.html`, pulsar **Authorize** y pegar el token.
Comando:
```text
http://localhost:8080/swagger-ui.html
```
Explicación: springdoc-openapi genera la documentación de los controladores de `controller/api`. El botón **Authorize** agrega la cabecera `Authorization: Bearer` a cada petición.
Evidencia:
![Swagger UI con el botón Authorize](docs/capturas/10-swagger-authorize.png)
Resultado esperado: Las peticiones protegidas responden 200 después de autorizar.
Error frecuente: Swagger responde 403 al abrirlo.
Solución: La documentación solo está disponible para el rol administrador: iniciar sesión con `admin@legadoseguro.pe` antes de abrirla.
Verificación: «Try it out» en un servicio del propietario devuelve 200 con el token del propietario.
:::

### 10.3 Pruebas funcionales por rol

Las pruebas funcionales se hicieron a mano, con la aplicación encendida con el perfil `postgres` y las cuentas de demostración, siguiendo la sección 8 de `docs/INSTALACION.md`.

:::paso 10.3.1 Recorrer el flujo completo de la demostración
Objetivo: Probar con los cuatro roles el proceso de liberación del legado.
Acción: Usar dos ventanas del navegador (una normal y una privada) y seguir la tabla.
Comando:
No aplica.
Explicación:

Tabla: Guion de la prueba funcional del flujo completo
| Paso | Rol | Acción | Resultado esperado |
|---|---|---|---|
| 1 | Administrador | Usuarios → «Simular inactividad» en el propietario | Se envía la alerta «¿sigues ahí?» |
| 2 | Administrador | Monitoreo → «Vencer plazo» de la alerta → «Ejecutar monitoreo ahora» | Se abre el proceso de liberación |
| 3 | Heredero | Portal del heredero con el correo real que el propietario le puso a Rosa (el código llega a ese correo), DNI `07889900`, selfie y confirmar | El proceso pasa a la espera final |
| 4 | Administrador | Monitoreo → «Terminar espera» → «Ejecutar monitoreo ahora» | El legado se libera |
| 5 | Validador | Entrar con `validador@legadoseguro.pe` y aprobar la cuenta bancaria | La entrega queda autorizada |
| 6 | Heredero | Volver al portal de Rosa | Ve la cuenta, sus indicaciones descifradas y el paquete de orientación legal |

Evidencia:
![Procesos de liberación](docs/informe/capturas/05-procesos.png)
![Portal del heredero](docs/informe/capturas/06-portal-heredero.png)
Resultado esperado: Los seis pasos se completan sin errores.
Error frecuente: El proceso no se abre en el paso 2.
Solución: Pulsar primero «Vencer plazo» y después «Ejecutar monitoreo ahora»; si la cuenta del propietario volvió a iniciar sesión, la alerta queda resuelta y hay que simular la inactividad otra vez.
Verificación: En **Administración → Monitoreo** el proceso aparece en estado `LIBERADO`.
:::

:::paso 10.3.2 Probar las funciones complementarias
Objetivo: Comprobar las funciones que se muestran en la sustentación además del flujo principal.
Acción: Revisar cada función de la tabla.
Comando:
No aplica.
Explicación:

Tabla: Otras funciones probadas
| Función | Dónde | Qué comprobar | Estado |
|---|---|---|---|
| Portada pública | `http://localhost:8080/` sin sesión | Cómo funciona, seguridad, planes y contacto; «Ingresar» lleva al login y el logo del login vuelve a la portada | Aprobado |
| Notificaciones y app | Dashboard (o Notificaciones / portal del heredero) | «Activar notificaciones» → aceptar el permiso → «Enviar prueba» | Aprobado |
| Mensaje póstumo en audio | Mensajes póstumos → Audio | Grabar (máx. 1:30), escucharlo y guardarlo cifrado | Aprobado |
| Caja con llave compartida | Mensajes póstumos → Caja con llave | El secreto se cifra en el navegador y la llave se reparte con Shamir (por ejemplo, 2 de 3) | Aprobado |
| Accesibilidad | Botón azul con la figura de persona | Tema oscuro, letra A+ / A−, alto contraste y «Escuchar esta pantalla» | Aprobado |
| Asistente virtual | Botón dorado con el globo de chat | Elegir un tema o escribir una pregunta (por ejemplo «herederos») | Aprobado |
| Ver contraseña | Cualquier campo de contraseña | El ojo muestra u oculta lo escrito | Aprobado |

Evidencia:
![Portada pública](docs/informe/capturas/00-landing.png)
Resultado esperado: Todas las funciones responden como indica la tabla.
Error frecuente: «Enviar prueba» no llega al dispositivo.
Solución: Revisar que las variables `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` y `VAPID_SUBJECT` estén en el `.env` y que el navegador haya aceptado el permiso; sin ellas la aplicación sigue funcionando, pero sin push.
Verificación: La notificación aparece en el sistema operativo y también en la bandeja **Notificaciones** de la aplicación.
:::

:::paso 10.3.3 Probar los permisos de cada rol desde el navegador
Objetivo: Confirmar que cada rol ve solo sus pantallas.
Acción: Iniciar sesión con cada cuenta e intentar abrir una dirección de otro rol.
Comando:
No aplica.
Explicación:

Tabla: Pruebas funcionales de permisos por rol
| Rol | Cuenta | Pantallas propias | Dirección ajena probada | Resultado |
|---|---|---|---|---|
| Propietario | `propietario@legadoseguro.pe` | Dashboard, Activos, Herederos, Reglas, Procesos, Mensajes, Suscripción, Reportes | `/admin/usuarios` | 403 (pantalla de acceso denegado) |
| Administrador | `admin@legadoseguro.pe` | Panel, Usuarios, Auditoría, Planes, Documentos, Fallecimientos, Objeciones, Reclamos, Monitoreo | `/portal` | 403 |
| Heredero | `lucia@legadoseguro.pe` / `rosa@legadoseguro.pe` (código) | Portal del heredero | `/dashboard` | Redirige al login |
| Validador | `validador@legadoseguro.pe` (código) | Portal del validador | `/admin` | Redirige al login |

Evidencia:
![Dashboard del propietario](docs/informe/capturas/02-dashboard.png)
![Panel del administrador](docs/informe/capturas/08-admin.png)
Resultado esperado: Ningún rol entra a pantallas de otro rol.
Error frecuente: Después de probar un rol, el siguiente entra con la cookie del anterior.
Solución: Cerrar sesión o usar una ventana privada por rol.
Verificación: Coincide con lo que comprueban automáticamente `propietarioConSuToken_veSuDashboardPeroNoLaAdministracion` y `sinToken_elPortalRedirigeAlIngresoConCodigo`.
:::

## 11. Registro de errores y soluciones

Durante el desarrollo se registraron los errores reales, su causa y cómo se resolvieron. Los más importantes se detallan después como procedimientos, para que no se repitan al reconstruir el proyecto.

Tabla: Errores encontrados y cómo se solucionaron
| # | Error | Causa | Solución | Resultado |
|---|---|---|---|---|
| 1 | `Unexpected error occurred in scheduled task` con `LazyInitializationException` en el monitoreo de cada hora | `programado()` llamaba a `ejecutar()` dentro de la misma clase (autoinvocación): el proxy de Spring no intervenía y `@Transactional` no abría la transacción | Transacción explícita con `TransactionTemplate` en `MonitoreoService.programado()` y prueba de regresión `elMonitoreoProgramadoAbreElProcesoSinErrores` | El monitoreo automático abre los procesos igual que el botón del administrador |
| 2 | Error de SQL en H2 y en PostgreSQL con `select distinct ... order by` | Con `distinct`, la columna del `order by` debe estar en la lista seleccionada | Consulta reescrita con `exists` (`ConfirmacionBeneficiarioRepository.procesosDe`) | La consulta funciona en las dos bases |
| 3 | Error de Thymeleaf en el formulario de reclamaciones | Las etiquetas `<option>` no tenían `value` y la plantilla no podía comparar la opción elegida | Se agregaron los `value` (`DNI`, `CE`, `PASAPORTE`) | `/reclamaciones` responde 200 |
| 4 | Expresión `T(...)` rechazada en una plantilla | Thymeleaf 3.1 ya no permite acceder a clases estáticas con `T()` | El controlador pasa el bean al modelo y la plantilla llama a su método | La pantalla carga |
| 5 | `NimbusJwtEncoder.withSecretKey` no compila | Ese método no existe para el codificador (solo para el decodificador) | `new NimbusJwtEncoder(new ImmutableSecret<>(clave))` | Se firman los JWT con HS256 |
| 6 | El registro enviaba el código de verificación dos veces | El controlador registraba la cuenta y luego pedía otro código para mostrarlo en pantalla | Método `UsuarioService.registrarConCodigo`, que registra una sola vez y devuelve el código enviado | Llega un solo código |
| 7 | La aplicación intentaba enviar correos sin servidor SMTP | `spring.mail.host` vacío igual activaba la configuración de correo | `CorreoConfig` crea el `JavaMailSender` solo si `SMTP_HOST` tiene valor (`@ConditionalOnExpression`) | Sin SMTP, los avisos quedan en la bandeja de la aplicación |
| 8 | Las claves del `.env` no funcionaban | Los valores estaban entre comillas y Spring las leía como parte del valor | Escribir los valores sin comillas | Se leen bien las variables |
| 9 | La primera variable del `.env` no se leía | PowerShell 5.1 guarda los archivos con BOM y el nombre de la primera clave quedaba con un carácter invisible | Los scripts escriben el `.env` con `New-Object Text.UTF8Encoding($false)` (UTF-8 sin BOM) | Se leen todas las variables |
| 10 | Todo el código en rojo en IntelliJ («Cannot resolve symbol 'springframework'») | IntelliJ 2024.1 no importa el Maven Wrapper 3.10 | *Maven home path* = **Bundled (Maven 3)** y *Reload All Maven Projects* | El proyecto compila en el IDE |
| 11 | «Correo o contraseña incorrectos» con una cuenta recién registrada | La aplicación arrancada desde IntelliJ sin perfil usaba H2 en memoria; al reiniciar se borraban las cuentas | Primero *Program arguments*: `--spring.profiles.active=postgres`; solución definitiva: `spring.profiles.default=postgres` y el aviso `AvisoBaseDatos` (11.2.3) | Las cuentas se guardan en PostgreSQL sin escribir argumentos |
| 12 | `Web server failed to start. Port 8080 was already in use` | Otra instancia de la aplicación seguía encendida | `Get-NetTCPConnection -LocalPort 8080` y `Stop-Process` | La aplicación arranca |
| 13 | El panel de accesibilidad no abría (`ReferenceError` en la consola) | En `accesibilidad.js` una variable se usaba antes de declararse | Declarar la variable antes de usarla | El panel abre y aplica los ajustes |
| 14 | Los mensajes del asistente se dibujaban fuera de lugar | La burbuja del asistente usaba la misma clase que el contenedor fijo | Clase propia `.burbuja.bot` en `app.css` | Los mensajes se ven dentro del chat |
| 15 | La tabla de usuarios del administrador se salía del ancho de la pantalla | Demasiadas columnas | Se combinaron columnas (datos de contacto y estado en una misma celda) | La tabla entra en el ancho de la pantalla |
| 16 | El código de 6 dígitos se mostraba en pantalla | `legadoseguro.demo.mostrar-codigos=true` (modo demostración) | `legadoseguro.demo.mostrar-codigos=false`: flujo real, el código llega solo al correo | Nunca aparece en pantalla; requiere SMTP configurado |
| 17 | «+ Designar heredero» abría el formulario con el plan lleno y el rechazo llegaba al guardar (observación 2.1) | `GET /herederos/nuevo` no revisaba el límite | `PlanService.limiteAlcanzado` y aviso «Mejora tu plan» con «Ver planes» (igual que en JS); se mantiene la validación del servicio | El aviso aparece antes de escribir datos |
| 18 | El DNI del heredero no era obligatorio en el servidor (observación 2.3) | Solo tenía `@Pattern`, que acepta un valor vacío | `@NotBlank` en `BeneficiarioForm` | El servidor rechaza el formulario sin DNI |
| 19 | Se podía registrar dos veces el mismo DNI (observaciones 2.4 y 2.5) | La unicidad solo se validaba en el servicio y no existía para el titular | `IndicesUnicos` crea `ux_beneficiario_dni_propietario` (parcial, activos) y `ux_usuario_dni`; `UsuarioService` rechaza un DNI de otra cuenta | Mensaje claro junto al campo DNI, aun con envíos simultáneos |
| 20 | El celular era opcional para el titular y obligatorio sin aviso para el heredero (observación 2.6) | Reglas distintas a las de JS | `@NotBlank` + `@Pattern(\d{9})` en registro, API, perfil y heredero | Misma regla en todas las pantallas |
| 21 | Los errores del formulario se veían recién al enviarlo (observación 2.7) | Solo había validación del servidor | `static/js/validacion.js` revisa cada campo al salir de él; el servidor sigue validando | Mensaje junto al campo sin perder lo escrito |
| 22 | Al cambiar el correo de un heredero no se avisaba que perdía la verificación (observación 2.8) | La regla existía solo en el servicio | Estado del correo y aviso «El nuevo correo debe verificarse nuevamente» al editar | El propietario sabe que el heredero vuelve a «Pendiente de validar» |
| 23 | Las tablas se leían desordenadas (correo partido a media palabra, estados en texto plano, «IP —», botones de prueba apilados) | Cada pantalla tenía su propio estilo de tabla | Diseño común de `.tabla` en `app.css`: cabecera en banda, fecha y hora separadas, estados como etiqueta y menú **Pruebas** (paso 7.13.5) | Las 14 tablas de los cuatro roles se leen igual, también en el celular y en tema oscuro |
| 24 | Al registrarse por segunda vez con el mismo correo o DNI (sin haber confirmado el código) salía «Whitelabel Error Page» 500 en Render | El registro pendiente se borraba, pero su fila de `codigo_verificacion` seguía apuntando a él (llave foránea) | `CodigoService.borrarDe(usuario)` borra primero los códigos del registro pendiente y luego la cuenta; prueba `registrarseOtraVezSinHaberConfirmadoElCodigoNoFalla` | El segundo intento reemplaza al primero y llega un código nuevo |
| 25 | Con las variables `SMTP_*` correctas en Render, el código de registro no llegaba | El plan gratuito de Render bloquea la salida a los puertos SMTP 25, 465 y 587 | Envío por la API web de Brevo (HTTPS) con `BREVO_API_KEY` (paso 7.8.6); SMTP queda para la laptop | Los códigos y avisos llegan también desde Render |
| 26 | Después de confirmar el código había que volver a escribir el correo y la contraseña | `/registro/verificar` redirigía a `/login?registrado` | Al confirmar el código se inicia la sesión con `SesionJwt.iniciar` y se entra directo al dashboard, como en JS (paso 7.3.1) | Registro más corto: datos → código → dashboard |
| 27 | En el formulario del heredero había dos campos de correo y «Enviar código» recargaba la página, perdiendo lo ya escrito | El código se enviaba con un formulario aparte (`formCodigo`) que necesitaba su propio campo de correo | Casilla «Avisar ahora al heredero y verificar su correo» como en JS; el código se envía con `fetch` a `POST /herederos/codigo` (respuesta JSON) y al editar no se revisa el cupo del plan (paso 7.4.4) | Un solo correo, sin recargas, y el heredero queda «Pendiente de validar» si no se marca la casilla |

### 11.1 Errores del backend

:::paso 11.1.1 Corregir el monitoreo programado (LazyInitializationException)
Objetivo: Que la tarea automática de cada hora abra los procesos sin fallar.
Acción: Inyectar un `TransactionTemplate` en `MonitoreoService` y ejecutar `ejecutar()` dentro de él.
Comando:
```java
public void programado() {
    // Se llama desde la misma clase: @Transactional no aplica, por eso se abre la transacción a mano
    Resumen r = transaccion.execute(estado -> ejecutar());
    log.info("Monitoreo programado: {}", r);
}

@Transactional
public Resumen ejecutar() { ... }
```
Explicación: Spring aplica `@Transactional` mediante un proxy que solo actúa cuando el método se llama **desde otra clase**. El botón «Ejecutar monitoreo ahora» llama a `ejecutar()` desde el controlador (con transacción) y por eso funcionaba; la tarea `@Scheduled` lo llamaba desde la misma clase (sin transacción) y fallaba al leer relaciones perezosas (`a.getUsuario()`). El error se descubrió en la primera revisión con `scripts/revisar-logs.ps1` (03/12/2026).
Evidencia:
resultado: Línea real del monitoreo programado ya corregido, en logs/legadoseguro.log
```resultado
> Select-String -Path logs\legadoseguro.log -Pattern "Monitoreo programado"
2026-12-04T10:32:34.442-05:00  INFO 2628 --- [LegadoSeguro] [scheduling-1] c.legadoseguro.service.MonitoreoService : Monitoreo programado: 1 usuario(s) revisados, 0 alerta(s), 0 proceso(s) iniciados, 0 liberado(s), 0 cambio(s) de membresía
```
Resultado esperado: Cada hora aparece en `logs/legadoseguro.log` la línea `Monitoreo programado: ...` sin errores.
Error frecuente: Poner `@Transactional` también en `programado()` creyendo que basta.
Solución: Funciona solo si el método se invoca a través del proxy; la forma clara y explícita es el `TransactionTemplate`.
Verificación: La prueba `FlujoCompletoTest.elMonitoreoProgramadoAbreElProcesoSinErrores` pasa (procedimiento 10.1.7).
:::

:::paso 11.1.2 Reescribir la consulta con distinct y order by usando exists
Objetivo: Listar los procesos de un heredero sin repetidos en H2 y en PostgreSQL.
Acción: Reemplazar el `select distinct` con unión por una subconsulta `exists` en `ConfirmacionBeneficiarioRepository`.
Comando:
```java
@Query("select p from ProcesoLiberacion p where p.estado <> 'CANCELADO' and exists (select 1 from ConfirmacionBeneficiario c where c.proceso = p and c.beneficiario.id in :ids) order by p.id desc")
List<ProcesoLiberacion> procesosDe(@Param("ids") Collection<Integer> idsBeneficiario);
```
Explicación: Con `distinct`, PostgreSQL exige que la expresión del `order by` aparezca en la lista del `select`; la consulta generada por Hibernate no la incluía. Con `exists` cada proceso sale una sola vez sin necesidad de `distinct`.
Evidencia:
No aplica.
Resultado esperado: El portal del heredero lista sus procesos sin repetidos.
Error frecuente: Probar solo en H2 y no detectar diferencias con PostgreSQL.
Solución: H2 se configura en modo PostgreSQL (`MODE=PostgreSQL`) y, además, se prueba el flujo con el perfil `postgres`.
Verificación: `/portal` carga tanto en las pruebas (H2) como con la aplicación en PostgreSQL.
:::

:::paso 11.1.3 Crear el codificador de JWT con ImmutableSecret
Objetivo: Firmar los tokens con una clave simétrica HS256.
Acción: Construir el `NimbusJwtEncoder` con un `ImmutableSecret` en `security/JwtService.java`.
Comando:
```java
SecretKey clave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
this.encoder = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(clave));
NimbusJwtDecoder d = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
```
Explicación: `NimbusJwtDecoder` sí tiene `withSecretKey`, pero `NimbusJwtEncoder` no: necesita una fuente de claves JWK. `ImmutableSecret` envuelve la clave secreta como esa fuente. La clave sale de la variable `JWT_SECRET` (mínimo 32 caracteres); si falta, se registra un aviso y se usa una clave solo para desarrollo.
Evidencia:
No aplica.
Resultado esperado: El proyecto compila y `/api/auth/login` devuelve un token.
Error frecuente: `cannot find symbol: method withSecretKey` al compilar.
Solución: Usar el constructor con `ImmutableSecret` como en el bloque anterior.
Verificación: La prueba `apiLogin_devuelveUnJwtConElRol` pasa.
:::

:::paso 11.1.4 Evitar el doble envío del código de registro
Objetivo: Que el usuario reciba un solo código al registrarse.
Acción: Usar `registrarConCodigo` en `LoginController`, que registra la cuenta una sola vez y devuelve el código.
Comando:
```java
/** Registro desde la web: devuelve el código enviado (para el modo demostración sin servidor de correo). */
public String registrarConCodigo(RegistroRequest request) {
    return crearPendiente(request).codigo();
}
```
Explicación: Antes, el controlador llamaba a `registrar()` (que enviaba un código) y luego pedía otro para mostrarlo en pantalla en modo demostración. Ahora `crearPendiente` devuelve el usuario y el código en un `record Alta`: la API usa el usuario y la web usa el código.
Evidencia:
No aplica.
Resultado esperado: Un solo código por registro.
Error frecuente: El usuario escribe el primer código y el sistema dice que es incorrecto (porque valía el segundo).
Solución: La corrección anterior.
Verificación: La prueba unitaria `registrar_guardaLaCuentaPendienteConLaContrasenaCifradaYEnviaElCodigo` verifica un solo `codigos.enviar(...)`.
:::

:::paso 11.1.5 Activar el correo solo si hay servidor SMTP
Objetivo: Que la aplicación funcione sin correo configurado.
Acción: Condicionar el bean `JavaMailSender` en `config/CorreoConfig.java`.
Comando:
```java
@Bean
@ConditionalOnExpression("'${SMTP_HOST:}' != ''")
JavaMailSender javaMailSender(@Value("${SMTP_HOST}") String host, @Value("${SMTP_PORT:587}") int puerto,
        @Value("${SMTP_USER:}") String usuario, @Value("${SMTP_PASS:}") String clave) { ... }
```
Explicación: Con `spring.mail.host` vacío, Spring Boot igual intentaba configurar el envío. Ahora el bean existe solo cuando `SMTP_HOST` tiene valor; si no, la aplicación arranca igual, pero no envía correos: los avisos quedan en la bandeja de notificaciones y los códigos de verificación no llegan (nunca se muestran en pantalla), así que para registrar cuentas hay que configurar SMTP.
Evidencia:
No aplica.
Resultado esperado: La aplicación arranca y funciona sin variables `SMTP_*`.
Error frecuente: `Mail server connection failed` en el log al registrar una cuenta.
Solución: Completar `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS` y `SMTP_FROM` en el `.env`, o dejarlas todas vacías.
Verificación: Las pruebas (que se ejecutan sin `.env`) pasan sin intentar enviar correos.
:::

### 11.2 Errores de configuración y del entorno

:::paso 11.2.1 Escribir el .env sin comillas y sin BOM
Objetivo: Que Spring Boot lea todas las variables del `.env`.
Acción: Escribir cada línea como `NOMBRE=valor`, sin comillas, y guardar el archivo en UTF-8 **sin BOM**.
Comando:
```powershell
[IO.File]::WriteAllLines($envArchivo, [string[]]$lineas, (New-Object Text.UTF8Encoding($false)))
```
Explicación: Spring importa el `.env` como un archivo `.properties`: las comillas pasan a formar parte del valor. Además, `Set-Content` y `Out-File` de PowerShell 5.1 agregan el BOM (bytes `EF BB BF`) al inicio, y la primera clave queda con un carácter invisible delante del nombre. Por eso `scripts/configurar-postgres.ps1` escribe el archivo con `UTF8Encoding($false)`.
Evidencia:
No aplica.
Resultado esperado: La aplicación se conecta a PostgreSQL con `DB_PASSWORD` y no muestra el aviso «Falta JWT_SECRET».
Error frecuente: `FATAL: password authentication failed for user "postgres"` aunque la contraseña sea correcta.
Solución: Quitar las comillas y volver a guardar el archivo sin BOM (en Notepad++ o VS Code: *UTF-8*, no *UTF-8 with BOM*).
Verificación: `/actuator/health` responde `{"status":"UP"}`.
:::

:::paso 11.2.2 Importar el proyecto en IntelliJ 2024.1 con Maven Bundled
Objetivo: Que IntelliJ resuelva las dependencias de Spring.
Acción: En **Settings → Build, Execution, Deployment → Build Tools → Maven → Maven home path**, elegir **Bundled (Maven 3)** y pulsar **Reload All Maven Projects**.
Comando:
No aplica.
Explicación: El wrapper del proyecto usa Maven 3.10, que IntelliJ 2024.1 no sabe importar; el Maven incluido en el IDE sí lee el `pom.xml`. Desde la consola, `mvnw.cmd` sigue funcionando igual.
Evidencia:
![IntelliJ: Maven home path en Bundled (Maven 3)](docs/capturas/3-intellij-maven-bundled.png)
Resultado esperado: Desaparecen las marcas rojas y el proyecto compila.
Error frecuente: «Cannot resolve symbol 'springframework'» en todas las clases.
Solución: El cambio de este procedimiento.
Verificación: Ejecutar `LegadoSeguroApplication` desde el IDE sin errores de compilación.
:::

:::paso 11.2.3 Hacer de PostgreSQL la base por defecto
Objetivo: Que las cuentas registradas no desaparezcan al reiniciar, aunque se arranque sin indicar perfil.
Acción:
1. En `application.properties`, agregar `spring.profiles.default=postgres` y dejar los valores de H2 solo para las pruebas.
2. Anotar las pruebas de Spring con `@ActiveProfiles("pruebas")` para que sigan en H2 en memoria (procedimiento 10.1.2).
3. Crear la clase `config/AvisoBaseDatos`, que al terminar de arrancar escribe en la consola qué base se usa.
Comando:
```properties
spring.profiles.default=postgres
```
```java
@EventListener(ApplicationReadyEvent.class)
public void avisar() {
    if (url.startsWith("jdbc:h2:mem")) {
        log.warn("Base de datos EN MEMORIA (H2): lo que se registre se BORRA al reiniciar. "
                + "Para guardar los datos arranca sin perfil o con --spring.profiles.active=postgres");
    } else {
        log.info("Base de datos persistente: {}", url.replaceAll("\\?.*$", ""));
    }
}
```
Explicación: Con la versión anterior, sin perfil, `application.properties` usaba H2 en memoria (`jdbc:h2:mem:legadoseguro`): todo lo registrado se perdía al detener la aplicación y, al volver a entrar, el login respondía «Correo o contraseña incorrectos». Al principio se resolvió escribiendo `--spring.profiles.active=postgres` en *Program arguments* de IntelliJ (en la edición Community no existe el campo *Active profiles*), pero bastaba olvidarlo en otra computadora para repetir el problema. La solución definitiva fue cambiar el perfil por defecto a `postgres`: ahora el ▶ de IntelliJ, `.\mvnw.cmd spring-boot:run` y `java -jar` usan PostgreSQL sin argumentos. `AvisoBaseDatos` deja a la vista la base usada; la expresión `replaceAll` quita los parámetros de la URL antes de escribirla.
Evidencia:
resultado: Arranque sin argumentos después del cambio (consola; captura en el procedimiento 3.2.5)
```resultado
> .\mvnw.cmd spring-boot:run
2026-12-04T09:31:56.569-05:00  INFO 20240 --- [LegadoSeguro] [           main] c.legadoseguro.LegadoSeguroApplication   : No active profile set, falling back to 1 default profile: "postgres"
2026-12-04T09:32:17.776-05:00  INFO 20240 --- [LegadoSeguro] [           main] com.legadoseguro.config.AvisoBaseDatos   : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
Resultado esperado: Sin escribir argumentos, el log de arranque muestra `falling back to 1 default profile: "postgres"` y `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.
Error frecuente: La consola muestra el WARN `Base de datos EN MEMORIA (H2)…` al ejecutar la aplicación normal.
Solución: La configuración de ejecución tiene otro perfil en *Program arguments* o en `SPRING_PROFILES_ACTIVE` (por ejemplo `pruebas`); borrarlo o escribir `--spring.profiles.active=postgres`, con los dos guiones.
Verificación: Registrar una cuenta, reiniciar la aplicación e iniciar sesión con ella.
:::

:::paso 11.2.4 Liberar el puerto 8080 ocupado
Objetivo: Arrancar la aplicación cuando otra instancia ya usa el puerto.
Acción: Buscar qué proceso escucha en el 8080 y detenerlo.
Comando:
```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object LocalPort, OwningProcess
Stop-Process -Id (Get-NetTCPConnection -LocalPort 8080 -State Listen).OwningProcess
```
Explicación: Pasa cuando la aplicación quedó encendida desde IntelliJ y se arranca otra vez desde la consola (o al revés). La primera línea muestra el identificador del proceso; la segunda lo detiene.
Evidencia:
No aplica.
Resultado esperado: La aplicación arranca en `http://localhost:8080`.
Error frecuente: `Web server failed to start. Port 8080 was already in use.`
Solución: Los comandos anteriores, o arrancar en otro puerto con `scripts\iniciar.ps1 -Puerto 8081`.
Verificación: `Get-NetTCPConnection -LocalPort 8080` muestra un solo proceso (`java`) después de arrancar.
:::

### 11.3 Errores de la interfaz

:::paso 11.3.1 Corregir las plantillas Thymeleaf (option sin value y T())
Objetivo: Que todas las plantillas carguen con Thymeleaf 3.1.
Acción: Agregar `value` a cada `<option>` y reemplazar las expresiones `T(...)` por un bean del modelo.
Comando:
```html
<option value="DNI">DNI</option>
<option value="CE">Carné de extranjería</option>
<option value="PASAPORTE">Pasaporte</option>
```
Explicación: En el formulario de reclamaciones, los `<option>` sin `value` provocaban un error al enlazar el campo del formulario. Thymeleaf 3.1 también bloquea `T(clase).metodo()` por seguridad: el controlador agrega el bean al modelo y la plantilla llama a su método (`${bean.metodo()}`).
Evidencia:
No aplica.
Resultado esperado: `/reclamaciones` y las demás pantallas responden 200.
Error frecuente: Página en blanco con error 500 y `TemplateProcessingException` en el log.
Solución: Leer la línea de la plantilla que indica la excepción y aplicar la corrección.
Verificación: Las pruebas de carga de pantallas de `FlujoCompletoTest` pasan.
:::

:::paso 11.3.2 Corregir el panel de accesibilidad, el asistente y la tabla de usuarios
Objetivo: Resolver tres errores visuales detectados al probar la interfaz.
Acción: Corregir `static/js/accesibilidad.js`, la clase de la burbuja en `static/css/app.css` y las columnas de `templates/admin/usuarios.html`.
Comando:
```css
.asistente .burbuja.yo { align-self: flex-end; background: #1A4E8A; color: #fff; border-bottom-right-radius: 3px; }
.asistente .burbuja.bot { align-self: flex-start; background: var(--bg-card); border: 1px solid var(--borde); border-bottom-left-radius: 3px; }
```
Explicación: (1) En `accesibilidad.js` una variable se usaba antes de su declaración (`ReferenceError`) y el panel no abría: se declaró al inicio. (2) La burbuja de respuesta del asistente compartía la clase del contenedor fijo del botón y heredaba su posición: se renombró a `.burbuja.bot`. (3) La tabla de usuarios del administrador tenía demasiadas columnas y se salía del ancho: se combinaron columnas.
Evidencia:
![Tabla de usuarios del administrador](docs/informe/capturas/09-admin-usuarios.png)
Resultado esperado: El panel de accesibilidad abre, los mensajes del asistente se ven dentro del chat y la tabla de usuarios entra en la pantalla.
Error frecuente: `Uncaught ReferenceError: Cannot access '...' before initialization` en la consola del navegador (F12).
Solución: Declarar las variables (`const`/`let`) antes de la primera línea que las usa.
Verificación: La consola del navegador no muestra errores al abrir el panel y el asistente.
:::

## 12. Despliegue

LegadoSeguro se despliega **fuera del IDE** como un `.jar` ejecutable de Spring Boot, con Tomcat embebido y PostgreSQL 17 en la misma computadora. No necesita nube ni dominio para la demostración. Como opción adicional, el repositorio trae un `Dockerfile` y un `render.yaml` para publicarlo en Render.

:::paso 12.1 Compilar y empaquetar el .jar
Objetivo: Generar el ejecutable de la aplicación.
Acción: Ejecutar el empaquetado desde la raíz del repositorio.
Comando:
```powershell
.\mvnw.cmd clean package
```
Explicación: `clean` borra la carpeta `target`, compila, ejecuta las 36 pruebas y, si todas pasan, genera `target\legadoseguro-0.0.1-SNAPSHOT.jar` con el plugin `spring-boot-maven-plugin` (incluye todas las dependencias y Tomcat).
Evidencia:
resultado: Versión de Maven y Java usadas
```resultado
> .\mvnw.cmd -v
Apache Maven 3.10.0 (c43a36b8d67be7e0805a411bc0898af1a51f5472)
Maven home: C:\Users\Katy\.m2\wrapper\dists\apache-maven-3.10.0\2aaba761688b1a6ea5a46e7e5f4d5406ed7a75ee8da95e5e3079863a23461c9b
Java version: 21.0.6, vendor: Oracle Corporation, runtime: C:\Program Files\Java\jdk-21
Default locale: es_PE, platform encoding: UTF-8, time zone: America/Lima
OS name: "windows 10", version: "10.0", arch: "amd64", family: "windows"
```
Resultado esperado: `BUILD SUCCESS` y el archivo `.jar` en `target`.
Error frecuente: El empaquetado se detiene con `There are test failures`.
Solución: Revisar `target/surefire-reports/` y `target/pruebas.log`, corregir y volver a empaquetar. No se debe saltar las pruebas para desplegar.
Verificación: `Get-ChildItem target\*.jar` muestra `legadoseguro-0.0.1-SNAPSHOT.jar`.
:::

:::paso 12.2 Ejecutar el .jar con el perfil postgres
Objetivo: Arrancar la aplicación sin IntelliJ.
Acción: Ejecutar el `.jar` con Java. Indicar el perfil es opcional: sin él se usa `postgres` igualmente.
Comando:
```powershell
java -jar target/legadoseguro-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres
```
Explicación: `--spring.profiles.active=postgres` sigue siendo válido y deja explícito el perfil, pero ya no es obligatorio: como `application.properties` declara `spring.profiles.default=postgres`, `java -jar target/legadoseguro-0.0.1-SNAPSHOT.jar` sin argumentos arranca igual con PostgreSQL. El perfil `postgres` activa `application-postgres.properties`, que se conecta con `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD` (por defecto `localhost`, `5432`, `legadoseguro` y `postgres`). Al arrancar, Hibernate crea o actualiza las 39 tablas (`ddl-auto=update`, nunca borra datos) y se cargan los datos semilla. Para otro puerto se agrega `--server.port=8081`.
Evidencia:
resultado: Arranque real del .jar (extracto)
```resultado
> java -jar target\legadoseguro-0.0.1-SNAPSHOT.jar --server.port=8084
2026-12-04T10:30:41.508-05:00  INFO 2628 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication : Starting LegadoSeguroApplication v0.0.1-SNAPSHOT using Java 21.0.6 with PID 2628
2026-12-04T10:30:41.550-05:00  INFO 2628 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication : No active profile set, falling back to 1 default profile: "postgres"
2026-12-04T10:31:34.164-05:00  INFO 2628 --- [LegadoSeguro] [main] o.s.boot.tomcat.TomcatWebServer : Tomcat started on port 8084 (http) with context path '/'
2026-12-04T10:31:34.288-05:00  INFO 2628 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication : Started LegadoSeguroApplication in 56.338 seconds (process running for 59.573)
2026-12-04T10:31:35.715-05:00  INFO 2628 --- [LegadoSeguro] [main] com.legadoseguro.config.AvisoBaseDatos : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
Resultado esperado: En la consola aparece `Tomcat started on port 8080`, `Started LegadoSeguroApplication` y `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`.
Error frecuente: `Connection to localhost:5432 refused`.
Solución: Iniciar el servicio `postgresql-x64-17` (sección 13) y revisar `DB_PASSWORD` en el `.env`.
Verificación: Abrir `http://localhost:8080/login`.
:::

:::paso 12.3 Arrancar con el script iniciar.ps1
Objetivo: Arrancar en un solo paso, comprobando los requisitos.
Acción: Ejecutar el script desde la raíz del repositorio.
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1
powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1 -Compilar -Puerto 8081
```
Explicación: El script (1) comprueba que `DB_PASSWORD` esté en el `.env` (si falta, pide ejecutar `configurar-postgres.ps1`); (2) inicia el servicio de PostgreSQL si está detenido; (3) busca el `.jar` en `target` y, si no existe o se pasa `-Compilar`, lo genera con `mvnw.cmd clean package` (con pruebas); (4) arranca `java -jar ... --spring.profiles.active=postgres --server.port=$Puerto`. `-Puerto` vale 8080 por defecto. El argumento de perfil del script es explícito pero ya no imprescindible, porque `postgres` es el perfil por defecto.
Evidencia:
resultado: Arranque real con iniciar.ps1 (extracto)
```resultado
> powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1 -Puerto 8085
Arrancando LegadoSeguro en http://localhost:8085 (Ctrl+C para detener)...
2026-12-04T10:33:08.435-05:00  INFO 19616 --- [LegadoSeguro] [main] c.legadoseguro.LegadoSeguroApplication : The following 1 profile is active: "postgres"
2026-12-04T10:33:18.798-05:00  INFO 19616 --- [LegadoSeguro] [main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 1263 ms. Found 38 JPA repository interfaces.
2026-12-04T10:34:01.673-05:00  INFO 19616 --- [LegadoSeguro] [main] o.s.boot.tomcat.TomcatWebServer : Tomcat started on port 8085 (http) with context path '/'
2026-12-04T10:34:02.875-05:00  INFO 19616 --- [LegadoSeguro] [main] com.legadoseguro.config.AvisoBaseDatos : Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro
```
Resultado esperado: El mensaje `Arrancando LegadoSeguro en http://localhost:8080 (Ctrl+C para detener)...` y la aplicación encendida.
Error frecuente: `Falta DB_PASSWORD en el .env. Ejecuta primero: scripts\configurar-postgres.ps1`.
Solución: Ejecutar `configurar-postgres.ps1` (procedimiento 15.3).
Verificación: Procedimiento 12.4.
:::

:::paso 12.4 Verificar la salud del servicio con Actuator
Objetivo: Confirmar que la aplicación y la base de datos responden.
Acción: Consultar el punto `/actuator/health`.
Comando:
```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```
Explicación: Spring Boot Actuator expone `health`, `info` y `metrics` (`management.endpoints.web.exposure.include=health,info,metrics`). `health` devuelve `UP` solo si la aplicación y la conexión a la base funcionan; los detalles se muestran solo a un usuario autorizado (`show-details=when-authorized`). También se puede abrir la dirección en el navegador.
Evidencia:
![Respuesta de /actuator/health](docs/capturas/12-actuator-health.png)
Resultado esperado: `{"status":"UP"}`.
Error frecuente: `{"status":"DOWN"}`.
Solución: La base no responde: revisar el servicio de PostgreSQL y las variables `DB_*`.
Verificación: `scripts\revisar-logs.ps1` muestra `Estado: UP` al inicio de su informe.
:::

:::paso 12.5 Preparar la imagen Docker en dos etapas
Objetivo: Tener la aplicación lista para un servicio en la nube con Docker.
Acción: Revisar el `Dockerfile` de la raíz.
Comando:
```dockerfile
FROM eclipse-temurin:21-jdk AS compilacion
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -B -DskipTests package && mv target/legadoseguro-*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home legadoseguro && mkdir -p logs && chown legadoseguro logs
USER legadoseguro
COPY --from=compilacion /app/app.jar app.jar
ENV TZ=America/Lima \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
```
Explicación: La **etapa 1** compila con el JDK 21 y el wrapper del proyecto (corrige los fines de línea CRLF de `mvnw`); las pruebas ya se corrieron en la laptop. La **etapa 2** usa solo el JRE 21, ejecuta con un usuario sin privilegios y fija la zona horaria de Lima. Las claves (`JWT_SECRET`, `ENCRYPTION_KEY`, `DB_*`...) se configuran en el servicio, nunca dentro de la imagen. La aplicación lee el puerto que asigna el servicio con `server.port=${PORT:8080}`. Docker no se instala en la laptop: Render construye la imagen a partir de este archivo.
Evidencia:
resultado: Construcción real de la imagen en Render (08/12/2026)
```resultado
Render > Deploys: Merge pull request #2 ... · Blueprint · 6m 55s · Live
> curl https://legadoseguro.onrender.com/actuator/health
{"groups":["liveness","readiness"],"status":"UP"}
```
Resultado esperado: El servicio construye la imagen y la aplicación responde en `/actuator/health`.
Error frecuente: `./mvnw: not found` o `/bin/sh^M: bad interpreter` al construir.
Solución: La línea `sed -i 's/\r$//' mvnw` ya corrige los fines de línea de Windows.
Verificación: El despliegue en Render terminó en estado **Live** con esta imagen (procedimiento 12.6).
:::

:::paso 12.6 Desplegar en Render con el blueprint render.yaml
Objetivo: Publicar la aplicación y su base PostgreSQL gestionada en un solo paso.
Acción: Subir el código a GitHub y en Render elegir **New → Blueprint** con el repositorio.
Comando:
```yaml
databases:
  - name: legadoseguro-bd
    plan: free
    databaseName: legadoseguro
    user: legadoseguro

services:
  - type: web
    name: legadoseguro
    runtime: docker
    dockerfilePath: ./Dockerfile
    healthCheckPath: /actuator/health
    envVars:
      - key: SPRING_PROFILES_ACTIVE
        value: postgres
      - key: DB_HOST
        fromDatabase: { name: legadoseguro-bd, property: host }
      - key: JWT_SECRET
        generateValue: true
      - key: ENCRYPTION_KEY
        generateValue: true
      - key: URL_BASE
        sync: false
```
Explicación: Render lee `render.yaml`, crea la base `legadoseguro-bd` y el servicio web con Docker, y llena `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y `DB_PASSWORD` desde la base. `JWT_SECRET` y `ENCRYPTION_KEY` las genera Render (son distintas de las de la laptop). Las marcadas con `sync: false` (`URL_BASE`, `DNI_*`, `SMTP_*`, `NIUBIZ_*`, `VAPID_*`, `COMERCIO_RUC`) se completan a mano en el panel. El PostgreSQL de la laptop no sirve para Render porque no está publicado en internet. Como la instalación de Render en GitHub solo la autoriza la dueña del repositorio, la conexión la aprobó la cuenta propietaria de `Ikonzoom/LegadoSeguro` (instalación limitada a ese repositorio). En el formulario del blueprint se llenaron `URL_BASE=https://legadoseguro.onrender.com`, `DNI_PROVIDER=apiperu`, `SMTP_PORT=587`, `NIUBIZ_ENV=test` y `VAPID_SUBJECT`; las demás se dejaron vacías (modo demostración). Como `legadoseguro.demo.password` está visible en GitHub, en Render se define `LEGADOSEGURO_DEMO_PASSWORD` con otra contraseña: Spring Boot la usa en lugar del valor del archivo. Las cuentas de demostración se crean una sola vez, en el primer arranque con la base vacía, con la contraseña configurada en ese momento.
Evidencia:
resultado: Comprobación real del servicio publicado en Render (08/12/2026)
```resultado
> curl https://legadoseguro.onrender.com/actuator/health
{"groups":["liveness","readiness"],"status":"UP"}
Render > Logs: DatosIniciales : Cuentas de demostración creadas: admin@legadoseguro.pe y propietario@legadoseguro.pe
Render > Deploys: Merge pull request #2 ... · Blueprint · 6m 55s · Live
```
Resultado esperado: La dirección `https://legadoseguro.onrender.com` con la aplicación y las 39 tablas creadas.
Error frecuente: En el plan gratuito el servicio se duerme sin visitas y la primera petición tarda 50 segundos o más; además, la base gratuita de Render vence a los 30 días.
Solución: Abrir la página unos minutos antes de la demostración, tener el `.jar` de la laptop como respaldo y respaldar la base de Render con `respaldo-bd.ps1 -Origen render` (procedimiento 16.1.5).
Verificación: El *Health Check* de Render (`/actuator/health`) en verde y el servicio en estado **Live**.
:::

## 13. Puesta en marcha

El orden de arranque es siempre el mismo: **PostgreSQL → `.env` → iniciar la aplicación → comprobar**.

:::paso 13.1 Encender PostgreSQL 17
Objetivo: Tener la base de datos disponible antes de la aplicación.
Acción: Verificar el servicio de Windows de PostgreSQL e iniciarlo si está detenido.
Comando:
```powershell
Get-Service -Name 'postgresql*'
Start-Service postgresql-x64-17
```
Explicación: El instalador de PostgreSQL 17 registra el servicio `postgresql-x64-17`. `scripts\iniciar.ps1` también lo inicia si lo encuentra detenido (puede requerir PowerShell como administrador).
Evidencia:
resultado: Versión del cliente de PostgreSQL
```resultado
> psql --version
psql (PostgreSQL) 17.9
```
Resultado esperado: El servicio en estado `Running`.
Error frecuente: `Start-Service : Service 'postgresql-x64-17' cannot be started due to the following error: Cannot open service`.
Solución: Abrir PowerShell como administrador o iniciarlo desde `services.msc`.
Verificación: `Get-Service postgresql*` muestra `Running`.
:::

:::paso 13.2 Revisar el archivo .env
Objetivo: Que la aplicación tenga sus claves antes de arrancar.
Acción: Comprobar que el `.env` de la raíz contiene al menos `DB_PASSWORD`, `JWT_SECRET` y `ENCRYPTION_KEY` (sin mostrar los valores).
Comando:
```powershell
Select-String -Path .env -Pattern '^(DB_PASSWORD|JWT_SECRET|ENCRYPTION_KEY)=' | ForEach-Object { ($_.Line -split '=')[0] }
```
Explicación: El comando lista solo los **nombres** de las variables presentes, sin imprimir sus valores. El `.env` está en `.gitignore`: nunca se sube a GitHub. `ENCRYPTION_KEY` no se debe cambiar después de guardar datos, porque los datos cifrados con AES-256-GCM dejarían de leerse.
Evidencia:
No aplica.
Resultado esperado: Se listan `DB_PASSWORD`, `JWT_SECRET` y `ENCRYPTION_KEY`.
Error frecuente: Falta `DB_PASSWORD`.
Solución: Ejecutar `scripts\configurar-postgres.ps1` (procedimiento 15.3).
Verificación: Al arrancar no aparecen los avisos «Falta JWT_SECRET» ni «Falta legadoseguro.cifrado.clave».
:::

:::paso 13.3 Iniciar la aplicación
Objetivo: Poner en marcha LegadoSeguro con PostgreSQL.
Acción: Ejecutar el script de arranque (procedimiento 12.3) o el `.jar` (procedimiento 12.2).
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\iniciar.ps1
```
Explicación: Con la base vacía y `legadoseguro.demo.habilitado=true`, la clase `DatosIniciales` crea las cuentas de demostración: el administrador, el propietario con 3 activos (descripciones cifradas), 2 herederas (Lucía y Rosa) y un validador externo. En el log aparece «Cuentas de demostración creadas: admin@legadoseguro.pe y propietario@legadoseguro.pe (clave: legadoseguro.demo.password)».
Evidencia:
resultado: Usuarios creados en PostgreSQL al primer arranque
```resultado
> SELECT id_usuario, correo, estado FROM usuario ORDER BY id_usuario;
 id_usuario |           correo            | estado 
------------+-----------------------------+--------
          1 | admin@legadoseguro.pe       | ACTIVO
          2 | propietario@legadoseguro.pe | ACTIVO
(2 filas)
```
resultado: Tablas creadas por Hibernate
```resultado
> SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
 tablas 
--------
     39
(1 fila)
```
Resultado esperado: La aplicación responde en `http://localhost:8080` y la base tiene 39 tablas.
Error frecuente: Las cuentas de demostración no se crean.
Solución: Solo se crean si la base está vacía y `legadoseguro.demo.habilitado=true`; en una instalación real se pone en `false` y el primer administrador se crea en la base.
Verificación: Procedimiento 13.4.
:::

:::paso 13.4 Comprobar con las cuentas de demostración
Objetivo: Verificar que cada rol entra a su pantalla.
Acción: Iniciar sesión con cada cuenta de la tabla.
Comando:
No aplica.
Explicación: La contraseña de las cuentas de administrador y propietario es el valor de la propiedad `legadoseguro.demo.password` de `src/main/resources/application.properties` (no se reproduce en este manual). Las herederas y el validador no tienen contraseña: entran con un código de 6 dígitos que llega **solo por correo**. Las cuentas `@legadoseguro.pe` no tienen buzón: para la demostración, el propietario cambia el correo de la heredera y del validador por correos reales (Mis herederos → Editar; Reglas → validador externo).

Tabla: Cuentas de demostración
| Rol | Correo | Cómo entra | Pantalla de llegada |
|---|---|---|---|
| Administrador | `admin@legadoseguro.pe` | `/login` con la contraseña de `legadoseguro.demo.password` | Panel de administración |
| Propietario | `propietario@legadoseguro.pe` | `/login` con la contraseña de `legadoseguro.demo.password` | Dashboard con 3 activos y 2 herederos |
| Heredera | `lucia@legadoseguro.pe` | `/portal/ingreso` con el código que llega al correo (poner antes un correo real) | Portal del heredero |
| Heredera | `rosa@legadoseguro.pe` (DNI `07889900`) | `/portal/ingreso` con el código que llega al correo (poner antes un correo real) | Portal del heredero |
| Validador externo | `validador@legadoseguro.pe` | `/validador/ingreso` con el código que llega al correo (poner antes un correo real) | Portal del validador |

Evidencia:
![Pantalla de inicio de sesión](docs/informe/capturas/01-login.png)

Tabla: Comprobaciones de la puesta en marcha
| Qué se comprueba | Cómo | Estado |
|---|---|---|
| Salud del servicio | `http://localhost:8080/actuator/health` muestra `{"status":"UP"}` | Verificado |
| Inicio de sesión del administrador | Entrar con `admin@legadoseguro.pe` | Verificado |
| Inicio de sesión del propietario | Entrar con `propietario@legadoseguro.pe` | Verificado |
| Registros cifrados en la base | `activo_digital.descripcion` empieza con `enc:` | Verificado |
| Registro de la aplicación | Existe `logs\legadoseguro.log` | Verificado |
| Acceso desde internet | `https://legadoseguro.onrender.com/actuator/health` (sección 12.6) | Verificado |

Resultado esperado: Cada cuenta llega a su pantalla.
Error frecuente: «Correo o contraseña incorrectos» con la cuenta del propietario.
Solución: Revisar que la consola muestre `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro` (perfil `postgres`, procedimiento 11.2.3) y que se usa el valor de `legadoseguro.demo.password`.
Verificación: El dashboard del propietario muestra 3 activos y 2 herederos.
:::

## 14. Manual de usuario

Esta sección explica, con pasos sencillos, cómo usar LegadoSeguro según el rol. El sistema funciona en el navegador (computadora o celular) en `http://localhost:8080`.

### 14.1 Portada pública

1. Abre `http://localhost:8080/` sin iniciar sesión.
2. Revisa las secciones **Cómo funciona**, **Seguridad**, **Planes** y **Contacto**.
3. Pulsa **Ingresar** para ir al inicio de sesión. Desde el login, el logo te devuelve a la portada.
4. Si eres heredero o validador, usa los accesos con código (no necesitas contraseña).

![Portada pública de LegadoSeguro](docs/informe/capturas/00-landing.png)

### 14.2 Propietario: crear la cuenta e iniciar sesión

1. En el login pulsa **Regístrate**.
2. Escribe tu DNI: si la consulta de RENIEC está configurada, tus nombres aparecen solos.
3. Completa correo y contraseña, acepta los términos y pulsa **Crear cuenta**.
4. Escribe el código de 6 dígitos que llegó a tu correo (revisa también «Correo no deseado»).
5. La próxima vez entra con tu correo y contraseña. Si la olvidaste, pulsa **¿Olvidaste tu contraseña?**. El ojo del campo de contraseña muestra u oculta lo escrito.

![Inicio de sesión](docs/informe/capturas/01-login.png)

![Registro de una cuenta nueva](docs/capturas/14-registro.png)

### 14.3 Propietario: dashboard, activos y herederos

1. Al entrar verás el **Dashboard** con el resumen de tus activos, herederos y el estado de tu regla.
2. En **Activos** pulsa **Nuevo** para registrar una cuenta, red social, cuenta bancaria u otro bien digital. La descripción y el monto se guardan cifrados. Cada cambio de monto queda en su **historial**.
3. En **Herederos** pulsa **Nuevo** y escribe los datos de la persona (DNI, correo, parentesco). El plan Básico permite 1 heredero; el Premium, hasta 2, y el Familiar, sin límite.
4. En cada heredero puedes revisar los **documentos** que necesitará para recibir el legado.

![Dashboard del propietario](docs/informe/capturas/02-dashboard.png)

![Lista de activos digitales](docs/informe/capturas/03-activos.png)

### 14.4 Propietario: regla de liberación, procesos y mensajes

1. En **Reglas** elige cuántos días sin ingresar deben pasar para que el sistema te pregunte «¿sigues ahí?».
2. Si recibes esa alerta, entra al sistema o pulsa el enlace **Sigo aquí**: la alerta se resuelve.
3. En **Procesos** ves si se abrió un proceso de liberación; si sigues bien, puedes **cancelarlo**.
4. En **Mensajes póstumos** escribe un mensaje o graba un **audio** (máximo 1:30) para tus herederos; se guarda cifrado.
5. En **Caja con llave** guarda un secreto que se cifra en tu navegador; la llave se reparte entre tus herederos (por ejemplo, se necesitan 2 de 3 partes para abrirla).
6. En **Suscripción** cambias de plan; en **Reportes** descargas tu información en Excel y en **Historial** ves tus acciones.

![Regla de liberación](docs/informe/capturas/04-reglas.png)

![Procesos de liberación](docs/informe/capturas/05-procesos.png)

### 14.5 Heredero: portal del heredero

1. Entra a `http://localhost:8080/portal/ingreso` y escribe el correo con el que el titular te registró.
2. Escribe el código de 6 dígitos que recibiste.
3. Si hay un proceso abierto, valida tu **DNI**, toma una **selfie** (la cámara revisa que tu rostro esté bien encuadrado) y pulsa **Confirmar**. Si sabes que el titular está bien, puedes **objetar**.
4. Cuando el legado se libera, verás lo que te corresponde, las indicaciones del titular descifradas y tu **paquete de orientación legal**.
5. En **Documentos** marca los que ya tienes listos.

![Portal del heredero](docs/informe/capturas/06-portal-heredero.png)

![Documentos del heredero](docs/informe/capturas/07-portal-documentos.png)

### 14.6 Validador externo

1. Entra a `http://localhost:8080/validador/ingreso` con el correo con el que el titular te registró y el código de 6 dígitos.
2. Revisa las entregas financieras pendientes (por ejemplo, una cuenta bancaria).
3. Pulsa **Aprobar** o **Rechazar**. Hasta que apruebes, el heredero no ve los datos de la cuenta financiera.

![Portal del validador externo](docs/capturas/14-portal-validador.png)

### 14.7 Administrador

1. Entra con la cuenta de administrador: llegarás al **Panel** con el resumen de la plataforma.
2. En **Usuarios** activas o desactivas cuentas (no puedes desactivarte a ti mismo).
3. En **Monitoreo** revisas alertas y procesos, y pulsas **Ejecutar monitoreo ahora** (el sistema también lo hace solo cada hora).
4. En **Fallecimientos** y **Objeciones** revisas los reportes de los herederos; en **Reclamos**, el libro de reclamaciones.
5. En **Planes**, **Documentos** y **Auditoría** administras los planes, los requisitos documentales y revisas quién hizo qué (exportable a Excel).

![Panel del administrador](docs/informe/capturas/08-admin.png)

![Usuarios](docs/informe/capturas/09-admin-usuarios.png)

![Monitoreo](docs/informe/capturas/10-admin-monitoreo.png)

### 14.8 Accesibilidad, asistente virtual y notificaciones

1. **Accesibilidad:** pulsa el botón azul con la figura de persona (abajo a la derecha). Puedes activar el tema oscuro, agrandar o achicar la letra (A+ / A−), el alto contraste y **Escuchar esta pantalla**.
2. **Asistente virtual:** pulsa el botón dorado con el globo de chat. Elige un tema o escribe una pregunta, por ejemplo «herederos».
3. **Notificaciones:** en el Dashboard (o en Notificaciones, o en el portal del heredero) pulsa **Activar notificaciones**, acepta el permiso del navegador y pulsa **Enviar prueba**. Los avisos también quedan en la bandeja **Notificaciones**.
4. Para salir, pulsa **Cerrar sesión**: el token se revoca y ya no sirve.

![Panel de accesibilidad abierto](docs/capturas/14-accesibilidad.png)

![Asistente virtual respondiendo una pregunta](docs/capturas/14-asistente.png)

![Notificación de prueba recibida en el dispositivo](docs/capturas/8-push-escritorio.png)

## 15. Instalación del proyecto en otra computadora

:::paso 15.1 Clonar el repositorio
Objetivo: Obtener el código fuente en la nueva computadora.
Acción: Clonar el repositorio de GitHub y entrar a la carpeta.
Comando:
```powershell
git clone https://github.com/Ikonzoom/LegadoSeguro.git
cd LegadoSeguro
git checkout feature/backend-base
```
Explicación: El código de la aplicación Spring Boot está en la rama `feature/backend-base` (con un pull request abierto hacia `main`). Cuando se integre, bastará con la rama `main`.
Evidencia:
resultado: Repositorio remoto y ramas
```resultado
> git remote -v
origin	https://github.com/Ikonzoom/LegadoSeguro.git (fetch)
origin	https://github.com/Ikonzoom/LegadoSeguro.git (push)
> git branch -a
* feature/backend-base
  main
  remotes/origin/HEAD -> origin/main
  remotes/origin/docs/U1-planificacion
  remotes/origin/feature/backend-base
  remotes/origin/main
```
Resultado esperado: La carpeta `LegadoSeguro` con `pom.xml`, `mvnw.cmd`, `src`, `docs` y `scripts`.
Error frecuente: `'git' no se reconoce como un comando`.
Solución: Instalar Git para Windows y abrir una nueva terminal.
Verificación: `git status` muestra la rama `feature/backend-base`.
:::

:::paso 15.2 Instalar JDK 21 y PostgreSQL 17
Objetivo: Tener los programas que necesita el proyecto.
Acción: Instalar el JDK 21 y PostgreSQL 17 (durante la instalación se define la contraseña del usuario `postgres`), y comprobar sus versiones.
Comando:
```powershell
java -version
psql --version
```
Explicación: Maven no se instala: se usa el Maven Wrapper (`mvnw.cmd`). `JAVA_HOME` debe apuntar al JDK 21 (por ejemplo `C:\Program Files\Java\jdk-21`). PostgreSQL 15 o 16 también sirven.
Evidencia:
resultado: Versiones instaladas
```resultado
> java -version
java version "21.0.6" 2025-01-21 LTS
Java(TM) SE Runtime Environment (build 21.0.6+8-LTS-188)
Java HotSpot(TM) 64-Bit Server VM (build 21.0.6+8-LTS-188, mixed mode, sharing)
> psql --version
psql (PostgreSQL) 17.9
```
Resultado esperado: Java 21 y PostgreSQL 17.
Error frecuente: `psql` no se reconoce.
Solución: Agregar `C:\Program Files\PostgreSQL\17\bin` a la variable `Path`; los scripts del proyecto ya usan esa ruta directamente.
Verificación: Los dos comandos muestran su versión.
:::

:::paso 15.3 Crear la base con configurar-postgres.ps1
Objetivo: Crear la base `legadoseguro` y guardar la contraseña de PostgreSQL en el `.env`.
Acción: Ejecutar el script y escribir la contraseña del usuario `postgres` cuando la pida.
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\configurar-postgres.ps1
```
Explicación: El script pide la contraseña de forma oculta, se conecta con `psql`, crea la base `legadoseguro` si no existe y escribe o reemplaza solo la línea `DB_PASSWORD` en el `.env`, sin tocar las demás, en UTF-8 sin BOM. No hace falta ejecutar scripts de tablas: la aplicación las crea al arrancar.
Evidencia:
resultado: Comprobación real: la base legadoseguro existe y tiene sus tablas
```resultado
> SELECT count(*) AS tablas FROM information_schema.tables WHERE table_schema = 'public';
 tablas 
--------
     39
(1 fila)
```
Resultado esperado: El mensaje «Base legadoseguro creada.» (o «La base legadoseguro ya existe.»).
Error frecuente: «No se pudo conectar: revisa la clave de postgres.»
Solución: Volver a ejecutar el script con la contraseña definida al instalar PostgreSQL.
Verificación: `psql -U postgres -l` lista la base `legadoseguro`.
:::

:::paso 15.4 Completar el archivo .env
Objetivo: Configurar las claves de la aplicación.
Acción:
1. Si el `.env` todavía no existe, copiar la plantilla `.env.example` de la raíz con el nombre `.env`.
2. Reemplazar los valores `<...>` por los propios (una variable por línea, `NOMBRE=valor`, sin comillas). Si `configurar-postgres.ps1` ya escribió `DB_PASSWORD`, conservar esa línea.
Comando:
```text
Copy-Item .env.example .env

JWT_SECRET=
ENCRYPTION_KEY=
```
Explicación: `.env.example` trae todas las variables de la tabla agrupadas y comentadas, con valores `<...>` para reemplazar; no contiene claves reales. Solo `DB_PASSWORD` es obligatoria, porque la aplicación arranca siempre con el perfil `postgres`; `JWT_SECRET` y `ENCRYPTION_KEY` son muy recomendadas. Las demás activan servicios externos y, si faltan, la aplicación funciona sin ellos. Los valores reales se comparten por un canal privado, nunca por GitHub.

Tabla: Variables del archivo .env
| Variable | Obligatoria | Para qué |
|---|---|---|
| `DB_PASSWORD` | Sí (perfil `postgres`) | Contraseña de PostgreSQL |
| `DB_USER`, `DB_HOST`, `DB_PORT`, `DB_NAME` | No | Por defecto `postgres`, `localhost`, `5432`, `legadoseguro` |
| `JWT_SECRET` | Recomendada | Clave (mínimo 32 caracteres) con la que se firman los JWT |
| `ENCRYPTION_KEY` | Recomendada | Clave del cifrado AES-256-GCM; no cambiarla después de guardar datos |
| `DNI_PROVIDER`, `DNI_API_TOKEN` | No | Consulta de DNI (RENIEC) y RUC (SUNAT) |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASS`, `SMTP_FROM` | No | Correo SMTP (códigos y avisos) |
| `BREVO_API_KEY` | Sí en Render | Correo por la API web de Brevo (Render gratuito bloquea SMTP) |
| `NIUBIZ_MERCHANT_ID`, `NIUBIZ_USER`, `NIUBIZ_PASSWORD`, `NIUBIZ_ENV` | No | Pasarela Niubiz (`test` = sandbox); sin ellas el pago se simula |
| `COMERCIO_RUC` | No | RUC de las boletas y facturas |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | No | Notificaciones push |
| `CORS_ORIGENES` | No | Orígenes que pueden llamar a la API desde un navegador |
| `URL_BASE` | No | Dirección pública para el enlace «sigo aquí» del correo |

Evidencia:
No aplica.
Resultado esperado: El `.env` con las variables necesarias, fuera de Git.
Error frecuente: Guardar el `.env` con comillas o con BOM.
Solución: Procedimiento 11.2.1.
Verificación: `git status` no muestra el `.env` (está en `.gitignore`).
:::

:::paso 15.5 Abrir el proyecto en IntelliJ IDEA
Objetivo: Ejecutar y depurar la aplicación desde el IDE.
Acción: Abrir la carpeta del repositorio en IntelliJ, configurar Maven **Bundled** y ejecutar `LegadoSeguroApplication` con ▶, sin argumentos.
Comando:
```text
Settings → Build Tools → Maven → Maven home path: Bundled (Maven 3) → Reload All Maven Projects
LegadoSeguroApplication.java → ▶ Run (sin Program arguments)
```
Explicación: Maven **Bundled** es la corrección del procedimiento 11.2.2. No hace falta configurar el perfil: `postgres` es el perfil por defecto (procedimiento 11.2.3) y la consola lo confirma con `Base de datos persistente: jdbc:postgresql://localhost:5432/legadoseguro`. El SDK del proyecto debe ser el JDK 21 (*File → Project Structure → SDK*).
Evidencia:
![IntelliJ con la aplicación en ejecución](docs/capturas/15-intellij-ejecucion.png)
Resultado esperado: La aplicación arranca desde el IDE con el perfil `postgres` sin escribir argumentos.
Error frecuente: El IDE usa otro JDK y falla la compilación.
Solución: Elegir el JDK 21 en *Project Structure*.
Verificación: `http://localhost:8080/actuator/health` responde `UP` y la cuenta del propietario muestra sus 3 activos.
:::

## 16. Cierre del proyecto

**Resultados obtenidos.** LegadoSeguro quedó implementado como una aplicación web Spring Boot MVC (Thymeleaf, Spring Security con JWT sin sesiones, Spring Data JPA y PostgreSQL 17) con los diez módulos planificados y cuatro roles (propietario, heredero, validador externo y administrador). La base de datos tiene **39 tablas** creadas desde las entidades JPA; el código está organizado en los paquetes `config`, `controller`, `dao`, `dto`, `model`, `security`, `service`, `util` y `view`. Se aprobaron las **36 pruebas automáticas** y las pruebas funcionales por rol, y se documentaron la instalación (`docs/INSTALACION.md`), la colección de Postman y el plan de mantenimiento (`docs/PLAN_MANTENIMIENTO.md`).

Tabla: Entregables del proyecto
| Entregable | Ubicación |
|---|---|
| Código fuente | Repositorio GitHub `Ikonzoom/LegadoSeguro`, carpeta `src/` |
| Pruebas automáticas | `src/test/` |
| Colección de Postman | `docs/postman/LegadoSeguro.postman_collection.json` |
| Guía de instalación y despliegue | `docs/INSTALACION.md`, `Dockerfile`, `render.yaml` |
| Plan de mantenimiento y scripts | `docs/PLAN_MANTENIMIENTO.md` y `scripts/` |
| Informe final | `docs/informe/` |

**Limitaciones**
- El despliegue oficial es local (`.jar` en la laptop); la publicación en Render está preparada, pero no se realizó.
- La selfie del heredero se guarda como evidencia; no se compara automáticamente con la foto del DNI.
- El cobro con Niubiz solo funciona en el ambiente de pruebas; sin credenciales, el pago se simula.
- El reporte de fallecimiento se basa en la declaración del heredero y lo revisa el administrador.

**Mejoras futuras**
- Publicar en Render con dominio propio y correos institucionales.
- Comparación biométrica de la selfie con el DNI mediante un proveedor especializado.
- Cobro real con Niubiz (afiliación y certificación) y comprobantes electrónicos válidos ante la SUNAT.
- Más pruebas automáticas de los servicios de pagos, notificaciones y mensajes.

### 16.1 Plan de mantenimiento resumido

Tabla: Plan de mantenimiento
| Pilar | Herramienta del proyecto | Frecuencia |
|---|---|---|
| Respaldos | `scripts/respaldo-bd.ps1` + Programador de tareas de Windows | Diario 02:00, retención 30 días |
| Respaldos de la base de Render | `scripts/respaldo-bd.ps1 -Origen render` + Programador de tareas | Cada 12 horas (el plan gratuito de Render no hace respaldos) |
| Prueba de restauración | `scripts/restaurar-bd.ps1` | Mensual |
| Revisión de errores | `scripts/revisar-logs.ps1` (lee `logs/legadoseguro.log`); en Render, **Logs** del servicio | Diaria (5 min) y semanal |
| Salud del servicio | `/actuator/health` y `/actuator/metrics` | En cada revisión diaria |
| Auditoría | **Administración → Auditoría** (exportable a Excel) | Semanal |
| Monitoreo de negocio | `MonitoreoService` (`@Scheduled`, cada hora) | Automático |
| Actualizaciones | `mvnw versions:display-dependency-updates` + pruebas JUnit | Mensual (seguridad: en 72 h) |

:::paso 16.1.1 Respaldar la base de datos
Objetivo: Tener una copia de la base `legadoseguro`.
Acción: Ejecutar el script de respaldo desde la raíz del repositorio.
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1
Get-Content logs\respaldos.log -Tail 20
```
Explicación: El script lee la conexión del `.env` (sin mostrar la contraseña), ejecuta `pg_dump` en formato *custom* (`-Fc`, comprimido) y guarda `respaldos\legadoseguro_AAAA-MM-DD_HHmm.dump`. Borra los respaldos de más de 30 días (`-Dias` para cambiarlo) y anota `OK` o `ERROR` en `logs\respaldos.log`. Los datos cifrados solo se recuperan con la misma `ENCRYPTION_KEY`, que se guarda aparte del respaldo.
Evidencia:
resultado: Respaldo real de la base
```resultado
> powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1
2026-12-04 10:32:29 OK: respaldo legadoseguro_2026-12-04_1032.dump (100.9 KB)
```
Resultado esperado: Un archivo `.dump` nuevo en `respaldos\` y una línea `OK` en el log de respaldos.
Error frecuente: `pg_dump: error: connection to server ... failed`.
Solución: Encender PostgreSQL y revisar `DB_PASSWORD` en el `.env`.
Verificación: `Get-ChildItem respaldos` muestra el archivo con la fecha del día.
:::

:::paso 16.1.2 Programar el respaldo diario
Objetivo: Que el respaldo se haga solo todos los días.
Acción: Registrar la tarea en el Programador de tareas de Windows (una sola vez).
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 -Hora 02:00
```
Explicación: Crea la tarea «LegadoSeguro - Respaldo diario», que ejecuta `respaldo-bd.ps1` a la hora indicada. Con `StartWhenAvailable`, si la laptop estaba apagada a esa hora, el respaldo se hace apenas se enciende. Para quitarla: `Unregister-ScheduledTask -TaskName "LegadoSeguro - Respaldo diario" -Confirm:$false`.
Evidencia:
![Tarea programada en el Programador de tareas](docs/capturas/16-tarea-programada.png)
Resultado esperado: «Listo: respaldo diario programado a las 02:00.»
Error frecuente: `Access is denied` al registrar la tarea.
Solución: Abrir PowerShell como administrador.
Verificación: `Get-ScheduledTask -TaskName "LegadoSeguro - Respaldo diario"` muestra la tarea en estado `Ready`.
:::

:::paso 16.1.3 Restaurar un respaldo
Objetivo: Comprobar que los respaldos sirven (simulacro mensual) o recuperar la base.
Acción: Restaurar un `.dump` en una base distinta para revisarlo.
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\legadoseguro_2026-12-03_0200.dump
```
Explicación: Por seguridad restaura en `legadoseguro_restaurada` e informa cuántas tablas y usuarios recuperó. Para reemplazar la base real se detiene la aplicación y se usa `-Destino legadoseguro`: el script pide escribir `SI` para continuar.
Evidencia:
resultado: Restauración real en una base aparte
```resultado
> powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\legadoseguro_2026-12-04_1032.dump
Restaurado en 'legadoseguro_restaurada': 39 tablas, 2 usuarios.
```
Resultado esperado: La base restaurada tiene 39 tablas y los usuarios esperados.
Error frecuente: `No existe el respaldo ...`.
Solución: Revisar el nombre exacto del archivo con `Get-ChildItem respaldos`.
Verificación: El informe del script muestra 39 tablas.
:::

:::paso 16.1.4 Revisar los logs de errores
Objetivo: Detectar errores de la aplicación cada día.
Acción: Ejecutar el script de revisión de logs.
Comando:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\revisar-logs.ps1 -Horas 24
```
Explicación: Consulta `/actuator/health` y resume los `ERROR` y `WARN` de `logs/legadoseguro.log` (Logback, rotación diaria o a los 10 MB, 30 días): cuántos hubo, los 10 más frecuentes y los 5 últimos. La meta es **0 ERROR**; cada error nuevo se investiga con la tabla 3.4 de `docs/PLAN_MANTENIMIENTO.md`. Así se descubrió el error del monitoreo programado (procedimiento 11.1.1).
Evidencia:
resultado: Informe real de revisar-logs.ps1 (el ERROR es un arranque con el puerto ocupado; los WARN de HikariPool aparecen cuando la computadora estuvo suspendida)
```resultado
> powershell -ExecutionPolicy Bypass -File scripts\revisar-logs.ps1 -Url http://localhost:8084
=== Estado del servicio (http://localhost:8084/actuator/health) ===
Estado: UP

=== Errores y advertencias de las últimas 24 h ===
WARN: 4
ERROR: 1

Más frecuentes:
   1 x  HikariPool, HikariPool-1 - Thread starvation or clock leap detected (housekeeper delta=3h4s786ms639µs400ns).
   1 x  HikariPool, HikariPool-1 - Thread starvation or clock leap detected (housekeeper delta=2h50m28s531ms307µs100ns).
   1 x  LoggingFailureAnalysisReporter, 
   1 x  DefaultHandlerExceptionResolver, Resolved [org.springframework.web.bind.MissingServletRequestParameterException: Required request parameter 'correo' for method parameter type String is not present]
   1 x  ConfigServletWebServerApplicationContext, Exception encountered during context initialization - cancelling refresh attempt: org.springframework.context.ApplicationContextException: Failed to start bean 'webServerStartStop'
```
Resultado esperado: `Estado: UP` y ningún `ERROR` en las últimas 24 horas.
Error frecuente: «La aplicación NO responde».
Solución: Arrancar la aplicación (sección 13) y repetir la revisión.
Verificación: Cada hora aparece la línea `Monitoreo programado: ...` en el log.
:::

:::paso 16.1.5 Respaldar la base publicada en Render
Objetivo: Tener copias propias de la base `legadoseguro-bd`, porque el plan gratuito de Render no hace respaldos y la base vence a los 30 días.
Acción: Copiar la **External Database URL** de la base en el `.env`, respaldar y programar el respaldo cada 12 horas.
Comando:
```powershell
# En el .env (Render -> legadoseguro-bd -> Connect -> External Database URL):
# RENDER_DATABASE_URL=postgresql://<usuario>:<clave>@<host>.virginia-postgres.render.com/legadoseguro
powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 -Origen render
powershell -ExecutionPolicy Bypass -File scripts\programar-respaldo.ps1 -Origen render -Hora 08:00 -CadaHoras 12
Get-ChildItem respaldos\render_*
```
Explicación: Con `-Origen render`, el script separa la URL en servidor, puerto, base, usuario y clave (la clave va a `PGPASSWORD` y nunca se muestra), exige conexión cifrada (`PGSSLMODE=require`) y guarda `respaldos\render_legadoseguro_AAAA-MM-DD_HHmm.dump`. Usa el `pg_dump` de la versión más nueva instalada, porque debe ser igual o mayor que la del servidor. `programar-respaldo.ps1 -Origen render -CadaHoras 12` crea la tarea «LegadoSeguro - Respaldo Render», que se repite cada 12 horas. El respaldo se restaura en la laptop con `restaurar-bd.ps1 -Archivo respaldos\render_legadoseguro_....dump` (procedimiento 16.1.3).
Evidencia:
resultado: Primer respaldo real de la base de Render y restauración de prueba en la laptop (09/12/2026)
```resultado
> powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 -Origen render
pg_dump: error: abortando debido a que no coincide la versión del servidor
pg_dump: detalle: versión del servidor: 18.7; versión de pg_dump: 17.9
(se instalaron solo las «Command Line Tools» de PostgreSQL 18.7 en E:\Program_Files\PostgreSQL\18)
> powershell -ExecutionPolicy Bypass -File scripts\respaldo-bd.ps1 -Origen render
2026-12-09 15:49:55 [render] OK: respaldo render_legadoseguro_2026-12-09_1549.dump (99.5 KB)
> powershell -ExecutionPolicy Bypass -File scripts\restaurar-bd.ps1 -Archivo respaldos\render_legadoseguro_2026-12-09_1549.dump -Destino legadoseguro_render_prueba
Restaurado en 'legadoseguro_render_prueba': 39 tablas, 2 usuarios.
```
![Tarea «LegadoSeguro - Respaldo Render» programada cada 12 horas desde las 08:00](docs/capturas/16-tarea-respaldo-render.png)
resultado: Tareas programadas en Windows (09/12/2026)
```resultado
> Get-ScheduledTask -TaskName 'LegadoSeguro - Respaldo*'
LegadoSeguro - Respaldo diario | Ready | próxima: 10/12/2026 02:00:00
LegadoSeguro - Respaldo Render | Ready | próxima: 09/12/2026 20:00:00
```
Resultado esperado: `[render] OK: respaldo render_legadoseguro_AAAA-MM-DD_HHmm.dump (... KB)` en `logs\respaldos.log`.
Error frecuente: `falta RENDER_DATABASE_URL en el .env` (la línea se escribió con `:` en vez de `=`) o «no coincide la versión del servidor» (Render usa PostgreSQL 18 y la laptop tenía el `pg_dump` 17).
Solución: Escribir la línea como `RENDER_DATABASE_URL=postgresql://...`; para la versión, instalar el instalador **Windows x86-64** (no el de Mac) de PostgreSQL 18 marcando solo **Command Line Tools**. El script busca `pg_dump` en `Program Files`, `Program_Files` y la raíz de cada disco y usa el más nuevo, así que puede instalarse en otro disco si C: tiene poco espacio.
Verificación: `Get-ChildItem respaldos\render_*` muestra un archivo nuevo cada 12 horas.
:::

**Conclusiones**
- LegadoSeguro permite organizar el legado digital de una persona y entregarlo a sus herederos solo cuando corresponde, con verificaciones en cada paso y la posibilidad de que el titular detenga el proceso.
- La arquitectura MVC de Spring Boot separó la interfaz (Thymeleaf), la lógica (servicios) y el acceso a datos (DAO), lo que facilitó desarrollar por módulos y probar cada capa.
- La seguridad se resolvió con JWT firmado sin sesiones, autorización por roles, BCrypt para las contraseñas, AES-256-GCM para los datos sensibles y auditoría de las acciones críticas.
- Las pruebas automáticas y la revisión de logs permitieron encontrar errores que no se veían al usar la aplicación a mano, como el del monitoreo programado.

## 17. Checklist final antes de entregar

Tabla: Lista de verificación final
| | Elemento | Estado |
|---|---|---|
| [x] | El manual inicia en el análisis y llega hasta la puesta en marcha | Sí |
| [x] | El sistema funciona fuera del IDE (`.jar` + PostgreSQL) | Sí (sección 12) |
| [x] | Las 36 pruebas automáticas pasan | Sí (procedimiento 10.1.1) |
| [x] | La colección de Postman prueba login, token, 401 y 403 | Sí (sección 10.2) |
| [x] | Las pruebas funcionales cubren los cuatro roles | Sí (sección 10.3) |
| [x] | El modelo de datos coincide con la base (39 tablas) | Sí |
| [x] | Las claves y contraseñas no aparecen en el manual ni en GitHub | Sí (`.env` en `.gitignore`) |
| [x] | Existe una sección de errores y soluciones | Sí (15 errores) |
| [x] | Existe un plan de mantenimiento con scripts | Sí (sección 16.1) |
| [ ] | Todas las figuras tienen su captura | ==No: faltan las capturas marcadas como pendientes== |
| [ ] | La aplicación está publicada en internet | ==No: Render es opcional y no se desplegó== |
| [x] | Otra persona puede instalar el proyecto siguiendo la sección 15 | Sí |

**Criterio central de evaluación:** una persona que no participó en el proyecto debe poder comprender cómo fue construido y repetir el proceso paso a paso.

## Referencias

ref: Apache Software Foundation. (2026a). *Apache Maven Surefire Plugin*. https://maven.apache.org/surefire/maven-surefire-plugin/
ref: Apache Software Foundation. (2026b). *Apache POI: The Java API for Microsoft documents*. https://poi.apache.org/
ref: Congreso de la República del Perú. (2011). *Ley N.° 29733, Ley de Protección de Datos Personales*. Plataforma del Estado Peruano. https://www.gob.pe/institucion/congreso-de-la-republica/normas-legales/243470-29733
ref: Docker. (2026). *Multi-stage builds*. https://docs.docker.com/build/building/multi-stage/
ref: Dworkin, M. J. (2007). *Recommendation for block cipher modes of operation: Galois/Counter Mode (GCM) and GMAC* (NIST Special Publication 800-38D). National Institute of Standards and Technology. https://doi.org/10.6028/NIST.SP.800-38D
ref: Google. (2026). *Face detection guide*. Google AI Edge. https://ai.google.dev/edge/mediapipe/solutions/vision/face_detector
ref: Jones, M., Bradley, J., & Sakimura, N. (2015). *JSON Web Token (JWT)* (RFC 7519). Internet Engineering Task Force. https://doi.org/10.17487/RFC7519
ref: JUnit Team. (2026). *JUnit 5 user guide*. https://junit.org/junit5/docs/current/user-guide/
ref: Mockito. (2026). *Mockito framework site*. https://site.mockito.org/
ref: Niubiz. (2026). *Documentación para desarrolladores*. https://desarrolladores.niubiz.com.pe/
ref: Postman. (2026). *Postman documentation*. https://learning.postman.com/docs/
ref: PostgreSQL Global Development Group. (2026). *PostgreSQL 17 documentation*. https://www.postgresql.org/docs/17/
ref: Render. (2026). *Blueprint YAML reference*. https://render.com/docs/blueprint-spec
ref: Shamir, A. (1979). How to share a secret. *Communications of the ACM, 22*(11), 612-613. https://doi.org/10.1145/359168.359176
ref: Thymeleaf. (2026). *Tutorial: Using Thymeleaf* (versión 3.1). https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html
ref: VMware Tanzu. (2026a). *Spring Boot reference documentation*. https://docs.spring.io/spring-boot/
ref: VMware Tanzu. (2026b). *Spring Security reference*. https://docs.spring.io/spring-security/reference/
ref: VMware Tanzu. (2026c). *Spring Boot Actuator: Production-ready features*. https://docs.spring.io/spring-boot/reference/actuator/
ref: VMware Tanzu. (2026d). *Testing Spring Boot applications*. https://docs.spring.io/spring-boot/reference/testing/



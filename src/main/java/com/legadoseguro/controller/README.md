# Controller — LegadoSeguro

La "C" de MVC. Reciben la petición del navegador, llaman a la capa `service` (reglas de negocio)
y eligen la vista Thymeleaf que se muestra. No tienen SQL ni lógica de negocio.

| Paquete | Qué devuelve | Ejemplos |
|---|---|---|
| `controller` | Páginas HTML (vistas en `src/main/resources/templates`) | `LoginController`, `DashboardController`, `AdminUsuarioController` |
| `controller.api` | JSON (API REST documentada en Swagger, solo administrador) | `AuthController`, `UsuarioController` |

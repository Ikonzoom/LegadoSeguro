package com.legadoseguro.config;

import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reglas de unicidad que JPA no puede declarar en las entidades (igual que la migración 018 de LegadoSeguro JS):
 * <ul>
 *   <li>{@code ux_beneficiario_dni_propietario}: un propietario no puede tener dos herederos ACTIVOS con el mismo DNI
 *       (índice parcial: un heredero eliminado no bloquea volver a designarlo).</li>
 *   <li>{@code ux_usuario_dni}: un DNI pertenece a una sola cuenta.</li>
 * </ul>
 * Así la base rechaza el duplicado aunque dos solicitudes lleguen casi al mismo tiempo. Solo se crean en PostgreSQL
 * (las pruebas JUnit usan H2, que no admite índices parciales). Si ya hubiera duplicados, se avisa en el log y la
 * aplicación sigue funcionando con la validación de los servicios.
 */
@Component
public class IndicesUnicos {

    private static final Logger log = LoggerFactory.getLogger(IndicesUnicos.class);

    private final DataSource dataSource;

    public IndicesUnicos(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void crear() {
        try (var conexion = dataSource.getConnection()) {
            if (!conexion.getMetaData().getDatabaseProductName().toLowerCase().contains("postgres")) {
                return;
            }
        } catch (Exception e) {
            log.warn("No se pudo revisar el motor de base de datos: {}", e.getMessage());
            return;
        }
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        crear(jdbc, "ux_beneficiario_dni_propietario",
                "CREATE UNIQUE INDEX IF NOT EXISTS ux_beneficiario_dni_propietario "
                        + "ON beneficiario (id_usuario_propietario, dni) WHERE estado = 'ACTIVO'");
        crear(jdbc, "ux_usuario_dni", "CREATE UNIQUE INDEX IF NOT EXISTS ux_usuario_dni ON usuario (dni)");
    }

    private void crear(JdbcTemplate jdbc, String nombre, String sql) {
        try {
            jdbc.execute(sql);
        } catch (Exception e) {
            log.warn("No se creó el índice único {} (¿hay datos duplicados?): {}", nombre, e.getMessage());
        }
    }
}

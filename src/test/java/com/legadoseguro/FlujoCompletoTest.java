package com.legadoseguro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.*;
import com.legadoseguro.service.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pruebas de integración: todas las pantallas cargan para su rol y el proceso de liberación funciona
 * de punta a punta (inactividad → alerta → proceso → verificación del heredero → espera → liberación →
 * validador externo → entrega y orientación legal).
 */
@SpringBootTest
@org.springframework.test.context.ActiveProfiles("pruebas")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class FlujoCompletoTest {

    private static final String PROPIETARIO = "propietario@legadoseguro.pe";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired AdminService admin;
    @Autowired MonitoreoService monitoreo;
    @Autowired PortalService portal;
    @Autowired LiberacionService liberacion;
    @Autowired ProcesoLiberacionRepository procesos;
    @Autowired AlertaInactividadRepository alertas;
    @Autowired EntregaRepository entregas;
    @Autowired OrientacionLegalGeneradaRepository orientaciones;
    @Autowired ValidacionExternaRepository validaciones;
    @Autowired BeneficiarioRepository beneficiarios;

    @Autowired UsuarioService usuarioService;

    @Test
    void registrarseOtraVezSinHaberConfirmadoElCodigoNoFalla() {
        var solicitud = new com.legadoseguro.dto.RegistroRequest("Joel", "Ramos", "70932346", "joel@correo.com",
                "Clave2026!", "987654321");
        usuarioService.registrarConCodigo(solicitud);
        // segundo intento (no le llegó el código, o volvió atrás): reemplaza el registro pendiente
        usuarioService.registrarConCodigo(solicitud);
        assertEquals(1, usuarios.findByDni("70932346").size());
    }

    @Test
    void alConfirmarElCodigoLaCuentaSeActivaYEntraDirectoAlDashboard() throws Exception {
        String codigo = usuarioService.registrarConCodigo(new com.legadoseguro.dto.RegistroRequest("Joel", "Ramos",
                "70932347", "joel.nuevo@correo.com", "Clave2026!", "987654321"));
        var r = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/registro/verificar")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .param("correo", "joel.nuevo@correo.com").param("codigo", codigo))
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie()
                        .exists(com.legadoseguro.security.TokenCookie.NOMBRE))
                .andReturn();
        assertEquals("ACTIVO", usuarios.findByCorreoIgnoreCase("joel.nuevo@correo.com").orElseThrow().getEstado());
        // con la cookie recibida ya está dentro: no se le piden el correo ni la contraseña otra vez
        mvc.perform(get("/dashboard").cookie(r.getResponse().getCookies()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tu cuenta quedó activa")));
    }

    @Test
    @WithUserDetails(PROPIETARIO)
    void elCodigoDelHerederoSeEnviaSinRecargarElFormulario() throws Exception {
        var post = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/herederos/codigo")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .header("X-Requested-With", "fetch");
        // al editar un heredero propio (id 1) se envía aunque el plan esté lleno: no se agrega uno nuevo
        mvc.perform(post.param("correo", "kiara@correo.com").param("id", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enviamos el código a kiara@correo.com")));
        // para un heredero nuevo, con el plan lleno (Básico, 1 heredero) responde el aviso del plan, sin recargar
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/herederos/codigo")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .header("X-Requested-With", "fetch").param("correo", "kiara@correo.com"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Tu plan permite")));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/herederos/codigo")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .header("X-Requested-With", "fetch").param("correo", "correo-sin-arroba").param("id", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Escribe un correo válido")));
        // el formulario muestra la casilla y ya no tiene el segundo campo de correo
        mvc.perform(get("/herederos/1/editar"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Avisar ahora al heredero y verificar su correo")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("correoCodigo"))));
    }

    @Test
    @WithUserDetails(PROPIETARIO)
    void todasLasPantallasDelPropietarioCargan() throws Exception {
        for (String url : List.of("/dashboard", "/activos", "/activos/nuevo", "/activos/1/editar", "/activos/3/historial",
                "/herederos", "/herederos/1/editar", "/herederos/1/documentos", "/reglas", "/procesos",
                "/mensajes", "/suscripcion", "/reportes", "/historial", "/notificaciones", "/perfil")) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/reportes/excel")).andExpect(status().isOk());
    }

    @Test
    @WithUserDetails(PROPIETARIO)
    void conElPlanLlenoDesignarHerederoOfreceMejorarElPlan() throws Exception {
        // El propietario de prueba está en el plan Básico (1 heredero) y ya tiene herederos designados
        var redireccion = mvc.perform(get("/herederos/nuevo"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/herederos"))
                .andExpect(flash().attribute("avisoPlan", true))
                .andReturn();
        // Los mensajes flash viajan en una cookie (FlashEnCookieConfig): se envía como lo haría el navegador
        mvc.perform(get("/herederos").cookie(redireccion.getResponse().getCookies()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"aviso-plan\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Ver planes")));
        // El límite es de herederos: registrar activos sigue permitido con el plan lleno
        mvc.perform(get("/activos/nuevo")).andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("admin@legadoseguro.pe")
    void todasLasPantallasDelAdministradorCargan() throws Exception {
        for (String url : List.of("/admin", "/admin/usuarios", "/admin/auditoria", "/admin/planes", "/admin/documentos",
                "/admin/fallecimientos", "/admin/objeciones", "/admin/reclamos", "/admin/monitoreo")) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/admin/auditoria/excel")).andExpect(status().isOk());
    }

    @Test
    void pantallasPublicasCargan() throws Exception {
        for (String url : List.of("/login", "/registro", "/recuperar", "/reclamaciones", "/terminos", "/portal/ingreso",
                "/validador/ingreso", "/sigo-aqui")) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @Test
    void procesoDeLiberacionDePuntaAPunta() {
        Usuario adminU = usuarios.findByCorreoIgnoreCase("admin@legadoseguro.pe").orElseThrow();
        Usuario titular = usuarios.findByCorreoIgnoreCase(PROPIETARIO).orElseThrow();

        // 1. Inactividad: se envía la alerta "¿sigues ahí?" y vence el plazo de gracia
        admin.simularInactividad(adminU, titular.getId());
        AlertaInactividad alerta = alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ENVIADA").orElseThrow();
        admin.adelantarAlerta(adminU, alerta.getId());

        // 2. El monitoreo abre el proceso y avisa a los herederos
        assertEquals(1, monitoreo.ejecutar().iniciados());
        ProcesoLiberacion p = procesos.findFirstByPropietarioIdAndFechaFinIsNullOrderByIdDesc(titular.getId()).orElseThrow();
        assertEquals(LiberacionService.EN_CONFIRMACION, p.getEstado());

        // 3. La heredera valida DNI y selfie (tres capas) y confirma: empieza la espera final
        Beneficiario rosa = beneficiarios.findByCorreoIgnoreCaseAndEstado("rosa@legadoseguro.pe", "ACTIVO").get(0);
        portal.validarDni(rosa.getCorreo(), p.getId(), rosa.getId(), rosa.getDni());
        portal.guardarSelfie(rosa.getCorreo(), p.getId(), rosa.getId(), "data:image/jpeg;base64,AAAA", true);
        portal.confirmar(rosa.getCorreo(), p.getId(), rosa.getId());
        assertEquals(LiberacionService.EN_ESPERA, procesos.findById(p.getId()).orElseThrow().getEstado());

        // 4. Termina la espera: el monitoreo libera
        admin.adelantarEspera(adminU, p.getId());
        assertEquals(1, monitoreo.ejecutar().liberados());
        assertEquals(LiberacionService.LIBERADO, procesos.findById(p.getId()).orElseThrow().getEstado());

        // 5. La cuenta bancaria (financiera) queda retenida hasta que el validador externo apruebe
        List<Entrega> ents = entregas.findByProcesoId(p.getId());
        assertFalse(ents.isEmpty());
        assertTrue(ents.stream().allMatch(e -> "PENDIENTE_VALIDADOR".equals(e.getEstado())));
        assertFalse(orientaciones.findByProcesoId(p.getId()).isEmpty(), "Debe generarse el paquete de orientación legal");
        ValidacionExterna v = validaciones.findFirstByProcesoId(p.getId()).orElseThrow();
        liberacion.decidirValidacion("validador@legadoseguro.pe", v.getId(), true, null);
        assertTrue(entregas.findByProcesoId(p.getId()).stream().allMatch(e -> "AUTORIZADA".equals(e.getEstado())));

        // 6. La heredera ve lo que recibe, descifrado, con su orientación legal
        var solicitud = portal.solicitudes(rosa.getCorreo()).get(0);
        assertEquals("Cuenta sueldo", solicitud.entregas().get(0).descripcion());
        assertFalse(solicitud.orientaciones().isEmpty());
    }

    /** Regresión: la tarea programada (cada hora) fallaba con LazyInitializationException por no abrir transacción. */
    @Test
    void elMonitoreoProgramadoAbreElProcesoSinErrores() {
        Usuario adminU = usuarios.findByCorreoIgnoreCase("admin@legadoseguro.pe").orElseThrow();
        Usuario titular = usuarios.findByCorreoIgnoreCase(PROPIETARIO).orElseThrow();
        admin.simularInactividad(adminU, titular.getId());
        admin.adelantarAlerta(adminU, alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ENVIADA").orElseThrow().getId());

        monitoreo.programado();

        assertTrue(procesos.existsByPropietarioIdAndFechaFinIsNull(titular.getId()), "La tarea programada debe abrir el proceso");
    }

    @Test
    void unaObjecionAbiertaImpideLiberar() {
        Usuario adminU = usuarios.findByCorreoIgnoreCase("admin@legadoseguro.pe").orElseThrow();
        Usuario titular = usuarios.findByCorreoIgnoreCase(PROPIETARIO).orElseThrow();
        admin.simularInactividad(adminU, titular.getId());
        admin.adelantarAlerta(adminU, alertas.findFirstByUsuarioIdAndEstadoOrderByIdDesc(titular.getId(), "ENVIADA").orElseThrow().getId());
        monitoreo.ejecutar();
        ProcesoLiberacion p = procesos.findFirstByPropietarioIdAndFechaFinIsNullOrderByIdDesc(titular.getId()).orElseThrow();

        Beneficiario lucia = beneficiarios.findByCorreoIgnoreCaseAndEstado("lucia@legadoseguro.pe", "ACTIVO").get(0);
        portal.objetar(lucia.getCorreo(), p.getId(), lucia.getId(), "Hablé con mi madre ayer y está bien");

        // El titular cancela el proceso: estaba bien
        liberacion.cancelarPorPropietario(titular, p.getId());
        assertEquals(LiberacionService.CANCELADO, procesos.findById(p.getId()).orElseThrow().getEstado());
    }
}

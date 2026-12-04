package com.legadoseguro.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.legadoseguro.security.TokenCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Pruebas de autenticación y autorización con JWT y sin sesiones (criterio 3 de la rúbrica):
 * login con BCrypt, token firmado, páginas y API bloqueadas sin token, permisos distintos por rol,
 * token alterado rechazado y logout que revoca el token.
 */
@SpringBootTest
@org.springframework.test.context.ActiveProfiles("pruebas")
@AutoConfigureMockMvc
class SeguridadTest {

    private static final String ADMIN = "admin@legadoseguro.pe";
    private static final String PROPIETARIO = "propietario@legadoseguro.pe";
    private static final String CLAVE = "Demo2026!";

    @Autowired
    MockMvc mvc;

    /** Inicia sesión por la API y devuelve el JWT. */
    private String token(String correo) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return r.getResponse().getContentAsString().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    /** Inicia sesión por el formulario web y devuelve la cookie con el JWT. */
    private Cookie cookieDe(String correo) throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("correo", correo).param("password", CLAVE)).andReturn();
        return r.getResponse().getCookie(TokenCookie.NOMBRE);
    }

    // ---------- Páginas web (JWT en cookie HttpOnly) ----------

    @Test
    void sinToken_elDashboardRedirigeAlLogin() throws Exception {
        mvc.perform(get("/dashboard")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void loginWeb_emiteElJwtEnUnaCookieHttpOnlyYNoCreaSesion() throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("correo", PROPIETARIO).param("password", CLAVE))
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(cookie().httpOnly(TokenCookie.NOMBRE, true))
                .andReturn();
        assertNotNull(r.getResponse().getCookie(TokenCookie.NOMBRE));
        assertNull(r.getRequest().getSession(false), "No debe crearse una sesión en el servidor");
    }

    @Test
    void loginWeb_conContrasenaIncorrecta_esRechazado() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("correo", PROPIETARIO).param("password", "otraClave1"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(cookie().doesNotExist(TokenCookie.NOMBRE));
    }

    @Test
    void loginWeb_delAdministrador_vaAlPanel() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("correo", ADMIN).param("password", CLAVE))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void propietarioConSuToken_veSuDashboardPeroNoLaAdministracion() throws Exception {
        Cookie c = cookieDe(PROPIETARIO);
        mvc.perform(get("/dashboard").cookie(c)).andExpect(status().isOk());
        mvc.perform(get("/admin/usuarios").cookie(c)).andExpect(status().isForbidden());
        mvc.perform(get("/portal").cookie(c)).andExpect(status().isForbidden());
    }

    @Test
    void administrador_entraALaAdministracion() throws Exception {
        mvc.perform(get("/admin/usuarios").cookie(cookieDe(ADMIN))).andExpect(status().isOk());
    }

    @Test
    void logout_revocaElToken() throws Exception {
        Cookie c = cookieDe(PROPIETARIO);
        mvc.perform(post("/logout").cookie(c).with(csrf())).andExpect(redirectedUrl("/login?salio"));
        mvc.perform(get("/dashboard").cookie(c)).andExpect(redirectedUrl("/login"));
    }

    @Test
    void formularioSinTokenCsrf_esRechazado() throws Exception {
        mvc.perform(post("/registro")).andExpect(status().isForbidden());
    }

    @Test
    void sinToken_elPortalRedirigeAlIngresoConCodigo() throws Exception {
        mvc.perform(get("/portal")).andExpect(redirectedUrl("/portal/ingreso"));
    }

    // ---------- API REST (JWT en Authorization: Bearer, como en Postman) ----------

    @Test
    void apiLogin_devuelveUnJwtConElRol() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + PROPIETARIO + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.rol").value("PROPIETARIO"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void apiLogin_conContrasenaIncorrecta_devuelve401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + PROPIETARIO + "\",\"password\":\"mala12345\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiSinToken_devuelve401EnJson() throws Exception {
        mvc.perform(get("/api/propietario/activos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.estado").value(401));
    }

    @Test
    void apiConTokenDePropietario_listaSusActivos() throws Exception {
        mvc.perform(get("/api/propietario/activos").header("Authorization", "Bearer " + token(PROPIETARIO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void apiConTokenDePropietario_noEntraALaAdministracion() throws Exception {
        mvc.perform(get("/api/admin/usuarios").header("Authorization", "Bearer " + token(PROPIETARIO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403));
    }

    @Test
    void apiConTokenDeAdministrador_listaUsuariosYNoSeDesactivaASiMismo() throws Exception {
        String t = token(ADMIN);
        mvc.perform(get("/api/admin/usuarios").header("Authorization", "Bearer " + t)).andExpect(status().isOk());
        mvc.perform(patch("/api/admin/usuarios/1/estado").header("Authorization", "Bearer " + t))
                .andExpect(status().isConflict());
    }

    @Test
    void apiConTokenAlterado_devuelve401() throws Exception {
        String t = token(PROPIETARIO);
        String alterado = t.substring(0, t.length() - 3) + (t.endsWith("AAA") ? "BBB" : "AAA");
        mvc.perform(get("/api/propietario/activos").header("Authorization", "Bearer " + alterado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiNoAceptaElTokenEnCookie_soloEnLaCabecera() throws Exception {
        mvc.perform(get("/api/propietario/activos").cookie(cookieDe(PROPIETARIO)))
                .andExpect(status().isUnauthorized());
    }
}

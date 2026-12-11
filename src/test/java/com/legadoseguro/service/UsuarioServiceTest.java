package com.legadoseguro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.legadoseguro.dao.ActividadUsuarioRepository;
import com.legadoseguro.dao.AlertaInactividadRepository;
import com.legadoseguro.dao.RolRepository;
import com.legadoseguro.dao.UsuarioRepository;
import com.legadoseguro.dto.RegistroRequest;
import com.legadoseguro.dto.UsuarioResponse;
import com.legadoseguro.model.Rol;
import com.legadoseguro.model.Usuario;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Pruebas unitarias (JUnit 5 + Mockito) del registro y de la administración de cuentas. */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock UsuarioRepository usuarioRepository;
    @Mock RolRepository rolRepository;
    @Mock CodigoService codigos;
    @Mock AuditoriaService auditoria;
    @Mock ActividadUsuarioRepository actividad;
    @Mock AlertaInactividadRepository alertas;

    PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    UsuarioService service;

    @BeforeEach
    void preparar() {
        service = new UsuarioService(usuarioRepository, rolRepository, passwordEncoder, codigos, auditoria, actividad, alertas, null);
    }

    private RegistroRequest solicitud() {
        return new RegistroRequest("Ana", "Pérez", "12345678", "ana@correo.com", "ClaveSegura1", "987654321");
    }

    @Test
    void registrar_guardaLaCuentaPendienteConLaContrasenaCifradaYEnviaElCodigo() {
        when(usuarioRepository.findByCorreoIgnoreCase("ana@correo.com")).thenReturn(Optional.empty());
        when(rolRepository.findByNombre("PROPIETARIO")).thenReturn(Optional.of(new Rol("PROPIETARIO", "x")));
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioResponse respuesta = service.registrar(solicitud());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(captor.capture());
        Usuario guardado = captor.getValue();
        assertNotEquals("ClaveSegura1", guardado.getPasswordHash());
        assertTrue(passwordEncoder.matches("ClaveSegura1", guardado.getPasswordHash()));
        assertEquals("PROPIETARIO", respuesta.rol());
        assertEquals("PENDIENTE", respuesta.estado());
        verify(codigos).enviar(eq("REGISTRO"), eq("ana@correo.com"), any(), anyString());
    }

    @Test
    void registrar_rechazaUnCorreoYaRegistrado() {
        Usuario existente = new Usuario();
        existente.setEstado("ACTIVO");
        when(usuarioRepository.findByCorreoIgnoreCase("ana@correo.com")).thenReturn(Optional.of(existente));

        assertThrows(ReglaNegocioException.class, () -> service.registrar(solicitud()));
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registrar_rechazaUnDniQueYaTieneOtraCuenta() {
        Usuario otraCuenta = new Usuario();
        otraCuenta.setId(7);
        otraCuenta.setEstado("ACTIVO");
        when(usuarioRepository.findByCorreoIgnoreCase("ana@correo.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByDni("12345678")).thenReturn(java.util.List.of(otraCuenta));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () -> service.registrar(solicitud()));
        assertTrue(ex.getMessage().contains("DNI"));
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void verificarRegistro_conCodigoIncorrecto_noActivaLaCuenta() {
        Usuario pendiente = new Usuario();
        pendiente.setCorreo("ana@correo.com");
        pendiente.setEstado("PENDIENTE");
        when(usuarioRepository.findByCorreoIgnoreCase("ana@correo.com")).thenReturn(Optional.of(pendiente));
        when(codigos.validar("REGISTRO", "ana@correo.com", "000000")).thenReturn(false);

        assertThrows(ReglaNegocioException.class, () -> service.verificarRegistro("ana@correo.com", "000000"));
        assertEquals("PENDIENTE", pendiente.getEstado());
    }

    @Test
    void cambiarEstado_elAdministradorNoPuedeDesactivarseASiMismo() {
        Usuario admin = new Usuario();
        admin.setCorreo("admin@legadoseguro.pe");
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(admin));

        assertThrows(ReglaNegocioException.class, () -> service.cambiarEstado(1, "admin@legadoseguro.pe"));
    }
}

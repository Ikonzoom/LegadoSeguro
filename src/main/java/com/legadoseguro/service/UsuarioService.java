package com.legadoseguro.service;

import com.legadoseguro.config.SecurityConfig;
import com.legadoseguro.dao.ActividadUsuarioRepository;
import com.legadoseguro.dao.AlertaInactividadRepository;
import com.legadoseguro.dao.RolRepository;
import com.legadoseguro.dao.UsuarioRepository;
import com.legadoseguro.dto.RegistroRequest;
import com.legadoseguro.dto.UsuarioResponse;
import com.legadoseguro.model.ActividadUsuario;
import com.legadoseguro.model.Rol;
import com.legadoseguro.model.Usuario;
import com.legadoseguro.util.Web;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** M1 — Cuentas: registro con código al correo, ingreso, recuperación de contraseña, perfil y estado. */
@Service
@Transactional
public class UsuarioService {

    /** Quien se registra por su cuenta es dueño de su legado. */
    public static final String ROL_POR_DEFECTO = SecurityConfig.PROPIETARIO;

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final CodigoService codigos;
    private final AuditoriaService auditoria;
    private final ActividadUsuarioRepository actividad;
    private final AlertaInactividadRepository alertas;
    private final ConsultaPeruService reniec;

    public UsuarioService(UsuarioRepository usuarioRepository, RolRepository rolRepository, PasswordEncoder passwordEncoder,
            CodigoService codigos, AuditoriaService auditoria, ActividadUsuarioRepository actividad,
            AlertaInactividadRepository alertas, ConsultaPeruService reniec) {
        this.reniec = reniec;
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.codigos = codigos;
        this.auditoria = auditoria;
        this.actividad = actividad;
        this.alertas = alertas;
    }

    // ---------- Registro ----------

    /** Crea la cuenta en estado PENDIENTE y envía un código al correo para confirmarla. */
    public UsuarioResponse registrar(RegistroRequest request) {
        return UsuarioResponse.desde(crearPendiente(request).usuario());
    }

    /** Registro desde la web: devuelve el código enviado (para el modo demostración sin servidor de correo). */
    public String registrarConCodigo(RegistroRequest request) {
        return crearPendiente(request).codigo();
    }

    private record Alta(Usuario usuario, String codigo) {
    }

    private Alta crearPendiente(RegistroRequest request) {
        String correo = request.correo().trim().toLowerCase();
        var existente = usuarioRepository.findByCorreoIgnoreCase(correo);
        if (existente.isPresent() && !"PENDIENTE".equals(existente.get().getEstado())) {
            throw new ReglaNegocioException("El correo ya está registrado");
        }
        // Un DNI = una sola cuenta (igual que en JS). Un registro PENDIENTE (nunca confirmado) con ese DNI se descarta.
        String dni = request.dni().trim();
        for (Usuario otro : usuarioRepository.findByDni(dni)) {
            if (existente.isPresent() && otro.getId().equals(existente.get().getId())) {
                continue;
            }
            if (!"PENDIENTE".equals(otro.getEstado())) {
                throw new ReglaNegocioException("Ese DNI ya está asociado a una cuenta. Inicia sesión o recupera tu contraseña.");
            }
            borrarPendiente(otro);
        }
        existente.ifPresent(this::borrarPendiente);
        usuarioRepository.flush();
        // RENIEC (apiperu.dev): si está configurado, el DNI debe existir y se usan los nombres oficiales
        String nombres = request.nombres().trim();
        String apellidos = request.apellidos().trim();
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
        Rol rol = rolRepository.findByNombre(ROL_POR_DEFECTO)
                .orElseThrow(() -> new IllegalStateException("No existe el rol " + ROL_POR_DEFECTO));
        Usuario usuario = new Usuario();
        usuario.setRol(rol);
        usuario.setNombres(nombres);
        usuario.setApellidos(apellidos);
        usuario.setDni(dni);
        usuario.setCorreo(correo);
        usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        usuario.setTelefono(request.telefono());
        usuario.setEstado("PENDIENTE");
        usuario.setIpRegistro(Web.ip());
        Usuario guardado;
        try {
            guardado = usuarioRepository.saveAndFlush(usuario);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // índice único ux_usuario_dni: dos registros casi simultáneos con el mismo DNI
            throw new ReglaNegocioException("Ese DNI ya está asociado a una cuenta. Inicia sesión o recupera tu contraseña.");
        }
        String codigo = codigos == null ? null
                : codigos.enviar("REGISTRO", correo, guardado, "Confirma tu correo para activar tu cuenta de LegadoSeguro.");
        return new Alta(guardado, codigo);
    }

    /** Un registro que nunca se confirmó se reemplaza: primero sus códigos y luego la cuenta. */
    private void borrarPendiente(Usuario pendiente) {
        if (codigos != null) {
            codigos.borrarDe(pendiente);
        }
        usuarioRepository.delete(pendiente);
    }

    /** Reenvía el código de registro; devuelve el código (modo demostración). */
    public String reenviarCodigoRegistro(String correo) {
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(StringUtils.trimToEmpty(correo))
                .filter(x -> "PENDIENTE".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("No hay un registro pendiente con ese correo"));
        return codigos.enviar("REGISTRO", u.getCorreo(), u, "Confirma tu correo para activar tu cuenta de LegadoSeguro.");
    }

    /** Activa la cuenta con el código del correo. Devuelve el correo registrado (para iniciar la sesión). */
    public String verificarRegistro(String correo, String codigo) {
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(StringUtils.trimToEmpty(correo))
                .filter(x -> "PENDIENTE".equals(x.getEstado()))
                .orElseThrow(() -> new ReglaNegocioException("No hay un registro pendiente con ese correo"));
        if (!codigos.validar("REGISTRO", u.getCorreo(), codigo)) {
            throw new ReglaNegocioException("El código es incorrecto o ya venció");
        }
        u.setEstado("ACTIVO");
        registrarActividad(u, "REGISTRO");
        auditoria.registrar(u, "REGISTRAR_USUARIO", "usuario", u.getId(), "Cuenta creada y correo confirmado con código");
        return u.getCorreo();
    }

    // ---------- Ingreso ----------

    /** Cada ingreso reinicia el contador de inactividad y resuelve las alertas pendientes. */
    public void registrarIngreso(String correo) {
        usuarioRepository.findByCorreoIgnoreCase(correo).ifPresent(u -> {
            registrarActividad(u, "INICIO_SESION");
            alertas.findByEstado("ENVIADA").stream().filter(a -> a.getUsuario().getId().equals(u.getId()))
                    .forEach(a -> a.setEstado("RESUELTA"));
        });
    }

    private void registrarActividad(Usuario u, String evento) {
        ActividadUsuario a = new ActividadUsuario();
        a.setUsuario(u);
        a.setTipoEvento(evento);
        a.setIpOrigen(Web.ip());
        actividad.save(a);
    }

    // ---------- Recuperar contraseña ----------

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
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(StringUtils.trimToEmpty(correo))
                .filter(x -> "ACTIVO".equals(x.getEstado())).orElse(null);
        if (u == null || !codigos.validar("RECUPERACION", u.getCorreo(), codigo)) {
            throw new ReglaNegocioException("El código es incorrecto o ya venció");
        }
        u.setPasswordHash(passwordEncoder.encode(password));
        auditoria.registrar(u, "RESTABLECER_PASSWORD", "usuario", u.getId(), "Contraseña restablecida con un código enviado al correo");
    }

    // ---------- Perfil ----------

    public void editarPerfil(Usuario u, String nombres, String apellidos, String correo, String telefono) {
        String n = StringUtils.trimToEmpty(nombres);
        String a = StringUtils.trimToEmpty(apellidos);
        String c = StringUtils.trimToEmpty(correo).toLowerCase();
        if (n.isEmpty() || a.isEmpty() || c.isEmpty() || n.length() > 100 || a.length() > 100 || c.length() > 150) {
            throw new ReglaNegocioException("Nombres, apellidos y correo son obligatorios");
        }
        if (!c.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ReglaNegocioException("El correo no es válido");
        }
        String t = StringUtils.trimToNull(telefono);
        if (t == null || !t.matches("\\d{9}")) {
            throw new ReglaNegocioException("Ingresa tu celular de 9 dígitos");
        }
        usuarioRepository.findByCorreoIgnoreCase(c).filter(x -> !x.getId().equals(u.getId())).ifPresent(x -> {
            throw new ReglaNegocioException("Ese correo ya está en uso");
        });
        Usuario db = usuarioRepository.findById(u.getId()).orElseThrow();
        db.setNombres(n);
        db.setApellidos(a);
        db.setCorreo(c);
        db.setTelefono(t);
        auditoria.registrar(db, "EDITAR_PERFIL", "usuario", db.getId(), "Datos del perfil actualizados");
    }

    public void cambiarPassword(Usuario u, String actual, String nueva) {
        if (StringUtils.isAnyBlank(actual, nueva)) {
            throw new ReglaNegocioException("Ingresa tu contraseña actual y la nueva");
        }
        if (nueva.length() < 8 || nueva.length() > 72) {
            throw new ReglaNegocioException("La nueva contraseña debe tener entre 8 y 72 caracteres");
        }
        Usuario db = usuarioRepository.findById(u.getId()).orElseThrow();
        if (!passwordEncoder.matches(actual, db.getPasswordHash())) {
            throw new ReglaNegocioException("La contraseña actual es incorrecta");
        }
        db.setPasswordHash(passwordEncoder.encode(nueva));
        auditoria.registrar(db, "CAMBIAR_PASSWORD", "usuario", db.getId(), "Contraseña cambiada desde el perfil");
    }

    // ---------- Consultas y administración ----------

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAllByOrderByFechaRegistroDesc().stream().map(UsuarioResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public List<Usuario> todos() {
        return usuarioRepository.findAllByOrderByFechaRegistroDesc();
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorCorreo(String correo) {
        return usuarioRepository.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));
    }

    /** El administrador activa o desactiva una cuenta; no puede desactivar la suya. */
    public UsuarioResponse cambiarEstado(Integer idUsuario, String correoAdmin) {
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new ReglaNegocioException("Usuario no encontrado"));
        if (usuario.getCorreo().equalsIgnoreCase(correoAdmin)) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta");
        }
        usuario.setEstado("ACTIVO".equals(usuario.getEstado()) ? "INACTIVO" : "ACTIVO");
        Usuario admin = usuarioRepository.findByCorreoIgnoreCase(correoAdmin).orElse(null);
        boolean activo = "ACTIVO".equals(usuario.getEstado());
        if (auditoria != null) {
            auditoria.registrar(admin, activo ? "ACTIVAR_USUARIO" : "DESACTIVAR_USUARIO", "usuario", usuario.getId(),
                    "Cuenta de " + usuario.getCorreo() + (activo ? " activada" : " desactivada") + " por el administrador");
        }
        return UsuarioResponse.desde(usuario);
    }
}

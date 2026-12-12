package com.legadoseguro.controller;

import com.legadoseguro.config.SecurityConfig;
import com.legadoseguro.dao.PlanRepository;
import com.legadoseguro.dto.RegistroForm;
import com.legadoseguro.security.JwtService;
import com.legadoseguro.security.SesionJwt;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import com.legadoseguro.service.MonitoreoService;
import com.legadoseguro.service.ReglaNegocioException;
import com.legadoseguro.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** M1 — Inicio de sesión, registro con código, recuperación de contraseña y enlace "sigo aquí". */
@Controller
public class LoginController {

    private final UsuarioService usuarioService;
    private final MonitoreoService monitoreo;
    private final Demo demo;
    private final AuthenticationManager autenticador;
    private final SesionJwt sesion;
    private final PlanRepository planes;

    public LoginController(UsuarioService usuarioService, MonitoreoService monitoreo, Demo demo,
            AuthenticationManager autenticador, SesionJwt sesion, PlanRepository planes) {
        this.usuarioService = usuarioService;
        this.monitoreo = monitoreo;
        this.demo = demo;
        this.autenticador = autenticador;
        this.sesion = sesion;
        this.planes = planes;
    }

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
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_BENEFICIARIO"))) {
            return "redirect:/portal";
        }
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_VALIDADOR"))) {
            return "redirect:/validador";
        }
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login(Authentication auth) {
        return conSesion(auth) ? "redirect:/" : "login";
    }

    /** Verifica correo y contraseña (BCrypt), emite el JWT y lo guarda en la cookie HttpOnly. */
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

    /** Revoca el JWT y borra la cookie. */
    @PostMapping("/logout")
    public String salir(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        sesion.cerrar(auth, request, response);
        return "redirect:/login?salio";
    }

    @GetMapping("/terminos")
    public String terminos() {
        return "terminos";
    }

    @GetMapping("/privacidad")
    public String privacidad() {
        return "privacidad";
    }

    // ---------- Registro ----------

    @GetMapping("/registro")
    public String registro(Model model, Authentication auth) {
        if (conSesion(auth)) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("form") RegistroForm form, BindingResult errores, RedirectAttributes flash) {
        if (errores.hasErrors()) {
            return "registro";
        }
        try {
            demo.codigo(flash, usuarioService.registrarConCodigo(form.aSolicitud()), form.getCorreo());
        } catch (ReglaNegocioException ex) {
            // El mensaje se muestra junto al campo al que se refiere (DNI o correo)
            errores.rejectValue(ex.getMessage().contains("DNI") ? "dni" : "correo", "duplicado", ex.getMessage());
            return "registro";
        }
        flash.addAttribute("correo", form.getCorreo().trim().toLowerCase());
        return "redirect:/registro/verificar";
    }

    @GetMapping("/registro/verificar")
    public String verificar(@RequestParam String correo, Model model) {
        model.addAttribute("correo", correo);
        return "registro-verificar";
    }

    /** Con el código correcto la cuenta queda activa y la sesión se inicia sola (como en JS): no se piden los datos otra vez. */
    @PostMapping("/registro/verificar")
    public String confirmar(@RequestParam String correo, @RequestParam String codigo, RedirectAttributes flash,
            HttpServletRequest request, HttpServletResponse response) {
        String registrado;
        try {
            registrado = usuarioService.verificarRegistro(correo, codigo);
        } catch (ReglaNegocioException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            flash.addAttribute("correo", correo);
            return "redirect:/registro/verificar";
        }
        usuarioService.registrarIngreso(registrado);
        sesion.iniciar(registrado, UsuarioService.ROL_POR_DEFECTO, JwtService.DURACION_CUENTA, request, response);
        flash.addFlashAttribute("exito", "¡Bienvenido a LegadoSeguro! Tu cuenta quedó activa.");
        return "redirect:/dashboard";
    }

    @PostMapping("/registro/reenviar")
    public String reenviar(@RequestParam String correo, RedirectAttributes flash) {
        demo.codigo(flash, usuarioService.reenviarCodigoRegistro(correo), correo);
        flash.addFlashAttribute("exito", "Te enviamos un código nuevo");
        flash.addAttribute("correo", correo);
        return "redirect:/registro/verificar";
    }

    // ---------- Recuperar contraseña ----------

    @GetMapping("/recuperar")
    public String recuperar() {
        return "recuperar";
    }

    @PostMapping("/recuperar")
    public String solicitar(@RequestParam String correo, RedirectAttributes flash) {
        demo.codigo(flash, usuarioService.solicitarRecuperacion(correo), correo);
        flash.addFlashAttribute("exito", "Si el correo está registrado, te enviamos un código");
        flash.addAttribute("correo", correo.trim().toLowerCase());
        return "redirect:/recuperar/restablecer";
    }

    @GetMapping("/recuperar/restablecer")
    public String restablecerForm(@RequestParam String correo, Model model) {
        model.addAttribute("correo", correo);
        return "recuperar-restablecer";
    }

    @PostMapping("/recuperar/restablecer")
    public String restablecer(@RequestParam String correo, @RequestParam String codigo, @RequestParam String password,
            RedirectAttributes flash) {
        try {
            usuarioService.restablecer(correo, codigo, password);
        } catch (ReglaNegocioException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            flash.addAttribute("correo", correo);
            return "redirect:/recuperar/restablecer";
        }
        return "redirect:/login?restablecida";
    }

    // ---------- Sigo aquí ----------

    @GetMapping("/sigo-aqui")
    public String sigoAqui(@RequestParam(name = "t", required = false) String token, Model model) {
        model.addAttribute("token", token);
        return "sigo-aqui";
    }

    @PostMapping("/sigo-aqui")
    public String confirmarSigoAqui(@RequestParam("t") String token, Model model) {
        try {
            model.addAttribute("exito", monitoreo.sigoAqui(token));
        } catch (ReglaNegocioException ex) {
            model.addAttribute("error", ex.getMessage());
        }
        return "sigo-aqui";
    }

    private static boolean conSesion(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}

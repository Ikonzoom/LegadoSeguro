package com.legadoseguro.config;

import com.legadoseguro.dao.*;
import com.legadoseguro.model.*;
import com.legadoseguro.service.GuiaLegalSemilla;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Datos semilla (los mismos de LegadoSeguro JS): roles, tipos de activo, bancos, documentos, planes, guías legales
 * y series de comprobantes. Solo se cargan si la tabla está vacía, así que se puede arrancar las veces que sea.
 * Con {@code legadoseguro.demo.habilitado=true} también crea cuentas y datos de demostración.
 */
@Configuration
public class DatosIniciales {

    private static final Logger log = LoggerFactory.getLogger(DatosIniciales.class);

    @Bean
    CommandLineRunner sembrarDatos(RolRepository roles, UsuarioRepository usuarios, TipoActivoRepository tipos,
            EntidadFinancieraRepository entidades, RequisitoDocumentalRepository requisitos, PlanRepository planes,
            GuiaLegalRepository guias, ComprobanteSerieRepository series, ActivoDigitalRepository activos,
            BeneficiarioRepository beneficiarios, ActivoBeneficiarioRepository asignaciones,
            ReglaLiberacionRepository reglas, ValidadorExternoRepository validadores, PasswordEncoder encoder,
            com.legadoseguro.util.Cifrado cifrado, TransactionTemplate tx,
            @Value("${legadoseguro.demo.habilitado:true}") boolean demo,
            @Value("${legadoseguro.demo.password:Demo2026!}") String passwordDemo) {
        return args -> tx.executeWithoutResult(estado -> {
            if (roles.count() == 0) {
                roles.saveAll(List.of(
                        new Rol(SecurityConfig.PROPIETARIO, "Persona que registra su legado digital"),
                        new Rol(SecurityConfig.BENEFICIARIO, "Heredero designado"),
                        new Rol(SecurityConfig.ADMINISTRADOR, "Gestiona la plataforma")));
            }
            if (tipos.count() == 0) {
                String guiaTarjeta = "Indica la app o el banco para gestionarla y qué hacer con ella (cancelarla, pagar la deuda...).";
                tipos.saveAll(List.of(
                        tipo("Red social", "BAJA", false, false, false,
                                "Indica el usuario, la contraseña y qué hacer con la cuenta (cerrarla, conservarla en recuerdo...)."),
                        tipo("Correo electrónico", "BAJA", false, false, false,
                                "Indica el correo, su contraseña y el celular de recuperación (con su clave de desbloqueo)."),
                        tipo("Cuenta bancaria", "FINANCIERA", true, false, false,
                                "Indica en qué agencia o app se gestiona, qué clave usa y quién conoce los datos de acceso."),
                        tipo("Billetera de cripto", "FINANCIERA", false, false, false,
                                "Indica dónde está guardada la frase de recuperación y qué billetera o plataforma se usa."),
                        tipo("Tarjeta de crédito", "FINANCIERA", true, true, true, guiaTarjeta),
                        tipo("Tarjeta de débito", "FINANCIERA", true, true, false, guiaTarjeta)));
            }
            if (entidades.count() == 0) {
                for (String n : List.of("BCP", "BBVA", "Interbank", "Scotiabank", "Banco de la Nación", "Banco Pichincha",
                        "BanBif", "Mibanco", "Caja Cusco", "Caja Arequipa", "Caja Huancayo", "Caja Piura", "Caja Trujillo",
                        "Caja Sullana", "CMR Falabella", "Banco Ripley", "Diners Club", "American Express")) {
                    EntidadFinanciera e = new EntidadFinanciera();
                    e.setNombre(n);
                    entidades.save(e);
                }
            }
            if (requisitos.count() == 0) {
                Map<String, TipoActivo> t = Map.of(
                        "banco", tipos.findAll().stream().filter(x -> x.getNombre().equals("Cuenta bancaria")).findFirst().orElseThrow(),
                        "credito", tipos.findAll().stream().filter(x -> x.getNombre().equals("Tarjeta de crédito")).findFirst().orElseThrow(),
                        "debito", tipos.findAll().stream().filter(x -> x.getNombre().equals("Tarjeta de débito")).findFirst().orElseThrow(),
                        "cripto", tipos.findAll().stream().filter(x -> x.getNombre().equals("Billetera de cripto")).findFirst().orElseThrow());
                requisitos.saveAll(List.of(
                        requisito("Copia del DNI del heredero", "Copia legible del DNI vigente de quien recibe el legado.", true, Set.of()),
                        requisito("Certificado de defunción del titular", "Acta o certificado de defunción de la persona que dejó el legado.", true, Set.of()),
                        requisito("Partida de nacimiento o de matrimonio", "Documento que acredita el parentesco con el titular.", false,
                                Set.of(t.get("banco"), t.get("credito"), t.get("debito"), t.get("cripto"))),
                        requisito("Carta poder notarial", "Solo si el heredero actúa mediante un representante.", false,
                                Set.of(t.get("banco"), t.get("credito"), t.get("debito"))),
                        requisito("Declaratoria de herederos o testamento", "Necesaria para reclamar activos financieros.", false,
                                Set.of(t.get("banco"), t.get("credito"), t.get("debito"), t.get("cripto"))),
                        requisito("Estado de cuenta reciente", "Último estado de cuenta, para identificar la cuenta y el saldo.", false,
                                Set.of(t.get("banco")))));
            }
            if (planes.count() == 0) {
                // Los mismos tres planes de LegadoSeguro JS
                planes.saveAll(List.of(plan("Básico", "FREE", "0.00", "Gratis. 1 heredero", 1),
                        plan("Premium", "PREMIUM", "9.90", "Hasta 2 herederos", 2),
                        plan("Familiar", "PREMIUM", "19.90", "Herederos ilimitados", null)));
            }
            if (series.count() == 0) {
                series.saveAll(List.of(serie("B001", "BOLETA"), serie("F001", "FACTURA")));
            }
            if (guias.count() == 0) {
                guias.saveAll(List.of(
                        guia(GuiaLegalSemilla.HEREDEROS_INFORMADOS, "La SBS ofrece el servicio gratuito «Herederos Informados»:"
                                + " con el DNI del heredero y el acta de defunción puedes saber en qué bancos, cajas y financieras"
                                + " tenía cuentas, depósitos o deudas el titular. Se solicita por la Plataforma Virtual de la SBS"
                                + " o en sus oficinas. LegadoSeguro no entrega accesos financieros: esta guía te orienta para"
                                + " reclamarlos por la vía legal."),
                        guia(GuiaLegalSemilla.CUENTA_BANCARIA, "Para cobrar el saldo de una cuenta del titular fallecido necesitas:"
                                + " 1) el acta o certificado de defunción; 2) la sucesión intestada inscrita en SUNARP (si no hubo"
                                + " testamento) o el testamento inscrito; 3) los DNI de los herederos. Con eso acudes a la entidad"
                                + " financiera indicada. Si son varios herederos, el banco pide que se presenten todos o un poder"
                                + " notarial. Ley de Sucesiones (Código Civil, Libro IV)."),
                        guia(GuiaLegalSemilla.TARJETAS, "Comunica el fallecimiento a la entidad emisora para bloquear las"
                                + " tarjetas. La deuda de una tarjeta de crédito se paga con los bienes de la herencia y no con el"
                                + " patrimonio propio de los herederos (art. 661 del Código Civil). Muchas tarjetas tienen un seguro"
                                + " de desgravamen que cancela la deuda: pide a la entidad que lo active presentando el acta de defunción."),
                        guia(GuiaLegalSemilla.CRIPTO, "Las criptomonedas solo se recuperan con la frase de recuperación (semilla) o"
                                + " las claves privadas. Si están en una plataforma de intercambio (exchange), escribe a su soporte con"
                                + " el acta de defunción y la sucesión intestada o el testamento. Nunca compartas la frase de recuperación"
                                + " con terceros.")));
            }
            cargarGuiaAsistente(guias);
            if (demo && usuarios.count() == 0) {
                sembrarDemo(roles, usuarios, tipos, entidades, activos, beneficiarios, asignaciones, reglas, validadores,
                        encoder.encode(passwordDemo), cifrado);
                log.info("Cuentas de demostración creadas: admin@legadoseguro.pe y propietario@legadoseguro.pe (clave: legadoseguro.demo.password)");
            }
        });
    }

    /** Preguntas frecuentes del asistente virtual (las mismas de LegadoSeguro JS, migración 024). */
    private static void cargarGuiaAsistente(GuiaLegalRepository guias) {
        try (var in = DatosIniciales.class.getResourceAsStream("/datos/guia-asistente.txt")) {
            if (in == null) {
                return;
            }
            String texto = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String bloque : texto.split("(?m)^### ")) {
                String[] lineas = bloque.strip().split("\\R", 3);
                if (lineas.length < 3) {
                    continue;
                }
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
            }
        } catch (java.io.IOException e) {
            log.warn("No se pudo cargar la guía del asistente: {}", e.getMessage());
        }
    }

    private void sembrarDemo(RolRepository roles, UsuarioRepository usuarios, TipoActivoRepository tipos,
            EntidadFinancieraRepository entidades, ActivoDigitalRepository activos, BeneficiarioRepository beneficiarios,
            ActivoBeneficiarioRepository asignaciones, ReglaLiberacionRepository reglas,
            ValidadorExternoRepository validadores, String hash, com.legadoseguro.util.Cifrado cifrado) {
        usuarios.save(usuario(roles, SecurityConfig.ADMINISTRADOR, "Admin", "LegadoSeguro", "70987654", "admin@legadoseguro.pe", hash));
        Usuario p = usuarios.save(usuario(roles, SecurityConfig.PROPIETARIO, "Katheryn", "Pardo Acosta", "70123456",
                "propietario@legadoseguro.pe", hash));
        Map<String, TipoActivo> t = new java.util.HashMap<>();
        tipos.findAll().forEach(x -> t.put(x.getNombre(), x));
        ActivoDigital face = activos.save(activo(p, t.get("Red social"), "Facebook personal", "Cuenta con fotos familiares", null, cifrado));
        ActivoDigital gmail = activos.save(activo(p, t.get("Correo electrónico"), "Gmail principal", "Correo personal y de trabajo", null, cifrado));
        ActivoDigital ahorro = activo(p, t.get("Cuenta bancaria"), "Cuenta de ahorros", "Cuenta sueldo",
                entidades.findAll().stream().filter(e -> e.getNombre().equals("BCP")).findFirst().orElse(null), cifrado);
        ahorro.setRegistrarMonto(true);
        ahorro.setMoneda("PEN");
        ahorro.setMontoCifrado(cifrado.cifrar("1500.00"));
        activos.save(ahorro);
        Beneficiario lucia = beneficiarios.save(heredero(p, "Lucía", "Ramírez Torres", "70112233", "lucia@legadoseguro.pe", "Hijo/a"));
        Beneficiario rosa = beneficiarios.save(heredero(p, "Rosa", "Torres Vega", "07889900", "rosa@legadoseguro.pe", "Esposo/a"));
        asignaciones.save(asignacion(face, lucia));
        asignaciones.save(asignacion(gmail, lucia));
        asignaciones.save(asignacion(ahorro, rosa));
        ReglaLiberacion r = new ReglaLiberacion();
        r.setUsuario(p);
        r.setDiasInactividad(90);
        r.setDiasGracia(7);
        r.setMinConfirmaciones(1);
        r.setDiasPeriodoEspera(7);
        r.setRequiereValidador(true);
        reglas.save(r);
        ValidadorExterno v = new ValidadorExterno();
        v.setPropietario(p);
        v.setNombres("Jorge Notario Ríos");
        v.setCorreo("validador@legadoseguro.pe");
        validadores.save(v);
    }

    private static TipoActivo tipo(String nombre, String sens, boolean entidad, boolean tarjeta, boolean credito, String guia) {
        TipoActivo t = new TipoActivo();
        t.setNombre(nombre);
        t.setCategoriaSensibilidad(sens);
        t.setRequiereEntidad(entidad);
        t.setEsTarjeta(tarjeta);
        t.setEsCredito(credito);
        t.setGuiaIndicaciones(guia);
        return t;
    }

    private static RequisitoDocumental requisito(String nombre, String desc, boolean obligatorio, Set<TipoActivo> tipos) {
        RequisitoDocumental r = new RequisitoDocumental();
        r.setNombre(nombre);
        r.setDescripcion(desc);
        r.setObligatorio(obligatorio);
        r.getTipos().addAll(tipos);
        return r;
    }

    private static Plan plan(String nombre, String tipo, String precio, String desc, Integer limite) {
        Plan p = new Plan();
        p.setNombre(nombre);
        p.setTipo(tipo);
        p.setPrecio(new BigDecimal(precio));
        p.setDescripcion(desc);
        p.setLimiteHerederos(limite);
        return p;
    }

    private static ComprobanteSerie serie(String serie, String tipo) {
        ComprobanteSerie s = new ComprobanteSerie();
        s.setSerie(serie);
        s.setTipo(tipo);
        return s;
    }

    private static GuiaLegal guia(String tema, String contenido) {
        GuiaLegal g = new GuiaLegal();
        g.setTema(tema);
        g.setContenido(contenido);
        return g;
    }

    private static Usuario usuario(RolRepository roles, String rol, String nombres, String apellidos, String dni,
            String correo, String hash) {
        Usuario u = new Usuario();
        u.setRol(roles.findByNombre(rol).orElseThrow());
        u.setNombres(nombres);
        u.setApellidos(apellidos);
        u.setDni(dni);
        u.setCorreo(correo);
        u.setPasswordHash(hash);
        return u;
    }

    private static ActivoDigital activo(Usuario u, TipoActivo tipo, String nombre, String desc, EntidadFinanciera e,
            com.legadoseguro.util.Cifrado cifrado) {
        ActivoDigital a = new ActivoDigital();
        a.setUsuario(u);
        a.setTipo(tipo);
        a.setNombre(nombre);
        a.setDescripcion(cifrado.cifrar(desc));
        a.setEntidad(e);
        return a;
    }

    private static Beneficiario heredero(Usuario p, String nombres, String apellidos, String dni, String correo, String parentesco) {
        Beneficiario b = new Beneficiario();
        b.setPropietario(p);
        b.setNombres(nombres);
        b.setApellidos(apellidos);
        b.setDni(dni);
        b.setCorreo(correo);
        b.setParentesco(parentesco);
        return b;
    }

    private static ActivoBeneficiario asignacion(ActivoDigital a, Beneficiario b) {
        ActivoBeneficiario ab = new ActivoBeneficiario();
        ab.setActivo(a);
        ab.setBeneficiario(b);
        return ab;
    }
}

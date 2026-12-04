package com.legadoseguro.service;

import com.legadoseguro.dao.SuscripcionPushRepository;
import com.legadoseguro.model.SuscripcionPush;
import com.legadoseguro.model.Usuario;
import java.security.Security;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Subscription;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Notificaciones push de la app instalable: avisos que llegan al celular o a la computadora aunque la app esté cerrada.
 * Se firman con las claves VAPID del .env (las mismas de LegadoSeguro JS); sin ellas, todo funciona igual pero sin push.
 */
@Service
public class NotificacionPushService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionPushService.class);

    private final SuscripcionPushRepository repo;
    private final String clavePublica;
    private final PushService push;
    private final ExecutorService envios = Executors.newVirtualThreadPerTaskExecutor();
    private final JsonMapper json = JsonMapper.builder().build();

    public NotificacionPushService(SuscripcionPushRepository repo, @Value("${VAPID_PUBLIC_KEY:}") String publica,
            @Value("${VAPID_PRIVATE_KEY:}") String privada, @Value("${VAPID_SUBJECT:mailto:soporte@legadoseguro.pe}") String asunto) {
        this.repo = repo;
        PushService p = null;
        if (!publica.isBlank() && !privada.isBlank()) {
            try {
                if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                    Security.addProvider(new BouncyCastleProvider());
                }
                p = new PushService(publica, privada, asunto);
            } catch (Exception e) {
                log.error("Notificaciones push desactivadas, claves VAPID inválidas: {}", e.getMessage());
            }
        }
        this.push = p;
        this.clavePublica = p == null ? null : publica;
    }

    public String clavePublica() {
        return clavePublica;
    }

    /** Guarda el dispositivo; si ya existía (el mismo navegador), pasa a ser de quien se suscribió ahora. */
    @Transactional
    public void suscribir(Usuario usuario, String correoHeredero, String endpoint, String p256dh, String auth) {
        if (endpoint == null || !endpoint.matches("^https://\\S{10,800}$") || p256dh == null || auth == null
                || p256dh.length() > 200 || auth.length() > 100) {
            throw new ReglaNegocioException("La suscripción del navegador no es válida");
        }
        SuscripcionPush s = repo.findByEndpoint(endpoint).orElseGet(SuscripcionPush::new);
        s.setEndpoint(endpoint);
        s.setP256dh(p256dh);
        s.setAuth(auth);
        s.setUsuario(usuario);
        s.setCorreoHeredero(usuario == null ? correoHeredero : null);
        repo.save(s);
    }

    @Transactional
    public void quitar(String endpoint) {
        repo.findByEndpoint(endpoint).ifPresent(repo::delete);
    }

    /** Devuelve a cuántos dispositivos se envió. */
    public int aUsuario(Usuario u, String titulo, String cuerpo, String url) {
        return enviar(repo.findByUsuarioId(u.getId()), titulo, cuerpo, url);
    }

    /** Devuelve a cuántos dispositivos se envió. */
    public int aHeredero(String correo, String titulo, String cuerpo, String url) {
        return enviar(repo.findByCorreoHerederoIgnoreCase(correo), titulo, cuerpo, url);
    }

    /** Nunca lanza error: si el push falla, el correo y la bandeja ya tienen el aviso. Borra los dispositivos dados de baja. */
    private int enviar(List<SuscripcionPush> destinos, String titulo, String cuerpo, String url) {
        if (push == null || destinos.isEmpty()) {
            return 0;
        }
        String texto = cuerpo.length() > 180 ? cuerpo.substring(0, 177) + "..." : cuerpo;
        String datos = json.writeValueAsString(Map.of("title", titulo.replaceFirst("^LegadoSeguro: ", ""), "body", texto, "url", url));
        for (SuscripcionPush s : destinos) {
            String endpoint = s.getEndpoint();
            Subscription sub = new Subscription(endpoint, new Subscription.Keys(s.getP256dh(), s.getAuth()));
            envios.submit(() -> {
                try {
                    int estado = push.send(new Notification(sub, datos)).getStatusLine().getStatusCode();
                    if (estado == 404 || estado == 410) {
                        quitar(endpoint);
                    }
                } catch (Exception e) {
                    log.warn("No se pudo enviar el push: {}", e.getMessage());
                }
            });
        }
        return destinos.size();
    }
}

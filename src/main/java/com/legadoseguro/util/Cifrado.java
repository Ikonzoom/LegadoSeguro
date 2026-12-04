package com.legadoseguro.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifrado AES-256-GCM de los datos sensibles (descripción, montos, indicaciones, mensajes, selfie).
 * Mismo formato que LegadoSeguro JS: {@code enc:<iv_base64>:<tag_base64>:<cifrado_base64>}, clave = SHA-256 de la frase.
 */
@Component
public class Cifrado {

    private static final Logger log = LoggerFactory.getLogger(Cifrado.class);
    private static final String PREFIJO = "enc:";
    private static final int IV = 12;
    private static final int TAG = 16;

    private final SecretKeySpec clave;
    private final SecureRandom azar = new SecureRandom();

    public Cifrado(@Value("${legadoseguro.cifrado.clave:}") String frase) throws Exception {
        if (frase == null || frase.isBlank()) {
            log.warn("Falta legadoseguro.cifrado.clave (variable ENCRYPTION_KEY): se usa una clave solo para desarrollo");
            frase = "clave-de-cifrado-solo-para-desarrollo";
        }
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(frase.getBytes(StandardCharsets.UTF_8));
        this.clave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV];
            azar.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(TAG * 8, iv));
            byte[] salida = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            byte[] dato = Arrays.copyOfRange(salida, 0, salida.length - TAG);
            byte[] tag = Arrays.copyOfRange(salida, salida.length - TAG, salida.length);
            Base64.Encoder b64 = Base64.getEncoder();
            return PREFIJO + b64.encodeToString(iv) + ":" + b64.encodeToString(tag) + ":" + b64.encodeToString(dato);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo cifrar", e);
        }
    }

    public String descifrar(String guardado) {
        if (guardado == null || !guardado.startsWith(PREFIJO)) {
            return guardado; // dato antiguo en texto plano
        }
        try {
            String[] p = guardado.substring(PREFIJO.length()).split(":");
            Base64.Decoder b64 = Base64.getDecoder();
            byte[] iv = b64.decode(p[0]);
            byte[] tag = b64.decode(p[1]);
            byte[] dato = b64.decode(p[2]);
            byte[] entrada = new byte[dato.length + tag.length];
            System.arraycopy(dato, 0, entrada, 0, dato.length);
            System.arraycopy(tag, 0, entrada, dato.length, tag.length);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(TAG * 8, iv));
            return new String(c.doFinal(entrada), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo descifrar el dato", e);
        }
    }

    /** SHA-256 en hexadecimal (tokens de un solo uso: se guarda la huella, nunca el token). */
    public static String sha256(String texto) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Token aleatorio de 32 bytes en hexadecimal (64 caracteres). */
    public String tokenAleatorio() {
        byte[] b = new byte[32];
        azar.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) {
            sb.append(String.format("%02x", x));
        }
        return sb.toString();
    }
}

package com.legadoseguro.service;

/**
 * Se lanza cuando una operación viola una regla del negocio (correo repetido, límite del plan, etc.).
 * El controlador web la muestra como mensaje en la pantalla; el controlador REST la convierte en 409.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}

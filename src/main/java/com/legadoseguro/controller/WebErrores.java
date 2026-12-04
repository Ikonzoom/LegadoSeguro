package com.legadoseguro.controller;

import com.legadoseguro.service.ReglaNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;

/** Si una regla de negocio falla en una página, vuelve a la página anterior y muestra el mensaje. */
@ControllerAdvice(annotations = Controller.class)
public class WebErrores {

    @ExceptionHandler(ReglaNegocioException.class)
    public String reglaNegocio(ReglaNegocioException ex, HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request).put("error", ex.getMessage());
        String volver = request.getHeader("Referer");
        if (volver == null || volver.isBlank()) {
            volver = request.getContextPath() + "/";
        }
        return "redirect:" + volver;
    }
}

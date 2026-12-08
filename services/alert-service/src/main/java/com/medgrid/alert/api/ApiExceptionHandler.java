package com.medgrid.alert.api;

import org.slf4j.MDC;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.NoSuchElementException;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    ProblemDetail introuvable(NoSuchElementException ex) { return pb(HttpStatus.NOT_FOUND, "Introuvable", ex.getMessage()); }

    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail statut(IllegalStateException ex) { return pb(HttpStatus.CONFLICT, "Statut incompatible", ex.getMessage()); }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalide(IllegalArgumentException ex) { return pb(HttpStatus.BAD_REQUEST, "Données invalides", ex.getMessage()); }

    private ProblemDetail pb(HttpStatus s, String titre, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(s, detail);
        pd.setTitle(titre);
        pd.setProperty("traceId", MDC.get("traceId"));
        return pd;
    }
}
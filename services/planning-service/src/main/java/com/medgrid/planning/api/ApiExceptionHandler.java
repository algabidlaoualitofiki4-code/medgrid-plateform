package com.medgrid.planning.api;

import com.medgrid.planning.exception.*;
import org.slf4j.MDC;
import org.springframework.http.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CreneauIntrouvableException.class)
    ProblemDetail introuvable(CreneauIntrouvableException ex) {
        return probleme(HttpStatus.NOT_FOUND, "Créneau introuvable", ex.getMessage());
    }

    @ExceptionHandler(RendezVousIntrouvableException.class)
    ProblemDetail rdvIntrouvable(RendezVousIntrouvableException ex) {
        return probleme(HttpStatus.NOT_FOUND, "Rendez-vous introuvable", ex.getMessage());
    }

    @ExceptionHandler(StatutIncompatibleException.class)
    ProblemDetail statutIncompatible(StatutIncompatibleException ex) {
        return probleme(HttpStatus.CONFLICT, "Statut incompatible", ex.getMessage());
    }

    @ExceptionHandler({CreneauDejaPrisException.class, ObjectOptimisticLockingFailureException.class})
    ProblemDetail conflit(Exception ex) {
        return probleme(HttpStatus.CONFLICT, "Créneau indisponible",
                ex instanceof CreneauDejaPrisException ? ex.getMessage()
                        : "Le créneau vient d'être modifié, réessayez.");
    }

    @ExceptionHandler(MedecinIntrouvableException.class)
    ProblemDetail medecinIntrouvable(MedecinIntrouvableException ex) {
        return probleme(HttpStatus.NOT_FOUND, "Médecin introuvable", ex.getMessage());
    }

    @ExceptionHandler(CreneauChevauchantException.class)
    ProblemDetail chevauchement(CreneauChevauchantException ex) {
        return probleme(HttpStatus.CONFLICT, "Chevauchement de créneau", ex.getMessage());
    }

    @ExceptionHandler(DonneesInvalidesException.class)
    ProblemDetail donneesInvalides(DonneesInvalidesException ex) {
        return probleme(HttpStatus.BAD_REQUEST, "Données invalides", ex.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail pd = probleme(HttpStatus.BAD_REQUEST, "Validation échouée", "Requête invalide");
        pd.setProperty("errors", ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + " : " + e.getDefaultMessage()).toList());
        return ResponseEntity.badRequest().body(pd);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> r = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (r != null && r.getBody() instanceof ProblemDetail pd) {
            pd.setProperty("traceId", MDC.get("traceId"));
        }
        return r;
    }

    private ProblemDetail probleme(HttpStatus status, String titre, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(titre);
        pd.setProperty("traceId", MDC.get("traceId"));
        return pd;
    }
}

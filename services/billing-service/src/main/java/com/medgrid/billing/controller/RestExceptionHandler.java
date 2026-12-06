package com.medgrid.billing.controller;

import com.medgrid.billing.exception.InvalidInvoiceOperationException;
import com.medgrid.billing.exception.InvoiceAlreadyExistsException;
import com.medgrid.billing.exception.InvoiceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(InvoiceNotFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(
            InvoiceNotFoundException ex, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Invoice not found", ex.getMessage(), request);
    }

    @ExceptionHandler({
            InvalidInvoiceOperationException.class,
            InvoiceAlreadyExistsException.class,
            DataIntegrityViolationException.class,
            OptimisticLockingFailureException.class
    })
    public ResponseEntity<ProblemDetail> conflict(Exception ex, HttpServletRequest request) {
        String detail =
                ex instanceof InvalidInvoiceOperationException || ex instanceof InvoiceAlreadyExistsException
                        ? ex.getMessage()
                        : "Conflicting or concurrent modification, please retry";
        return problem(HttpStatus.CONFLICT, "Business conflict", detail, request);
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatus status, String title, String detail, HttpServletRequest request) {
        String correlationId = request.getHeader("X-Correlation-Id");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://medgrid.example/errors/" + status.name().toLowerCase()));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("traceId", correlationId != null ? correlationId : UUID.randomUUID().toString());
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
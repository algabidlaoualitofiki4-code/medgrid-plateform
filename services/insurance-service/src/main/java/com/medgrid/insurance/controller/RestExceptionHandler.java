package com.medgrid.insurance.controller;

import com.medgrid.insurance.exception.InsuranceFaultException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(InsuranceFaultException.class)
    public ResponseEntity<ProblemDetail> handle(
            InsuranceFaultException ex, HttpServletRequest request) {
        HttpStatus status =
                switch (ex.getCode()) {
                    case INVALID_POLICY, INVALID_CLAIM -> HttpStatus.NOT_FOUND;
                    case CLAIM_ALREADY_CLOSED -> HttpStatus.CONFLICT;
                    case COVERAGE_REFUSED, CEILING_EXCEEDED -> HttpStatus.UNPROCESSABLE_ENTITY;
                };

        String correlationId = request.getHeader("X-Correlation-Id");
        String traceId = correlationId != null ? correlationId : UUID.randomUUID().toString();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setType(URI.create(
                "https://medgrid.example/errors/"
                        + ex.getCode().name().toLowerCase().replace('_', '-')));
        problem.setTitle("Insurance error: " + ex.getCode().name());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("traceId", traceId);

        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
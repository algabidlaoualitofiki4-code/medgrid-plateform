package com.medgrid.telemetry.controller;

import com.medgrid.telemetry.service.BedConflictException;
import com.medgrid.telemetry.service.BedNotFoundException;
import com.medgrid.telemetry.service.InvalidBedTransitionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class TelemetryExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(TelemetryExceptionHandler.class);

  @ExceptionHandler(BedNotFoundException.class)
  public ResponseEntity<ProblemDetail> handleNotFound(
      BedNotFoundException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, exception.getMessage(), request);
  }

  @ExceptionHandler(BedConflictException.class)
  public ResponseEntity<ProblemDetail> handleConflict(
      BedConflictException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidBedTransitionException.class)
  public ResponseEntity<ProblemDetail> handleInvalidTransition(
      InvalidBedTransitionException exception, HttpServletRequest request) {
    return problem(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(), request);
  }

  @ExceptionHandler({
    IllegalArgumentException.class,
    ConstraintViolationException.class,
    MethodArgumentNotValidException.class,
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class,
    HttpMessageNotReadableException.class
  })
  public ResponseEntity<ProblemDetail> handleInvalidRequest(
      Exception exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, validationDetail(exception), request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(
      Exception exception, HttpServletRequest request) {
    String traceId = traceId(request);
    log.error("Unhandled telemetry request failure traceId={}", traceId, exception);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected telemetry service error", request, traceId);
  }

  private ResponseEntity<ProblemDetail> problem(
      HttpStatus status, String detail, HttpServletRequest request) {
    return problem(status, detail, request, traceId(request));
  }

  private ResponseEntity<ProblemDetail> problem(
      HttpStatus status, String detail, HttpServletRequest request, String traceId) {
    String resolvedDetail = detail == null || detail.isBlank() ? status.getReasonPhrase() : detail;
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, resolvedDetail);
    problem.setTitle(status.getReasonPhrase());
    problem.setType(URI.create("about:blank"));
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("traceId", traceId);

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    headers.set(CorrelationIdFilter.CORRELATION_HEADER, traceId);
    return ResponseEntity.status(status).headers(headers).body(problem);
  }

  private String validationDetail(Exception exception) {
    if (exception instanceof MethodArgumentNotValidException validationException) {
      return validationException.getBindingResult().getFieldErrors().stream()
          .map(error -> error.getField() + ": " + error.getDefaultMessage())
          .findFirst()
          .orElse("Request validation failed");
    }
    if (exception instanceof ConstraintViolationException violationException) {
      return violationException.getConstraintViolations().stream()
          .map(violation -> violation.getMessage())
          .findFirst()
          .orElse("Request validation failed");
    }
    if (exception instanceof MissingServletRequestParameterException parameterException) {
      return "Required parameter is missing: " + parameterException.getParameterName();
    }
    if (exception instanceof MethodArgumentTypeMismatchException mismatchException) {
      return "Invalid value for parameter: " + mismatchException.getName();
    }
    if (exception instanceof HttpMessageNotReadableException) {
      return "Request body is invalid";
    }
    if (exception.getMessage() != null && !exception.getMessage().isBlank()) {
      return exception.getMessage();
    }
    return "Request validation failed";
  }

  private String traceId(HttpServletRequest request) {
    String correlationId = request.getHeader(CorrelationIdFilter.CORRELATION_HEADER);
    if (correlationId != null && !correlationId.isBlank()) {
      return correlationId;
    }
    Object attribute = request.getAttribute(CorrelationIdFilter.TRACE_ID_ATTRIBUTE);
    if (attribute instanceof String traceId && !traceId.isBlank()) {
      return traceId;
    }
    return UUID.randomUUID().toString();
  }
}

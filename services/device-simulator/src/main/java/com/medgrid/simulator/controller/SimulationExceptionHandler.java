package com.medgrid.simulator.controller;

import com.medgrid.simulator.service.SimulationConflictException;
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
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class SimulationExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(SimulationExceptionHandler.class);

  @ExceptionHandler(SimulationConflictException.class)
  public ResponseEntity<ProblemDetail> conflict(
      SimulationConflictException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ProblemDetail> responseStatus(
      ResponseStatusException exception, HttpServletRequest request) {
    HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
    return problem(status, exception.getReason(), request);
  }

  @ExceptionHandler({
    IllegalArgumentException.class,
    ConstraintViolationException.class,
    MethodArgumentNotValidException.class,
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class,
    HttpMessageNotReadableException.class
  })
  public ResponseEntity<ProblemDetail> invalid(Exception exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, detail(exception), request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> unexpected(Exception exception, HttpServletRequest request) {
    String traceId = traceId(request);
    log.error("Unhandled device simulator request failure traceId={}", traceId, exception);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected device simulator error", request, traceId);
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
    headers.set(CorrelationIdFilter.HEADER_NAME, traceId);
    return ResponseEntity.status(status).headers(headers).body(problem);
  }

  private String detail(Exception exception) {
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
    return exception.getMessage() == null || exception.getMessage().isBlank()
        ? "Request validation failed"
        : exception.getMessage();
  }

  private String traceId(HttpServletRequest request) {
    String requestHeader = request.getHeader(CorrelationIdFilter.HEADER_NAME);
    if (requestHeader != null && !requestHeader.isBlank()) {
      return requestHeader;
    }
    Object attribute = request.getAttribute(CorrelationIdFilter.TRACE_ID_ATTRIBUTE);
    if (attribute instanceof String value && !value.isBlank()) {
      return value;
    }
    return UUID.randomUUID().toString();
  }
}

package com.medgrid.auth.controller;

import com.medgrid.auth.service.ConflictException;
import com.medgrid.auth.service.InvalidTokenException;
import com.medgrid.auth.service.PasswordResetTokenException;
import com.medgrid.auth.service.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
  @ExceptionHandler(BadCredentialsException.class)
  public ProblemDetail badCredentials(
      BadCredentialsException exception, HttpServletRequest request) {
    return problem(HttpStatus.UNAUTHORIZED, "Invalid credentials", request);
  }

  @ExceptionHandler(InvalidTokenException.class)
  public ProblemDetail invalidToken(InvalidTokenException exception, HttpServletRequest request) {
    return problem(HttpStatus.UNAUTHORIZED, exception.getMessage(), request);
  }

  @ExceptionHandler(PasswordResetTokenException.class)
  public ProblemDetail invalidPasswordResetToken(
      PasswordResetTokenException exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ProblemDetail accessDenied(AccessDeniedException exception, HttpServletRequest request) {
    return problem(HttpStatus.FORBIDDEN, "You are not allowed to perform this action", request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail validation(
      MethodArgumentNotValidException exception, HttpServletRequest request) {
    ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "Request validation failed", request);
    Map<String, String> errors = new LinkedHashMap<>();
    exception
        .getBindingResult()
        .getFieldErrors()
        .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
    detail.setProperty("errors", errors);
    return detail;
  }

  @ExceptionHandler(ResourceNotFoundException.class)
  public ProblemDetail notFound(ResourceNotFoundException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, exception.getMessage(), request);
  }

  @ExceptionHandler(ConflictException.class)
  public ProblemDetail conflict(ConflictException exception, HttpServletRequest request) {
    return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ProblemDetail dataConflict(
      DataIntegrityViolationException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.CONFLICT, "The requested resource conflicts with existing data", request);
  }

  @ExceptionHandler(Exception.class)
  public ProblemDetail internalError(Exception exception, HttpServletRequest request) {
    return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request);
  }

  private static ProblemDetail problem(
      HttpStatus status, String message, HttpServletRequest request) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
    detail.setType(URI.create("about:blank"));
    detail.setTitle(status.getReasonPhrase());
    detail.setInstance(URI.create(request.getRequestURI()));
    String correlationId = request.getHeader("X-Correlation-Id");
    detail.setProperty("traceId", correlationId == null ? "unknown" : correlationId);
    detail.setProperty("timestamp", Instant.now().toString());
    return detail;
  }
}

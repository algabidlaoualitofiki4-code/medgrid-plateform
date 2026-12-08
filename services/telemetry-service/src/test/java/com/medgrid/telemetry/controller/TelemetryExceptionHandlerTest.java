package com.medgrid.telemetry.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.medgrid.telemetry.service.BedConflictException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

class TelemetryExceptionHandlerTest {

  private final TelemetryExceptionHandler handler = new TelemetryExceptionHandler();

  @Test
  void conflictResponseContainsDetailAndIncomingCorrelationId() {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getHeader(CorrelationIdFilter.CORRELATION_HEADER)).thenReturn("trace-123");
    when(request.getRequestURI()).thenReturn("/api/v1/lits/USI-A-01/statut");

    var response =
        handler.handleConflict(new BedConflictException("Bed is already occupied"), request);

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());
    ProblemDetail problem = response.getBody();
    assertNotNull(problem);
    assertEquals("Bed is already occupied", problem.getDetail());
    assertEquals("trace-123", problem.getProperties().get("traceId"));
    assertEquals("trace-123", response.getHeaders().getFirst("X-Correlation-Id"));
  }

  @Test
  void generatesTraceIdWhenCorrelationHeaderIsMissing() {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn("/api/v1/lits/missing");

    var response =
        handler.handleNotFound(
            new com.medgrid.telemetry.service.BedNotFoundException("missing"), request);

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    ProblemDetail problem = response.getBody();
    assertNotNull(problem);
    String traceId = (String) problem.getProperties().get("traceId");
    assertTrue(isUuid(traceId));
    assertEquals(traceId, response.getHeaders().getFirst("X-Correlation-Id"));
  }

  private boolean isUuid(String value) {
    try {
      UUID.fromString(value);
      return true;
    } catch (IllegalArgumentException exception) {
      return false;
    }
  }
}

package com.medgrid.gateway.controller;

import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;

@RestController
public class FallbackController {
  @RequestMapping(
      value = "/fallback",
      method = {
        RequestMethod.GET,
        RequestMethod.POST,
        RequestMethod.PUT,
        RequestMethod.PATCH,
        RequestMethod.DELETE
      })
  public ResponseEntity<ProblemDetail> fallback(ServerWebExchange exchange) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.SERVICE_UNAVAILABLE, "The requested service is temporarily unavailable");
    problem.setType(URI.create("about:blank"));
    problem.setTitle("Service Unavailable");
    problem.setInstance(URI.create(exchange.getRequest().getURI().getPath()));
    String correlationId = exchange.getRequest().getHeaders().getFirst("X-Correlation-Id");
    problem.setProperty("traceId", correlationId == null ? "unknown" : correlationId);
    problem.setProperty("correlationId", correlationId == null ? "unknown" : correlationId);
    problem.setProperty("timestamp", Instant.now().toString());
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }
}

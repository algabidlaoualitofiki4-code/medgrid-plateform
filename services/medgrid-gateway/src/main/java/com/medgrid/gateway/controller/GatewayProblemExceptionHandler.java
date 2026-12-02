package com.medgrid.gateway.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(-2)
public class GatewayProblemExceptionHandler implements ErrorWebExceptionHandler {
  private static final Logger LOGGER =
      LoggerFactory.getLogger(GatewayProblemExceptionHandler.class);

  private final ObjectMapper objectMapper;

  public GatewayProblemExceptionHandler(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
    if (exchange.getResponse().isCommitted()) {
      return Mono.error(exception);
    }
    LOGGER.error("Gateway request failed", exception);
    HttpStatus status =
        exception instanceof ResponseStatusException responseStatus
                && responseStatus.getStatusCode() instanceof HttpStatus httpStatus
            ? httpStatus
            : HttpStatus.BAD_GATEWAY;
    if (!isGatewayStatus(status)) {
      status = HttpStatus.INTERNAL_SERVER_ERROR;
    }
    String detail =
        status == HttpStatus.TOO_MANY_REQUESTS
            ? "Request rate limit exceeded"
            : status.is5xxServerError()
                ? "The requested service is temporarily unavailable"
                : "The request could not be completed";
    String correlationId = exchange.getRequest().getHeaders().getFirst("X-Correlation-Id");
    if (correlationId == null) {
      correlationId = "unknown";
    }
    Map<String, Object> problem =
        Map.of(
            "type",
            "about:blank",
            "title",
            status.getReasonPhrase(),
            "status",
            status.value(),
            "detail",
            detail,
            "instance",
            exchange.getRequest().getURI().getPath(),
            "traceId",
            correlationId,
            "correlationId",
            correlationId,
            "timestamp",
            Instant.now().toString());
    exchange.getResponse().setStatusCode(status);
    exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    try {
      byte[] body = objectMapper.writeValueAsBytes(problem);
      return exchange
          .getResponse()
          .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    } catch (Exception writeException) {
      return Mono.error(writeException);
    }
  }

  private static boolean isGatewayStatus(HttpStatus status) {
    return status == HttpStatus.UNAUTHORIZED
        || status == HttpStatus.FORBIDDEN
        || status == HttpStatus.NOT_FOUND
        || status == HttpStatus.TOO_MANY_REQUESTS
        || status == HttpStatus.BAD_GATEWAY
        || status == HttpStatus.SERVICE_UNAVAILABLE
        || status == HttpStatus.GATEWAY_TIMEOUT;
  }
}

package com.medgrid.gateway.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class RateLimitProblemGlobalFilter implements GlobalFilter, Ordered {
  private final ObjectMapper objectMapper;

  public RateLimitProblemGlobalFilter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 2;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    return chain
        .filter(exchange)
        .then(
            Mono.defer(
                () -> {
                  if (exchange.getResponse().getStatusCode() != HttpStatus.TOO_MANY_REQUESTS
                      || exchange.getResponse().isCommitted()) {
                    return Mono.empty();
                  }
                  String correlationId =
                      exchange.getRequest().getHeaders().getFirst("X-Correlation-Id");
                  if (correlationId == null) {
                    correlationId = "unknown";
                  }
                  Map<String, Object> problem =
                      Map.of(
                          "type",
                          "about:blank",
                          "title",
                          "Too Many Requests",
                          "status",
                          429,
                          "detail",
                          "Request rate limit exceeded",
                          "instance",
                          exchange.getRequest().getURI().getPath(),
                          "traceId",
                          correlationId,
                          "correlationId",
                          correlationId,
                          "timestamp",
                          Instant.now().toString());
                  exchange
                      .getResponse()
                      .getHeaders()
                      .setContentType(MediaType.APPLICATION_PROBLEM_JSON);
                  try {
                    return exchange
                        .getResponse()
                        .writeWith(
                            Mono.just(
                                exchange
                                    .getResponse()
                                    .bufferFactory()
                                    .wrap(objectMapper.writeValueAsBytes(problem))));
                  } catch (Exception exception) {
                    return Mono.error(exception);
                  }
                }));
  }
}

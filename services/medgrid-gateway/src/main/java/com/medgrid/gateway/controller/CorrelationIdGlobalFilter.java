package com.medgrid.gateway.controller;

import java.util.UUID;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class CorrelationIdGlobalFilter implements GlobalFilter, Ordered {
  public static final String HEADER_NAME = "X-Correlation-Id";

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    String correlationId = exchange.getRequest().getHeaders().getFirst(HEADER_NAME);
    if (correlationId == null || correlationId.isBlank()) {
      correlationId = UUID.randomUUID().toString();
    }
    String requestCorrelationId = correlationId;
    exchange.getResponse().getHeaders().set(HEADER_NAME, requestCorrelationId);
    ServerWebExchange mutatedExchange =
        exchange
            .mutate()
            .request(
                GatewayRequestHeaders.mutate(
                    exchange.getRequest(),
                    headers -> headers.set(HEADER_NAME, requestCorrelationId)))
            .build();
    return chain
        .filter(mutatedExchange)
        .contextWrite(context -> context.put(HEADER_NAME, requestCorrelationId));
  }
}

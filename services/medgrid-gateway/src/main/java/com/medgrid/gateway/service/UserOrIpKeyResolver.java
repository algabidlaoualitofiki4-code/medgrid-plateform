package com.medgrid.gateway.service;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component("userOrIpKeyResolver")
public class UserOrIpKeyResolver implements KeyResolver {
  @Override
  public Mono<String> resolve(ServerWebExchange exchange) {
    String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
    if (userId != null && !userId.isBlank()) {
      return Mono.just("user:" + userId);
    }
    String remoteAddress =
        exchange.getRequest().getRemoteAddress() == null
            ? "unknown"
            : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
    return Mono.just("ip:" + remoteAddress);
  }
}

package com.medgrid.gateway.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.gateway.service.JwksPublicKeyCache;
import com.medgrid.gateway.service.JwksUnavailableException;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtGatewayAuthenticationFilter implements GlobalFilter, Ordered {
  private final JwksPublicKeyCache jwksCache;
  private final ObjectMapper objectMapper;
  private final String issuer;

  public JwtGatewayAuthenticationFilter(
      JwksPublicKeyCache jwksCache,
      ObjectMapper objectMapper,
      @Value("${medgrid.security.issuer:medgrid-auth-service}") String issuer) {
    this.jwksCache = jwksCache;
    this.objectMapper = objectMapper;
    this.issuer = issuer;
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 1;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    ServerWebExchange sanitizedExchange =
        exchange
            .mutate()
            .request(
                GatewayRequestHeaders.mutate(
                    exchange.getRequest(),
                    headers -> {
                      headers.remove("X-User-Id");
                      headers.remove("X-User-Roles");
                    }))
            .build();
    String path = sanitizedExchange.getRequest().getURI().getPath();
    if (!path.startsWith("/api/") || isPublic(sanitizedExchange)) {
      return chain.filter(sanitizedExchange);
    }
    String authorization =
        sanitizedExchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    if (authorization == null || !authorization.startsWith("Bearer ")) {
      return writeProblem(sanitizedExchange, HttpStatus.UNAUTHORIZED, "A bearer token is required");
    }
    return authenticate(authorization.substring("Bearer ".length()))
        .flatMap(
            identity -> {
              if (!isAuthorized(sanitizedExchange, identity.roles())) {
                return writeProblem(
                    sanitizedExchange,
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to perform this action");
              }
              var authenticatedRequest =
                  GatewayRequestHeaders.mutate(
                      sanitizedExchange.getRequest(),
                      headers -> {
                        headers.set("X-User-Id", identity.subject());
                        headers.set("X-User-Roles", String.join(",", identity.roles()));
                      });
              ServerWebExchange authenticatedExchange =
                  sanitizedExchange.mutate().request(authenticatedRequest).build();
              return chain.filter(authenticatedExchange);
            })
        .onErrorResume(
            JwksUnavailableException.class,
            exception ->
                writeProblem(
                    sanitizedExchange,
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Token verification is temporarily unavailable"))
        .onErrorResume(
            exception ->
                writeProblem(
                    sanitizedExchange,
                    HttpStatus.UNAUTHORIZED,
                    "The bearer token is invalid or could not be verified"));
  }

  private Mono<Identity> authenticate(String token) {
    return Mono.fromCallable(
            () -> {
              String[] parts = token.split("\\.", -1);
              if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed JWT");
              }
              Map<String, Object> header =
                  objectMapper.readValue(
                      decode(parts[0]), new TypeReference<Map<String, Object>>() {});
              if (!"RS256".equals(header.get("alg"))
                  || !(header.get("kid") instanceof String keyId)) {
                throw new IllegalArgumentException("Unsupported JWT header");
              }
              Map<String, Object> claims =
                  objectMapper.readValue(
                      decode(parts[1]), new TypeReference<Map<String, Object>>() {});
              if (!issuer.equals(claims.get("iss"))
                  || !(claims.get("sub") instanceof String subject)
                  || subject.isBlank()
                  || !(claims.get("exp") instanceof Number expiration)
                  || expiration.longValue() <= Instant.now().getEpochSecond()
                  || !(claims.get("roles") instanceof List<?> rawRoles)) {
                throw new IllegalArgumentException("Invalid JWT claims");
              }
              List<String> roles =
                  rawRoles.stream()
                      .filter(String.class::isInstance)
                      .map(String.class::cast)
                      .filter(
                          role ->
                              List.of("ACCUEIL", "MEDECIN", "INFIRMIER", "FACTURATION", "ADMIN")
                                  .contains(role))
                      .distinct()
                      .toList();
              if (roles.size() != rawRoles.size()) {
                throw new IllegalArgumentException("Invalid JWT roles");
              }
              return new TokenParts(
                  subject,
                  roles,
                  parts[0] + "." + parts[1],
                  Base64.getUrlDecoder().decode(parts[2]),
                  keyId);
            })
        .flatMap(
            parts ->
                jwksCache
                    .getKey(parts.keyId())
                    .flatMap(
                        key ->
                            Mono.fromCallable(
                                () -> {
                                  Signature verifier = Signature.getInstance("SHA256withRSA");
                                  verifier.initVerify(key);
                                  verifier.update(
                                      parts.signingInput().getBytes(StandardCharsets.US_ASCII));
                                  if (!verifier.verify(parts.signature())) {
                                    throw new IllegalArgumentException("Invalid JWT signature");
                                  }
                                  return new Identity(parts.subject(), parts.roles());
                                })));
  }

  private static boolean isPublic(ServerWebExchange exchange) {
    String path = exchange.getRequest().getURI().getPath();
    String method = exchange.getRequest().getMethod().name();
    boolean corsPreflight =
        method.equals("OPTIONS")
            && exchange.getRequest().getHeaders().containsKey("Origin")
            && exchange
                .getRequest()
                .getHeaders()
                .containsKey("Access-Control-Request-Method");
    if (corsPreflight || path.startsWith("/actuator/") || path.equals("/fallback")) {
      return true;
    }
    if (path.equals("/api/v1/auth/login")
        || path.equals("/api/v1/auth/refresh")
        || path.equals("/api/v1/auth/logout")
        || path.equals("/api/v1/auth/password-reset/request")
        || path.equals("/api/v1/auth/password-reset/confirm")) {
      return method.equals("POST");
    }
    return path.equals("/.well-known/jwks.json") && method.equals("GET");
  }

  private static boolean isAuthorized(ServerWebExchange exchange, List<String> roles) {
    String path = exchange.getRequest().getURI().getPath();
    String method = exchange.getRequest().getMethod().name();
    if (path.equals("/api/v1/auth/users")
        && (method.equals("GET") || method.equals("POST"))) {
      return roles.contains("ADMIN");
    }
    if (path.startsWith("/api/v1/auth/users/") && method.equals("DELETE")) {
      return roles.contains("ADMIN");
    }
    if (path.equals("/api/v1/factures") || path.startsWith("/api/v1/factures/")) {
      return roles.contains("FACTURATION") || roles.contains("ADMIN");
    }
    if (path.equals("/api/v1/audit") || path.startsWith("/api/v1/audit/")) {
      return roles.contains("ADMIN");
    }
    return true;
  }

  private static byte[] decode(String part) {
    return Base64.getUrlDecoder().decode(part);
  }

  private Mono<Void> writeProblem(ServerWebExchange exchange, HttpStatus status, String detail) {
    exchange.getResponse().setStatusCode(status);
    exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    String correlationId = exchange.getRequest().getHeaders().getFirst("X-Correlation-Id");
    if (correlationId == null) {
      correlationId = "unknown";
    }
    exchange.getResponse().getHeaders().set("X-Correlation-Id", correlationId);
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
            correlationId);
    try {
      byte[] body = objectMapper.writeValueAsBytes(problem);
      return exchange
          .getResponse()
          .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    } catch (Exception exception) {
      return Mono.error(exception);
    }
  }

  private record TokenParts(
      String subject, List<String> roles, String signingInput, byte[] signature, String keyId) {}

  private record Identity(String subject, List<String> roles) {}
}

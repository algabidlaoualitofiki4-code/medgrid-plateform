package com.medgrid.gateway.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.gateway.service.JwksPublicKeyCache;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class JwtGatewayAuthenticationFilterTest {
  private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

  private KeyPair keyPair;
  private JwtGatewayAuthenticationFilter filter;

  @BeforeEach
  void setUp() throws Exception {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    keyPair = generator.generateKeyPair();
    JwksPublicKeyCache jwksCache =
        new JwksPublicKeyCache(WebClient.builder(), "http://localhost/jwks", 60) {
          @Override
          public Mono<RSAPublicKey> getKey(String keyId) {
            return Mono.just((RSAPublicKey) keyPair.getPublic());
          }
        };
    filter = new JwtGatewayAuthenticationFilter(jwksCache, new ObjectMapper(), "test-issuer");
  }

  @Test
  void validatesTokenAndReplacesUntrustedIdentityHeaders() throws Exception {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/patients")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("MEDECIN")))
                .header("X-User-Id", "spoofed-user")
                .header("X-User-Roles", "ADMIN")
                .header("X-Correlation-Id", "correlation-123")
                .build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                exchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();

    assertNotNull(forwarded.get());
    assertEquals("user-123", forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
    assertEquals("MEDECIN", forwarded.get().getRequest().getHeaders().getFirst("X-User-Roles"));
    assertEquals(
        "correlation-123",
        forwarded.get().getRequest().getHeaders().getFirst("X-Correlation-Id"));
  }

  @Test
  void rejectsRequestsWithoutBearerTokenAsProblemJson() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/patients").build());

    StepVerifier.create(filter.filter(exchange, ignored -> Mono.error(new AssertionError())))
        .verifyComplete();

    assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    assertEquals(
        MediaType.APPLICATION_PROBLEM_JSON,
        exchange.getResponse().getHeaders().getContentType());
  }

  @Test
  void allowsCorsPreflightForLoginWithoutBearerToken() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.options("/api/v1/auth/login")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type,x-correlation-id")
                .build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                exchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();

    assertNotNull(forwarded.get());
    assertEquals(
        "http://localhost:5173",
        forwarded.get().getRequest().getHeaders().getFirst("Origin"));
  }

  @Test
  void allowsAnonymousPostToLoginEndpoint() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/login")
                .header("Content-Type", "application/json")
                .build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                exchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();

    assertNotNull(forwarded.get());
  }

  @Test
  void allowsAnonymousPasswordResetRequest() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/password-reset/request").build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                exchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();

    assertNotNull(forwarded.get());
  }

  @Test
  void restrictsUserDeletionToAdmins() throws Exception {
    MockServerWebExchange adminExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.delete("/api/v1/auth/users/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("ADMIN")))
                .build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                adminExchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();
    assertNotNull(forwarded.get());

    MockServerWebExchange doctorExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.delete("/api/v1/auth/users/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("MEDECIN")))
                .build());
    StepVerifier.create(
            filter.filter(doctorExchange, ignored -> Mono.error(new AssertionError())))
        .verifyComplete();
    assertEquals(HttpStatus.FORBIDDEN, doctorExchange.getResponse().getStatusCode());
  }

  @Test
  void allowsAdminToListUsersButRejectsOtherRoles() throws Exception {
    MockServerWebExchange adminExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/auth/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("ADMIN")))
                .build());
    AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    StepVerifier.create(
            filter.filter(
                adminExchange,
                forwardedExchange -> {
                  forwarded.set(forwardedExchange);
                  return Mono.empty();
                }))
        .verifyComplete();

    assertNotNull(forwarded.get());

    MockServerWebExchange doctorExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/auth/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("MEDECIN")))
                .build());

    StepVerifier.create(
            filter.filter(doctorExchange, ignored -> Mono.error(new AssertionError())))
        .verifyComplete();

    assertEquals(HttpStatus.FORBIDDEN, doctorExchange.getResponse().getStatusCode());

    MockServerWebExchange doctorCreateExchange =
        MockServerWebExchange.from(
            MockServerHttpRequest.post("/api/v1/auth/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + createToken(List.of("MEDECIN")))
                .build());

    StepVerifier.create(
            filter.filter(doctorCreateExchange, ignored -> Mono.error(new AssertionError())))
        .verifyComplete();

    assertEquals(HttpStatus.FORBIDDEN, doctorCreateExchange.getResponse().getStatusCode());
  }

  private String createToken(List<String> roles) throws Exception {
    String header = encode(Map.of("alg", "RS256", "kid", "test-key", "typ", "JWT"));
    String claims =
        encode(
            Map.of(
                "iss",
                "test-issuer",
                "sub",
                "user-123",
                "exp",
                Instant.now().plusSeconds(60).getEpochSecond(),
                "roles",
                roles));
    String signingInput = header + "." + claims;
    Signature signer = Signature.getInstance("SHA256withRSA");
    signer.initSign(keyPair.getPrivate());
    signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
    return signingInput + "." + URL_ENCODER.encodeToString(signer.sign());
  }

  private static String encode(Object value) throws Exception {
    return URL_ENCODER.encodeToString(new ObjectMapper().writeValueAsBytes(value));
  }
}

package com.medgrid.gateway.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class JwksPublicKeyCache {
  private static final Logger LOGGER = LoggerFactory.getLogger(JwksPublicKeyCache.class);

  private final WebClient webClient;
  private final String jwksUri;
  private final Duration cacheTtl;
  private final Map<String, RSAPublicKey> keys = new ConcurrentHashMap<>();
  private final AtomicReference<Instant> expiresAt = new AtomicReference<>(Instant.EPOCH);
  private final AtomicReference<Mono<Map<String, RSAPublicKey>>> refreshInFlight =
      new AtomicReference<>();

  public JwksPublicKeyCache(
      WebClient.Builder webClientBuilder,
      @Value("${medgrid.security.jwks-uri}") String jwksUri,
      @Value("${medgrid.security.jwks-cache-ttl-minutes:60}") long ttlMinutes) {
    this.webClient = webClientBuilder.build();
    this.jwksUri = jwksUri;
    this.cacheTtl = Duration.ofMinutes(ttlMinutes);
  }

  public Mono<RSAPublicKey> getKey(String keyId) {
    RSAPublicKey cached = keys.get(keyId);
    if (cached != null && Instant.now().isBefore(expiresAt.get())) {
      return Mono.just(cached);
    }
    return refreshKeys()
        .flatMap(
            refreshed -> {
              RSAPublicKey key = refreshed.get(keyId);
              if (key == null) {
                return Mono.error(new UnknownSigningKeyException());
              }
              return Mono.just(key);
            })
        .onErrorResume(
            exception -> {
              if (exception instanceof UnknownSigningKeyException) {
                return Mono.error(exception);
              }
              RSAPublicKey staleKey = keys.get(keyId);
              return staleKey == null
                  ? Mono.error(new JwksUnavailableException(exception))
                  : Mono.just(staleKey);
            });
  }

  @Scheduled(
      fixedDelayString = "${medgrid.security.jwks-refresh-interval-ms:3600000}",
      initialDelay = 1000)
  public void refreshPeriodically() {
    refreshKeys()
        .subscribe(
            ignored -> {},
            exception ->
                LOGGER.warn("Unable to refresh JWKS; retaining the last valid cached keys"));
  }

  private Mono<Map<String, RSAPublicKey>> refreshKeys() {
    Mono<Map<String, RSAPublicKey>> existingRefresh = refreshInFlight.get();
    if (existingRefresh != null) {
      return existingRefresh;
    }
    Mono<Map<String, RSAPublicKey>> refresh =
        webClient
            .get()
            .uri(jwksUri)
            .retrieve()
            .bodyToMono(JsonNode.class)
            .timeout(Duration.ofSeconds(3))
            .map(this::parseKeys)
            .doOnNext(
                refreshed -> {
                  keys.clear();
                  keys.putAll(refreshed);
                  expiresAt.set(Instant.now().plus(cacheTtl));
                })
            .doFinally(signal -> refreshInFlight.set(null))
            .cache();
    if (refreshInFlight.compareAndSet(null, refresh)) {
      return refresh;
    }
    Mono<Map<String, RSAPublicKey>> racedRefresh = refreshInFlight.get();
    return racedRefresh == null ? refresh : racedRefresh;
  }

  private Map<String, RSAPublicKey> parseKeys(JsonNode jwks) {
    JsonNode keySet = jwks.get("keys");
    if (keySet == null || !keySet.isArray()) {
      throw new IllegalArgumentException("JWKS response has no keys array");
    }
    Map<String, RSAPublicKey> parsed = new ConcurrentHashMap<>();
    for (JsonNode jwk : keySet) {
      if (!"RSA".equals(jwk.path("kty").asText())
          || !"RS256".equals(jwk.path("alg").asText())
          || !"sig".equals(jwk.path("use").asText())) {
        continue;
      }
      String kid = jwk.path("kid").asText();
      if (kid.isBlank()) {
        continue;
      }
      try {
        BigInteger modulus = new BigInteger(1, decode(jwk.path("n").asText()));
        BigInteger exponent = new BigInteger(1, decode(jwk.path("e").asText()));
        RSAPublicKey publicKey =
            (RSAPublicKey)
                KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(modulus, exponent));
        if (modulus.bitLength() < 2048) {
          throw new IllegalArgumentException("JWKS RSA key is shorter than 2048 bits");
        }
        parsed.put(kid, publicKey);
      } catch (Exception exception) {
        throw new IllegalArgumentException("Invalid RSA JWK", exception);
      }
    }
    if (parsed.isEmpty()) {
      throw new IllegalArgumentException("JWKS contains no supported signing keys");
    }
    return Map.copyOf(parsed);
  }

  private static byte[] decode(String value) {
    return Base64.getUrlDecoder().decode(value);
  }

  private static class UnknownSigningKeyException extends IllegalArgumentException {
    private UnknownSigningKeyException() {
      super("Unknown JWT signing key");
    }
  }
}

package com.medgrid.auth.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.auth.service.InvalidTokenException;
import com.medgrid.auth.model.UserEntity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
  private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

  private final RsaKeyProvider keyProvider;
  private final ObjectMapper objectMapper;
  private final String issuer;
  private final long accessTtlSeconds;
  private final SecureRandom secureRandom = new SecureRandom();

  public JwtTokenService(
      RsaKeyProvider keyProvider,
      ObjectMapper objectMapper,
      @Value("${medgrid.security.jwt.issuer:medgrid-auth-service}") String issuer,
      @Value("${medgrid.security.jwt.access-token-ttl-seconds:900}") long accessTtlSeconds) {
    this.keyProvider = keyProvider;
    this.objectMapper = objectMapper;
    this.issuer = issuer;
    this.accessTtlSeconds = accessTtlSeconds;
  }

  public String createAccessToken(UserEntity user) {
    try {
      Instant now = Instant.now();
      Map<String, Object> header =
          Map.of("alg", "RS256", "typ", "JWT", "kid", keyProvider.getKeyId());
      Map<String, Object> claims = new LinkedHashMap<>();
      claims.put("sub", user.getId().toString());
      claims.put("preferred_username", user.getUsername());
      claims.put("roles", user.getRoles().stream().map(Enum::name).sorted().toList());
      claims.put("iss", issuer);
      claims.put("iat", now.getEpochSecond());
      claims.put("exp", now.plusSeconds(accessTtlSeconds).getEpochSecond());
      String input =
          URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(header))
              + "."
              + URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(claims));
      Signature signer = Signature.getInstance("SHA256withRSA");
      signer.initSign(keyProvider.getPrivateKey());
      signer.update(input.getBytes(StandardCharsets.US_ASCII));
      return input + "." + URL_ENCODER.encodeToString(signer.sign());
    } catch (Exception exception) {
      throw new IllegalStateException("Unable to create access token", exception);
    }
  }

  public Map<String, Object> verifyAccessToken(String token) {
    try {
      String[] parts = token.split("\\.", -1);
      if (parts.length != 3) {
        throw new InvalidTokenException("Malformed access token");
      }
      Map<String, Object> header =
          objectMapper.readValue(URL_DECODER.decode(parts[0]), new TypeReference<>() {});
      if (!"RS256".equals(header.get("alg")) || !keyProvider.getKeyId().equals(header.get("kid"))) {
        throw new InvalidTokenException("Unsupported or unknown signing key");
      }
      Signature verifier = Signature.getInstance("SHA256withRSA");
      verifier.initVerify(keyProvider.getPublicKey());
      verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
      if (!verifier.verify(URL_DECODER.decode(parts[2]))) {
        throw new InvalidTokenException("Invalid access token signature");
      }
      Map<String, Object> claims =
          objectMapper.readValue(URL_DECODER.decode(parts[1]), new TypeReference<>() {});
      if (!issuer.equals(claims.get("iss"))
          || !(claims.get("sub") instanceof String)
          || !(claims.get("exp") instanceof Number expiration)
          || expiration.longValue() <= Instant.now().getEpochSecond()) {
        throw new InvalidTokenException("Expired or invalid access token");
      }
      return claims;
    } catch (InvalidTokenException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new InvalidTokenException("Malformed access token");
    }
  }

  public String createRefreshToken() {
    byte[] bytes = new byte[48];
    secureRandom.nextBytes(bytes);
    return URL_ENCODER.encodeToString(bytes);
  }

  public String hashRefreshToken(String refreshToken) {
    try {
      return Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(
              MessageDigest.getInstance("SHA-256")
                  .digest(refreshToken.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException("Unable to hash refresh token", exception);
    }
  }

  public long getAccessTtlSeconds() {
    return accessTtlSeconds;
  }

  public UUID getSubject(String token) {
    return UUID.fromString((String) verifyAccessToken(token).get("sub"));
  }
}

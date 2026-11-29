package com.medgrid.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RsaKeyProvider {
  private final PrivateKey privateKey;
  private final RSAPublicKey publicKey;
  private final String keyId;

  public RsaKeyProvider(
      @Value("${medgrid.security.jwt.private-key-pem:}") String privatePem,
      @Value("${medgrid.security.jwt.public-key-pem:}") String publicPem) {
    try {
      KeyFactory factory = KeyFactory.getInstance("RSA");
      if (privatePem.isBlank() && publicPem.isBlank()) {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        privateKey = pair.getPrivate();
        publicKey = (RSAPublicKey) pair.getPublic();
      } else {
        if (privatePem.isBlank() || publicPem.isBlank()) {
          throw new IllegalStateException(
              "Both RSA private and public PEM keys must be configured");
        }
        privateKey =
            factory.generatePrivate(new PKCS8EncodedKeySpec(decodePem(privatePem, "PRIVATE KEY")));
        PublicKey decoded =
            factory.generatePublic(new X509EncodedKeySpec(decodePem(publicPem, "PUBLIC KEY")));
        if (!(decoded instanceof RSAPublicKey rsaPublicKey)
            || !privateKey.getAlgorithm().equalsIgnoreCase("RSA")
            || rsaPublicKey.getModulus().bitLength() < 2048) {
          throw new IllegalStateException("Configured JWT keys must be RSA 2048-bit or stronger");
        }
        publicKey = rsaPublicKey;
      }
      if (publicKey.getModulus().bitLength() < 2048) {
        throw new IllegalStateException("JWT RSA key must be at least 2048 bits");
      }
      byte[] challenge = "medgrid-rsa-key-validation".getBytes(StandardCharsets.US_ASCII);
      Signature signer = Signature.getInstance("SHA256withRSA");
      signer.initSign(privateKey);
      signer.update(challenge);
      byte[] signature = signer.sign();
      Signature verifier = Signature.getInstance("SHA256withRSA");
      verifier.initVerify(publicKey);
      verifier.update(challenge);
      if (!verifier.verify(signature)) {
        throw new IllegalStateException("JWT RSA private and public keys do not match");
      }
      keyId =
          Base64.getUrlEncoder()
              .withoutPadding()
              .encodeToString(MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded()))
              .substring(0, 16);
    } catch (Exception exception) {
      throw new IllegalStateException("Unable to initialize the JWT RSA key pair", exception);
    }
  }

  private static byte[] decodePem(String pem, String label) {
    String normalized =
        pem.replace("-----BEGIN " + label + "-----", "")
            .replace("-----END " + label + "-----", "")
            .replaceAll("\\s", "");
    return Base64.getDecoder().decode(normalized.getBytes(StandardCharsets.US_ASCII));
  }

  public PrivateKey getPrivateKey() {
    return privateKey;
  }

  public RSAPublicKey getPublicKey() {
    return publicKey;
  }

  public String getKeyId() {
    return keyId;
  }

  public Map<String, String> toJwksMap() {
    return Map.of(
        "kty",
        "RSA",
        "use",
        "sig",
        "alg",
        "RS256",
        "kid",
        keyId,
        "n",
        encodeUnsigned(publicKey.getModulus().toByteArray()),
        "e",
        encodeUnsigned(publicKey.getPublicExponent().toByteArray()));
  }

  private static String encodeUnsigned(byte[] bytes) {
    int offset = bytes.length > 1 && bytes[0] == 0 ? 1 : 0;
    byte[] unsigned = new byte[bytes.length - offset];
    System.arraycopy(bytes, offset, unsigned, 0, unsigned.length);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(unsigned);
  }
}

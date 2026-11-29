package com.medgrid.gateway.service;

public class JwksUnavailableException extends RuntimeException {
  public JwksUnavailableException(Throwable cause) {
    super("JWKS service is unavailable and no cached signing key is available", cause);
  }
}

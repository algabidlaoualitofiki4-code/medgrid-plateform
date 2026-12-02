package com.medgrid.auth.model;

import java.util.Set;

public record TokenResponse(
    String accessToken,
    String refreshToken,
    String tokenType,
    long expiresIn,
    String username,
    Set<String> roles) {}

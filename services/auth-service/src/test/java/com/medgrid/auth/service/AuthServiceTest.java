package com.medgrid.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.auth.model.CreateUserRequest;
import com.medgrid.auth.model.LoginRequest;
import com.medgrid.auth.model.RefreshTokenRequest;
import com.medgrid.auth.model.TokenResponse;
import com.medgrid.auth.model.RefreshTokenEntity;
import com.medgrid.auth.repository.RefreshTokenRepository;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import com.medgrid.auth.service.JwtTokenService;
import com.medgrid.auth.service.RsaKeyProvider;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  @Mock private UserRepository users;
  @Mock private RefreshTokenRepository refreshTokens;
  @Mock private AuthenticationManager authenticationManager;
  @Mock private PasswordEncoder passwordEncoder;
  private JwtTokenService tokenService;
  private AuthService authService;
  private UserEntity user;

  @BeforeEach
  void setUp() {
    tokenService =
        new JwtTokenService(new RsaKeyProvider("", ""), new ObjectMapper(), "test-issuer", 900);
    authService =
        new AuthService(
            users, refreshTokens, authenticationManager, passwordEncoder, tokenService, 3600);
    user =
        new UserEntity(
            UUID.randomUUID(),
            "doctor",
            "doctor@example.test",
            "encoded",
            "Dr Demo",
            true,
            Instant.now(),
            Set.of(Role.MEDECIN));
  }

  @Test
  void loginAuthenticatesAndIssuesRefreshToken() {
    when(authenticationManager.authenticate(any()))
        .thenReturn(UsernamePasswordAuthenticationToken.authenticated("doctor", null, Set.of()));
    when(users.findByUsername("doctor")).thenReturn(Optional.of(user));

    TokenResponse response = authService.login(new LoginRequest("doctor", "password"));

    assertEquals("Bearer", response.tokenType());
    assertNotNull(response.accessToken());
    assertNotNull(response.refreshToken());
    assertEquals(900, response.expiresIn());
    assertEquals(Set.of("MEDECIN"), response.roles());
    verify(refreshTokens).save(any(RefreshTokenEntity.class));
  }

  @Test
  void refreshRevokesOldTokenAndIssuesReplacement() {
    RefreshTokenEntity existing =
        new RefreshTokenEntity(
            UUID.randomUUID(), user, "old-hash", Instant.now().plusSeconds(120), Instant.now());
    when(refreshTokens.findByTokenHashForUpdate(tokenService.hashRefreshToken("old-refresh")))
        .thenReturn(Optional.of(existing));

    TokenResponse response = authService.refresh(new RefreshTokenRequest("old-refresh"));

    assertNotNull(response.accessToken());
    assertNotNull(response.refreshToken());
    assertTrue(existing.isRevoked());
    verify(refreshTokens).save(existing);
    verify(refreshTokens, times(2)).save(any(RefreshTokenEntity.class));
  }

  @Test
  void refreshRejectsRevokedToken() {
    RefreshTokenEntity existing =
        new RefreshTokenEntity(
            UUID.randomUUID(), user, "old-hash", Instant.now().plusSeconds(120), Instant.now());
    existing.revoke();
    when(refreshTokens.findByTokenHashForUpdate(tokenService.hashRefreshToken("old-refresh")))
        .thenReturn(Optional.of(existing));

    assertThrows(
        InvalidTokenException.class,
        () -> authService.refresh(new RefreshTokenRequest("old-refresh")));
    verify(refreshTokens, never()).save(any(RefreshTokenEntity.class));
  }

  @Test
  void refreshRejectsExpiredToken() {
    RefreshTokenEntity existing =
        new RefreshTokenEntity(
            UUID.randomUUID(), user, "old-hash", Instant.now().minusSeconds(1), Instant.now());
    when(refreshTokens.findByTokenHashForUpdate(tokenService.hashRefreshToken("old-refresh")))
        .thenReturn(Optional.of(existing));

    assertThrows(
        InvalidTokenException.class,
        () -> authService.refresh(new RefreshTokenRequest("old-refresh")));
    verify(refreshTokens, never()).save(any(RefreshTokenEntity.class));
  }

  @Test
  void logoutRevokesToken() {
    RefreshTokenEntity existing =
        new RefreshTokenEntity(
            UUID.randomUUID(), user, "old-hash", Instant.now().plusSeconds(120), Instant.now());
    when(refreshTokens.findByTokenHashForUpdate(tokenService.hashRefreshToken("old-refresh")))
        .thenReturn(Optional.of(existing));

    authService.logout(new RefreshTokenRequest("old-refresh"));

    assertTrue(existing.isRevoked());
    verify(refreshTokens).save(existing);
  }

  @Test
  void createUserRejectsDuplicateUsername() {
    when(users.existsByUsername("doctor")).thenReturn(true);

    assertThrows(
        ConflictException.class,
        () ->
            authService.createUser(
                new CreateUserRequest(
                    "doctor", "new@example.test", "password", "New Doctor", Set.of(Role.MEDECIN))));
    verify(users, never()).save(any(UserEntity.class));
  }
}

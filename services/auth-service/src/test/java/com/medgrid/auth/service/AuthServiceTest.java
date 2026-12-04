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
import com.medgrid.auth.repository.PasswordResetTokenRepository;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.model.UserProfileResponse;
import com.medgrid.auth.repository.UserRepository;
import com.medgrid.auth.service.JwtTokenService;
import com.medgrid.auth.service.RsaKeyProvider;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  @Mock private UserRepository users;
  @Mock private RefreshTokenRepository refreshTokens;
  @Mock private PasswordResetTokenRepository passwordResetTokens;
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
            users, refreshTokens, passwordResetTokens, passwordEncoder, tokenService, 3600);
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
  void loginByTrimmedCaseInsensitiveEmailIssuesRefreshToken() {
    when(users.findByUsernameIgnoreCaseOrEmailIgnoreCase(
            "DOCTOR@EXAMPLE.TEST", "DOCTOR@EXAMPLE.TEST"))
        .thenReturn(Optional.of(user));
    when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

    TokenResponse response =
        authService.login(new LoginRequest("  DOCTOR@EXAMPLE.TEST  ", "password"));

    assertEquals("Bearer", response.tokenType());
    assertNotNull(response.accessToken());
    assertNotNull(response.refreshToken());
    assertEquals(900, response.expiresIn());
    assertEquals(Set.of("MEDECIN"), response.roles());
    verify(users)
        .findByUsernameIgnoreCaseOrEmailIgnoreCase(
            "DOCTOR@EXAMPLE.TEST", "DOCTOR@EXAMPLE.TEST");
    verify(refreshTokens).save(any(RefreshTokenEntity.class));
  }

  @Test
  void loginRejectsUnknownIdentifier() {
    when(users.findByUsernameIgnoreCaseOrEmailIgnoreCase("unknown", "unknown"))
        .thenReturn(Optional.empty());

    assertThrows(
        BadCredentialsException.class,
        () -> authService.login(new LoginRequest("unknown", "password")));
    verify(passwordEncoder, never()).matches(any(), any());
    verify(refreshTokens, never()).save(any(RefreshTokenEntity.class));
  }

  @Test
  void loginRejectsDisabledUser() {
    UserEntity disabledUser =
        new UserEntity(
            UUID.randomUUID(),
            "doctor",
            "doctor@example.test",
            "encoded",
            "Dr Demo",
            false,
            Instant.now(),
            Set.of(Role.MEDECIN));
    when(users.findByUsernameIgnoreCaseOrEmailIgnoreCase("doctor", "doctor"))
        .thenReturn(Optional.of(disabledUser));

    assertThrows(
        BadCredentialsException.class,
        () -> authService.login(new LoginRequest("doctor", "password")));
    verify(passwordEncoder, never()).matches(any(), any());
    verify(refreshTokens, never()).save(any(RefreshTokenEntity.class));
  }

  @Test
  void loginRejectsIncorrectPassword() {
    when(users.findByUsernameIgnoreCaseOrEmailIgnoreCase("doctor", "doctor"))
        .thenReturn(Optional.of(user));
    when(passwordEncoder.matches("wrong-password", "encoded")).thenReturn(false);

    assertThrows(
        BadCredentialsException.class,
        () -> authService.login(new LoginRequest("doctor", "wrong-password")));
    verify(refreshTokens, never()).save(any(RefreshTokenEntity.class));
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
    when(users.existsByUsernameIgnoreCase("doctor")).thenReturn(true);

    assertThrows(
        ConflictException.class,
        () ->
            authService.createUser(
                new CreateUserRequest(
                    "doctor", "new@example.test", "password", "New Doctor", Set.of(Role.MEDECIN))));
    verify(users, never()).save(any(UserEntity.class));
  }

  @Test
  void createUserAcceptsSingleRoleAndStoresEnabledEncodedAccount() {
    when(users.existsByUsernameIgnoreCase("new-doctor")).thenReturn(false);
    when(users.existsByEmailIgnoreCase("doctor@example.test")).thenReturn(false);
    when(passwordEncoder.encode("password")).thenReturn("encoded-password");
    when(users.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

    UserProfileResponse response =
        authService.createUser(
            new CreateUserRequest(
                " new-doctor ",
                " doctor@example.test ",
                "password",
                " New Doctor ",
                null,
                Role.MEDECIN));

    assertEquals("new-doctor", response.username());
    assertEquals("doctor@example.test", response.email());
    assertTrue(response.active());
    ArgumentCaptor<UserEntity> createdUser = ArgumentCaptor.forClass(UserEntity.class);
    verify(users).save(createdUser.capture());
    assertEquals(Set.of(Role.MEDECIN), createdUser.getValue().getRoles());
    assertTrue(createdUser.getValue().isEnabled());
    assertEquals("encoded-password", createdUser.getValue().getPasswordHash());
  }

  @Test
  void createUserListsAccountsByRepositoryOrder() {
    when(users.findAllByOrderByUsernameAsc()).thenReturn(List.of(user));

    assertEquals(List.of("doctor"), authService.getUsers().stream().map(UserProfileResponse::username).toList());
  }

  @Test
  void deleteUserRejectsDeletingCurrentAccount() {
    when(users.findById(user.getId())).thenReturn(Optional.of(user));

    assertThrows(ConflictException.class, () -> authService.deleteUser(user.getId(), "DOCTOR"));

    verify(refreshTokens, never()).deleteByUser(any());
    verify(passwordResetTokens, never()).deleteByUser(any());
    verify(users, never()).delete(any(UserEntity.class));
  }

  @Test
  void deleteUserRemovesTokensBeforeDeletingOtherAccount() {
    when(users.findById(user.getId())).thenReturn(Optional.of(user));

    authService.deleteUser(user.getId(), "administrator");

    verify(refreshTokens).deleteByUser(user);
    verify(passwordResetTokens).deleteByUser(user);
    verify(users).delete(user);
  }
}

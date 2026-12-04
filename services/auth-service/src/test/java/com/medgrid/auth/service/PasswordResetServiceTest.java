package com.medgrid.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.auth.model.PasswordResetConfirmation;
import com.medgrid.auth.model.PasswordResetToken;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.PasswordResetTokenRepository;
import com.medgrid.auth.repository.RefreshTokenRepository;
import com.medgrid.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
  @Mock private UserRepository users;
  @Mock private PasswordResetTokenRepository resetTokens;
  @Mock private RefreshTokenRepository refreshTokens;
  @Mock private PasswordEncoder passwordEncoder;
  private final StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
  @Mock private Environment environment;

  private PasswordResetService passwordResetService;
  private UserEntity user;

  @BeforeEach
  void setUp() {
    passwordResetService =
        new PasswordResetService(
            users,
            resetTokens,
            refreshTokens,
            passwordEncoder,
            beanFactory.getBeanProvider(JavaMailSender.class),
            environment,
            "",
            "http://localhost:5173",
            "no-reply@medgrid.local",
            1800);
    user =
        new UserEntity(
            UUID.randomUUID(),
            "doctor",
            "doctor@example.test",
            "old-hash",
            "Dr Demo",
            true,
            Instant.now(),
            Set.of(Role.MEDECIN));
  }

  @Test
  void resetPasswordUpdatesHashConsumesTokenAndRevokesRefreshTokens() throws Exception {
    String rawToken = "reset-token";
    PasswordResetToken token =
        new PasswordResetToken(hash(rawToken), user, Instant.now().plusSeconds(120));
    when(resetTokens.findByTokenForUpdate(hash(rawToken))).thenReturn(Optional.of(token));
    when(passwordEncoder.encode("new-password")).thenReturn("new-hash");

    passwordResetService.resetPassword(new PasswordResetConfirmation(rawToken, "new-password"));

    assertEquals("new-hash", user.getPasswordHash());
    assertFalse(token.isUsableAt(Instant.now()));
    verify(refreshTokens).deleteByUser(user);
  }

  @Test
  void resetPasswordRejectsExpiredToken() throws Exception {
    String rawToken = "expired-token";
    PasswordResetToken token = new PasswordResetToken(hash(rawToken), user, Instant.now());
    when(resetTokens.findByTokenForUpdate(hash(rawToken))).thenReturn(Optional.of(token));

    assertThrows(
        PasswordResetTokenException.class,
        () ->
            passwordResetService.resetPassword(
                new PasswordResetConfirmation(rawToken, "new-password")));
    verify(passwordEncoder, never()).encode("new-password");
    verify(refreshTokens, never()).deleteByUser(user);
  }

  @Test
  void resetPasswordRejectsPreviouslyUsedToken() throws Exception {
    String rawToken = "used-token";
    PasswordResetToken token =
        new PasswordResetToken(hash(rawToken), user, Instant.now().plusSeconds(120));
    token.markUsed();
    when(resetTokens.findByTokenForUpdate(hash(rawToken))).thenReturn(Optional.of(token));

    assertThrows(
        PasswordResetTokenException.class,
        () ->
            passwordResetService.resetPassword(
                new PasswordResetConfirmation(rawToken, "new-password")));
    verify(passwordEncoder, never()).encode("new-password");
  }

  private static String hash(String token) throws Exception {
    return HexFormat.of()
        .formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
  }
}

package com.medgrid.auth.service;

import com.medgrid.auth.model.PasswordResetConfirmation;
import com.medgrid.auth.model.PasswordResetRequest;
import com.medgrid.auth.model.PasswordResetToken;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.PasswordResetTokenRepository;
import com.medgrid.auth.repository.RefreshTokenRepository;
import com.medgrid.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {
  private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private final UserRepository userRepository;
  private final PasswordResetTokenRepository tokenRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final ObjectProvider<JavaMailSender> mailSenderProvider;
  private final Environment environment;
  private final String mailHost;
  private final String frontendBaseUrl;
  private final String fromAddress;
  private final long tokenTtlSeconds;

  public PasswordResetService(
      UserRepository userRepository,
      PasswordResetTokenRepository tokenRepository,
      RefreshTokenRepository refreshTokenRepository,
      PasswordEncoder passwordEncoder,
      ObjectProvider<JavaMailSender> mailSenderProvider,
      Environment environment,
      @Value("${spring.mail.host:}") String mailHost,
      @Value("${medgrid.frontend.base-url:http://localhost:5173}") String frontendBaseUrl,
      @Value("${medgrid.mail.from:no-reply@medgrid.local}") String fromAddress,
      @Value("${medgrid.security.password-reset.ttl-seconds:1800}") long tokenTtlSeconds) {
    this.userRepository = userRepository;
    this.tokenRepository = tokenRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.passwordEncoder = passwordEncoder;
    this.mailSenderProvider = mailSenderProvider;
    this.environment = environment;
    this.mailHost = mailHost;
    this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
    this.fromAddress = fromAddress;
    this.tokenTtlSeconds = tokenTtlSeconds;
  }

  @Transactional
  public void requestReset(PasswordResetRequest request) {
    Optional<UserEntity> matchingUser =
        userRepository.findByEmailIgnoreCase(request.email().trim()).filter(UserEntity::isEnabled);
    if (matchingUser.isEmpty()) {
      return;
    }

    UserEntity user = matchingUser.get();
    String rawToken = createToken();
    tokenRepository.deleteByUser(user);
    PasswordResetToken token =
        tokenRepository.save(
            new PasswordResetToken(
                hashToken(rawToken), user, Instant.now().plusSeconds(tokenTtlSeconds)));
    if (!sendResetEmail(user, rawToken)) {
      tokenRepository.delete(token);
    }
  }

  @Transactional
  public void resetPassword(PasswordResetConfirmation request) {
    PasswordResetToken token =
        tokenRepository
            .findByTokenForUpdate(hashToken(request.token()))
            .filter(value -> value.getUser().isEnabled())
            .filter(value -> value.isUsableAt(Instant.now()))
            .orElseThrow(PasswordResetTokenException::new);
    token.getUser().setPasswordHash(passwordEncoder.encode(request.password()));
    token.markUsed();
    refreshTokenRepository.deleteByUser(token.getUser());
  }

  private boolean sendResetEmail(UserEntity user, String rawToken) {
    String resetUrl = frontendBaseUrl + "/reset-password?token=" + rawToken;
    if (mailHost == null || mailHost.isBlank()) {
      if (environment.acceptsProfiles(Profiles.of("dev"))) {
        LOGGER.warn("SMTP is not configured; development password reset link: {}", resetUrl);
        return true;
      }
      LOGGER.error("Password reset email delivery is unavailable: SMTP is not configured");
      return false;
    }

    JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
    if (mailSender == null) {
      LOGGER.error("Password reset email delivery is unavailable: JavaMailSender is not configured");
      return false;
    }
    try {
      SimpleMailMessage message = new SimpleMailMessage();
      message.setFrom(fromAddress);
      message.setTo(user.getEmail());
      message.setSubject("Réinitialisation de votre mot de passe MedGrid");
      message.setText(
          "Bonjour "
              + user.getFullName()
              + ",\n\nUtilisez ce lien pour choisir un nouveau mot de passe :\n"
              + resetUrl
              + "\n\nCe lien expire dans "
              + Math.max(1, tokenTtlSeconds / 60)
              + " minutes et ne peut être utilisé qu’une seule fois.");
      mailSender.send(message);
      return true;
    } catch (MailException exception) {
      if (environment.acceptsProfiles(Profiles.of("dev"))) {
        LOGGER.warn("SMTP delivery failed; development password reset link: {}", resetUrl);
        return true;
      }
      LOGGER.error("Password reset email delivery failed for user id={}", user.getId(), exception);
      return false;
    }
  }

  private static String createToken() {
    byte[] bytes = new byte[32];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static String hashToken(String token) {
    try {
      return HexFormat.of()
          .formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }
}

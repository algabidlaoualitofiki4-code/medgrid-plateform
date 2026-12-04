package com.medgrid.auth.service;

import com.medgrid.auth.model.CreateUserRequest;
import com.medgrid.auth.model.LoginRequest;
import com.medgrid.auth.model.RefreshTokenEntity;
import com.medgrid.auth.model.RefreshTokenRequest;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.TokenResponse;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.model.UserProfileResponse;
import com.medgrid.auth.repository.PasswordResetTokenRepository;
import com.medgrid.auth.repository.RefreshTokenRepository;
import com.medgrid.auth.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);
  private static final int MAX_LOGGED_IDENTIFIER_LENGTH = 180;

  private final UserRepository userRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final PasswordResetTokenRepository passwordResetTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenService tokenService;
  private final long refreshTtlSeconds;

  public AuthService(
      UserRepository userRepository,
      RefreshTokenRepository refreshTokenRepository,
      PasswordResetTokenRepository passwordResetTokenRepository,
      PasswordEncoder passwordEncoder,
      JwtTokenService tokenService,
      @Value("${medgrid.security.jwt.refresh-token-ttl-seconds:28800}") long refreshTtlSeconds) {
    this.userRepository = userRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.passwordResetTokenRepository = passwordResetTokenRepository;
    this.passwordEncoder = passwordEncoder;
    this.tokenService = tokenService;
    this.refreshTtlSeconds = refreshTtlSeconds;
  }

  @Transactional
  public TokenResponse login(LoginRequest request) {
    String identifier =
        request == null || request.username() == null ? "" : request.username().trim();
    if (identifier.isEmpty()) {
      throw rejectLogin(identifier, "user-not-found");
    }

    Optional<UserEntity> matchingUser =
        userRepository.findByUsernameIgnoreCaseOrEmailIgnoreCase(identifier, identifier);
    if (matchingUser.isEmpty()) {
      throw rejectLogin(identifier, "user-not-found");
    }

    UserEntity user = matchingUser.get();
    if (!user.isEnabled()) {
      throw rejectLogin(identifier, "account-disabled");
    }
    if (request.password() == null
        || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw rejectLogin(identifier, "password-mismatch");
    }
    return issueTokenPair(user);
  }

  private static BadCredentialsException rejectLogin(String identifier, String reason) {
    String safeIdentifier =
        identifier.isEmpty()
            ? "<empty>"
            : identifier
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{Cntrl}]", "?");
    if (safeIdentifier.length() > MAX_LOGGED_IDENTIFIER_LENGTH) {
      safeIdentifier = safeIdentifier.substring(0, MAX_LOGGED_IDENTIFIER_LENGTH);
    }
    LOGGER.warn("Login rejected for identifier='{}': {}", safeIdentifier, reason);
    return new BadCredentialsException("Invalid credentials");
  }

  @Transactional
  public TokenResponse refresh(RefreshTokenRequest request) {
    RefreshTokenEntity existing =
        refreshTokenRepository
            .findByTokenHashForUpdate(tokenService.hashRefreshToken(request.refreshToken()))
            .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid"));
    if (existing.isRevoked() || !existing.getExpiresAt().isAfter(Instant.now())) {
      throw new InvalidTokenException("Refresh token is expired or revoked");
    }
    existing.revoke();
    refreshTokenRepository.save(existing);
    return issueTokenPair(existing.getUser());
  }

  @Transactional
  public void logout(RefreshTokenRequest request) {
    RefreshTokenEntity token =
        refreshTokenRepository
            .findByTokenHashForUpdate(tokenService.hashRefreshToken(request.refreshToken()))
            .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid"));
    token.revoke();
    refreshTokenRepository.save(token);
  }

  @Transactional(readOnly = true)
  public UserProfileResponse getCurrentUser(String username) {
    return toProfile(findUser(username));
  }

  @Transactional(readOnly = true)
  public java.util.List<UserProfileResponse> getUsers() {
    return userRepository.findAllByOrderByUsernameAsc().stream()
        .map(AuthService::toProfile)
        .toList();
  }

  @Transactional
  public UserProfileResponse createUser(CreateUserRequest request) {
    String username = request.username().trim();
    String email = request.email().trim();
    if (userRepository.existsByUsernameIgnoreCase(username)) {
      throw new ConflictException("Username is already in use");
    }
    if (userRepository.existsByEmailIgnoreCase(email)) {
      throw new ConflictException("Email is already in use");
    }
    UserEntity user =
        new UserEntity(
            UUID.randomUUID(),
            username,
            email,
            passwordEncoder.encode(request.password()),
            request.fullName().trim(),
            true,
            Instant.now(),
            request.resolvedRoles());
    return toProfile(userRepository.save(user));
  }

  @Transactional
  public void deleteUser(UUID userId, String currentUsername) {
    UserEntity user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    if (user.getUsername().equalsIgnoreCase(currentUsername)) {
      throw new ConflictException("You cannot delete your own account");
    }
    refreshTokenRepository.deleteByUser(user);
    passwordResetTokenRepository.deleteByUser(user);
    userRepository.delete(user);
  }

  private TokenResponse issueTokenPair(UserEntity user) {
    String refreshToken = tokenService.createRefreshToken();
    Instant now = Instant.now();
    refreshTokenRepository.save(
        new RefreshTokenEntity(
            UUID.randomUUID(),
            user,
            tokenService.hashRefreshToken(refreshToken),
            now.plusSeconds(refreshTtlSeconds),
            now));
    Set<String> roles =
        user.getRoles().stream().map(Role::name).collect(Collectors.toUnmodifiableSet());
    return new TokenResponse(
        tokenService.createAccessToken(user),
        refreshToken,
        "Bearer",
        tokenService.getAccessTtlSeconds(),
        user.getUsername(),
        roles);
  }

  private UserEntity findUser(String username) {
    return userRepository
        .findByUsername(username)
        .orElseThrow(() -> new ResourceNotFoundException("User not found"));
  }

  private static UserProfileResponse toProfile(UserEntity user) {
    return new UserProfileResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        user.getFullName(),
        user.getRoles().stream().map(Role::name).collect(Collectors.toUnmodifiableSet()),
        user.isActive());
  }
}

package com.medgrid.auth.service;

import com.medgrid.auth.model.CreateUserRequest;
import com.medgrid.auth.model.LoginRequest;
import com.medgrid.auth.model.RefreshTokenRequest;
import com.medgrid.auth.model.TokenResponse;
import com.medgrid.auth.model.UserProfileResponse;
import com.medgrid.auth.model.RefreshTokenEntity;
import com.medgrid.auth.repository.RefreshTokenRepository;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.UserEntity;
import com.medgrid.auth.repository.UserRepository;
import com.medgrid.auth.service.JwtTokenService;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private final UserRepository userRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final AuthenticationManager authenticationManager;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenService tokenService;
  private final long refreshTtlSeconds;

  public AuthService(
      UserRepository userRepository,
      RefreshTokenRepository refreshTokenRepository,
      AuthenticationManager authenticationManager,
      PasswordEncoder passwordEncoder,
      JwtTokenService tokenService,
      @Value("${medgrid.security.jwt.refresh-token-ttl-seconds:28800}") long refreshTtlSeconds) {
    this.userRepository = userRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.authenticationManager = authenticationManager;
    this.passwordEncoder = passwordEncoder;
    this.tokenService = tokenService;
    this.refreshTtlSeconds = refreshTtlSeconds;
  }

  @Transactional
  public TokenResponse login(LoginRequest request) {
    Authentication authentication =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.username(), request.password()));
    UserEntity user =
        userRepository
            .findByUsername(authentication.getName())
            .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
    return issueTokenPair(user);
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

  @Transactional
  public UserProfileResponse createUser(CreateUserRequest request) {
    if (userRepository.existsByUsername(request.username())) {
      throw new ConflictException("Username is already in use");
    }
    if (userRepository.existsByEmail(request.email())) {
      throw new ConflictException("Email is already in use");
    }
    UserEntity user =
        new UserEntity(
            UUID.randomUUID(),
            request.username(),
            request.email(),
            passwordEncoder.encode(request.password()),
            request.fullName(),
            true,
            Instant.now(),
            Set.copyOf(request.roles()));
    return toProfile(userRepository.save(user));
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

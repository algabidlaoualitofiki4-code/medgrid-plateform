package com.medgrid.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medgrid.auth.model.CreateUserRequest;
import com.medgrid.auth.model.LoginRequest;
import com.medgrid.auth.model.RefreshTokenRequest;
import com.medgrid.auth.model.Role;
import com.medgrid.auth.model.TokenResponse;
import com.medgrid.auth.model.UserProfileResponse;
import com.medgrid.auth.service.AuthService;
import com.medgrid.auth.service.RsaKeyProvider;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthControllerTest {
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    AuthService authService =
        new AuthService(null, null, null, null, null, 3600) {
          @Override
          public TokenResponse login(LoginRequest request) {
            return new TokenResponse(
                "access",
                "refresh",
                "Bearer",
                900,
                request.username(),
                Set.of(Role.MEDECIN.name()));
          }

          @Override
          public TokenResponse refresh(RefreshTokenRequest request) {
            return new TokenResponse(
                "new-access", "new-refresh", "Bearer", 900, "doctor", Set.of(Role.MEDECIN.name()));
          }

          @Override
          public void logout(RefreshTokenRequest request) {}

          @Override
          public UserProfileResponse createUser(CreateUserRequest request) {
            return new UserProfileResponse(
                java.util.UUID.randomUUID(),
                request.username(),
                request.email(),
                request.fullName(),
                Set.of(Role.MEDECIN.name()),
                true);
          }

          @Override
          public java.util.List<UserProfileResponse> getUsers() {
            return java.util.List.of(
                new UserProfileResponse(
                    java.util.UUID.randomUUID(),
                    "admin",
                    "admin@medgrid.local",
                    "Admin",
                    Set.of(Role.ADMIN.name()),
                    true));
          }
        };
    RsaKeyProvider keyProvider = new RsaKeyProvider("", "");
    mockMvc =
        MockMvcBuilders.standaloneSetup(
                new AuthController(authService, null), new JwksController(keyProvider))
            .build();
  }

  @Test
  void loginReturnsTokenResponse() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"doctor\",\"password\":\"secret\"}"))
        .andExpect(status().isOk())
        .andExpect(content().json("{\"tokenType\":\"Bearer\",\"username\":\"doctor\"}"));
  }

  @Test
  void refreshReturnsRotatedTokens() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"old-refresh\"}"))
        .andExpect(status().isOk())
        .andExpect(
            content().json("{\"accessToken\":\"new-access\",\"refreshToken\":\"new-refresh\"}"));
  }

  @Test
  void logoutReturnsNoContent() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"refresh\"}"))
        .andExpect(status().isNoContent());
  }

  @Test
  void createUserReturnsCreatedProfile() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"username\":\"new-doctor\",\"email\":\"new@example.test\","
                        + "\"password\":\"secret\",\"fullName\":\"New Doctor\","
                        + "\"role\":\"MEDECIN\"}"))
        .andExpect(status().isCreated())
        .andExpect(content().json("{\"username\":\"new-doctor\",\"active\":true}"));
  }

  @Test
  void usersReturnsExistingAccounts() throws Exception {
    mockMvc
        .perform(get("/api/v1/auth/users"))
        .andExpect(status().isOk())
        .andExpect(content().json("[{\"username\":\"admin\",\"email\":\"admin@medgrid.local\"}]"));
  }

  @Test
  void jwksReturnsPublicSigningKey() throws Exception {
    mockMvc
        .perform(get("/.well-known/jwks.json"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(content().json("{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\"}]}"));
  }
}

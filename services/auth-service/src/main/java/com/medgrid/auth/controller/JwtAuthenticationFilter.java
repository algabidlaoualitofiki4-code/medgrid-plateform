package com.medgrid.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.auth.service.InvalidTokenException;
import com.medgrid.auth.service.JwtTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private final JwtTokenService tokenService;
  private final ObjectMapper objectMapper;

  public JwtAuthenticationFilter(JwtTokenService tokenService, ObjectMapper objectMapper) {
    this.tokenService = tokenService;
    this.objectMapper = objectMapper;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (authorization != null && authorization.startsWith("Bearer ")) {
      try {
        Map<String, Object> claims = tokenService.verifyAccessToken(authorization.substring(7));
        Object rawRoles = claims.get("roles");
        if (!(rawRoles instanceof List<?> roles)) {
          throw new InvalidTokenException("Token roles are invalid");
        }
        List<SimpleGrantedAuthority> authorities =
            roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        UsernamePasswordAuthenticationToken authentication =
            new UsernamePasswordAuthenticationToken(
                claims.get("preferred_username"), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
      } catch (InvalidTokenException exception) {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        String correlationId = request.getHeader("X-Correlation-Id");
        if (correlationId == null || correlationId.isBlank()) {
          correlationId = "unknown";
        }
        response.setHeader("X-Correlation-Id", correlationId);
        objectMapper.writeValue(
            response.getWriter(),
            Map.of(
                "type",
                "about:blank",
                "title",
                "Unauthorized",
                "status",
                HttpServletResponse.SC_UNAUTHORIZED,
                "detail",
                "The bearer token is invalid",
                "instance",
                request.getRequestURI(),
                "traceId",
                correlationId,
                "timestamp",
                Instant.now().toString()));
        return;
      }
    }
    filterChain.doFilter(request, response);
  }
}

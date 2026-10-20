package com.doan.sflow.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;

class AuthServiceValidationTest {
  private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
  private final AuthService service =
      new AuthService(jdbc, mock(JwtService.class), mock(PermissionCacheService.class));

  @Test
  void rejectsTenantLoginForMalformedTenantCodeBeforeDatabaseAccess() {
    BusinessException error =
        assertThrows(
            BusinessException.class, () -> service.login("../tenant", "alice", "password"));

    assertEquals("MSG-32", error.getCode());
    assertEquals(404, error.getStatus().value());
  }

  @Test
  void requiresTenantScopeWhenChangingPassword() {
    Jwt platformToken =
        Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject("7")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();

    BusinessException error =
        assertThrows(
            BusinessException.class,
            () ->
                service.changePassword(
                    platformToken, "current", "new-password-123", "new-password-123"));

    assertEquals("MSG-16", error.getCode());
    assertEquals(403, error.getStatus().value());
  }

  @Test
  void rejectsMismatchedPasswordConfirmation() {
    Jwt tenantToken =
        Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject("7")
            .claim("tenant", "acme")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();

    BusinessException error =
        assertThrows(
            BusinessException.class,
            () ->
                service.changePassword(
                    tenantToken, "current", "new-password-123", "different-password"));

    assertEquals("MSG-58", error.getCode());
    assertEquals(400, error.getStatus().value());
  }
}

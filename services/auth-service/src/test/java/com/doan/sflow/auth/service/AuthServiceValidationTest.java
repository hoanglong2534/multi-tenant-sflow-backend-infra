package com.doan.sflow.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.tenancy.TenantContext;
import java.time.Instant;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;

class AuthServiceValidationTest {
  private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
  private final AuthService service =
      new AuthService(
          jdbc,
          mock(DataSource.class),
          mock(JwtService.class),
          mock(PermissionCacheService.class));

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

  private Jwt tenantToken() {
    return Jwt.withTokenValue("token")
        .header("alg", "HS256")
        .subject("7")
        .claim("tenant", "acme")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(60))
        .build();
  }

  @Test
  void rejectsFutureBirthDate() {
    BusinessException error =
        assertThrows(
            BusinessException.class,
            () -> service.updateProfile(tenantToken(), Map.of("birthDate", "2999-01-01")));

    assertEquals("MSG-58", error.getCode());
    assertEquals(400, error.getStatus().value());
  }

  @Test
  void acceptsValidPngAvatarAndRejectsNonImage() {
    byte[] png =
        Base64.getDecoder()
            .decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC");
    Map<String, Object> result =
        service.updateAvatar(
            tenantToken(), new MockMultipartFile("file", "avatar.png", "image/png", png));

    assertTrue(String.valueOf(result.get("avatarUrl")).startsWith("data:image/png;base64,"));

    BusinessException error =
        assertThrows(
            BusinessException.class,
            () ->
                service.updateAvatar(
                    tenantToken(),
                    new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes())));
    assertEquals("MSG-84", error.getCode());
    assertEquals(400, error.getStatus().value());
  }

  @Test
  void bindsTenantContextAroundTenantLoginLookup() {
    JdbcTemplate tenantJdbc = mock(JdbcTemplate.class);
    JdbcTemplate masterJdbc = mock(JdbcTemplate.class);
    when(masterJdbc.queryForMap(anyString(), any(Object[].class)))
        .thenReturn(Map.of("display_name", "PTIT", "status", "ACTIVE"));
    List<String> contextsSeenByTenantQueries = new ArrayList<>();
    when(tenantJdbc.queryForList(anyString(), any(Object[].class)))
        .thenAnswer(
            invocation -> {
              contextsSeenByTenantQueries.add(TenantContext.current());
              return List.of(
                  Map.of(
                      "id", 5L,
                      "username", "ptit_admin",
                      "password_hash", new BCryptPasswordEncoder().encode("Sflow@2026"),
                      "status", "ACTIVE",
                      "must_change_password", true,
                      "privacy_notice_ack", false));
            });
    JwtService jwt = mock(JwtService.class);
    when(jwt.generateTenantToken(5L, "ptit", 8 * 60 * 60)).thenReturn("token");
    AuthService service =
        new AuthService(tenantJdbc, masterJdbc, jwt, mock(PermissionCacheService.class));

    Map<String, Object> result = service.login("ptit", "ptit_admin", "Sflow@2026");

    assertEquals(List.of("ptit"), contextsSeenByTenantQueries);
    assertNull(TenantContext.current());
    assertEquals("token", result.get("token"));
  }
}

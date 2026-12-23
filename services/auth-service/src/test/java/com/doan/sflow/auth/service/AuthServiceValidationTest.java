package com.doan.sflow.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.doan.sflow.auth.repository.AuthContractRepository;
import com.doan.sflow.auth.repository.AuthUserRepository;
import com.doan.sflow.auth.repository.TenantAuditLogRepository;
import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.security.AccessTokenRevocationStore;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.repository.PasswordResetTokenRepository;
import com.doan.sflow.master.repository.PlatformAuditLogRepository;
import com.doan.sflow.master.repository.SystemAdminRepository;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.master.repository.TenantRepository;
import com.doan.sflow.tenancy.TenantContext;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;

class AuthServiceValidationTest {
  private final TenantRepository tenants = mock(TenantRepository.class);
  private final AuthContractRepository authRepository = mock(AuthContractRepository.class);
  private final AuthUserRepository users = mock(AuthUserRepository.class);
  private final TenantAuditLogRepository audits = mock(TenantAuditLogRepository.class);
  private final AuthContractService service =
      new AuthContractServiceImpl(
          tenants,
          mock(SystemAdminRepository.class),
          mock(PasswordResetTokenRepository.class),
          mock(PlatformAuditLogRepository.class),
          mock(TenantPlanRepository.class),
          authRepository,
          users,
          audits,
          mock(JwtService.class),
          mock(PermissionCacheService.class),
          mock(PasswordResetMailOutbox.class),
          mock(RefreshSessions.class),
          mock(AccessTokenRevocationStore.class));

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
            BusinessException.class, () -> service.updateProfile(tenantToken(), Map.of("birthDate", "2999-01-01")));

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
    TenantRepository tenants = mock(TenantRepository.class);
    when(tenants.findByCode("ptit"))
        .thenReturn(Optional.of(Tenant.builder().code("ptit").status("ACTIVE").build()));
    AuthUserRepository users = mock(AuthUserRepository.class);
    List<String> contextsSeenByTenantQueries = new ArrayList<>();
    when(users.findByUsernameForUpdate("ptit_admin"))
        .thenAnswer(
            invocation -> {
              contextsSeenByTenantQueries.add(TenantContext.current());
              return Optional.of(
                  User.builder()
                      .id(5L)
                      .username("ptit_admin")
                      .passwordHash(new BCryptPasswordEncoder().encode("Sflow@2026"))
                      .fullName("PTIT Admin")
                      .status("ACTIVE")
                      .mustChangePassword(true)
                      .privacyNoticeAck(false)
                      .failedLoginAttempts(0)
                      .lockedUntil(OffsetDateTime.now().minusDays(1))
                      .language("vi")
                      .createdAt(OffsetDateTime.now())
                      .updatedAt(OffsetDateTime.now())
                      .build());
            });
    when(users.markSuccessfulLogin(eq(5L), any(OffsetDateTime.class))).thenReturn(1);
    JwtService jwt = mock(JwtService.class);
    when(jwt.issueTenantToken(5L, "ptit", 8 * 60 * 60))
        .thenReturn(new JwtService.IssuedToken("token", Instant.parse("2026-03-17T00:00:00Z")));
    AccessTokenRevocationStore revocations = mock(AccessTokenRevocationStore.class);
    AuthContractService service =
        new AuthContractServiceImpl(
            tenants,
            mock(SystemAdminRepository.class),
            mock(PasswordResetTokenRepository.class),
            mock(PlatformAuditLogRepository.class),
            mock(TenantPlanRepository.class),
            mock(AuthContractRepository.class),
            users,
            mock(TenantAuditLogRepository.class),
            jwt,
            mock(PermissionCacheService.class),
            mock(PasswordResetMailOutbox.class),
            mock(RefreshSessions.class),
            revocations);

    Map<String, Object> result = service.login("ptit", "ptit_admin", "Sflow@2026");

    assertEquals(List.of("ptit"), contextsSeenByTenantQueries);
    assertNull(TenantContext.current());
    assertEquals("token", result.get("token"));
  }
}

package com.doan.sflow.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tools.jackson.databind.ObjectMapper;

class TenantFilterTest {
  private final TenantFilter filter =
      new TenantFilter(mock(ObjectMapper.class), mock(JdbcTemplate.class), "internal-token");

  @AfterEach
  void resetContext() {
    SecurityContextHolder.clearContext();
    TenantContext.clear();
  }

  @Test
  void refreshRoutesAcceptRequestsWithoutBearer() throws Exception {
    for (String path : java.util.List.of("/api/t/ptit/auth/refresh", "/api/admin/auth/refresh")) {
      var seen = new AtomicReference<>("handler-not-called");
      filter.doFilter(new MockHttpServletRequest("POST", path), new MockHttpServletResponse(),
          (req, res) -> seen.set(TenantContext.current()));
      assertNull(seen.get());
    }
  }

  @Test
  void preLoginRouteKeepsTenantContextUnboundForMasterRegistryAccess() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/t/ptit/auth/login");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> contextSeenByHandler = new AtomicReference<>("handler-not-called");

    filter.doFilter(
        request, response, (req, res) -> contextSeenByHandler.set(TenantContext.current()));

    assertNull(contextSeenByHandler.get());
    assertEquals("ptit", request.getAttribute("sflow.tenant"));
  }

  @Test
  void tenantRouteBindsContextFromJwtAndClearsItAfterwards() throws Exception {
    Jwt jwt =
        Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject("7")
            .claim("tenant", "ptit")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/t/users");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> contextSeenByHandler = new AtomicReference<>("handler-not-called");

    filter.doFilter(
        request, response, (req, res) -> contextSeenByHandler.set(TenantContext.current()));

    assertEquals("ptit", contextSeenByHandler.get());
    assertNull(TenantContext.current());
  }

  @Test
  void internalPermissionEvictionUsesInternalTokenWithoutTenantJwt() throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/internal/permissions/evict");
    request.addHeader("X-Internal-Token", "internal-token");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> contextSeenByHandler = new AtomicReference<>("handler-not-called");

    filter.doFilter(
        request, response, (req, res) -> contextSeenByHandler.set(TenantContext.current()));

    assertEquals(200, response.getStatus());
    assertNull(contextSeenByHandler.get());
    assertNull(TenantContext.current());
  }

  @Test
  void internalPermissionEvictionRejectsMissingInternalToken() throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", "/internal/permissions/evict");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> contextSeenByHandler = new AtomicReference<>("handler-not-called");

    filter.doFilter(
        request, response, (req, res) -> contextSeenByHandler.set("handler-called"));

    assertEquals(403, response.getStatus());
    assertEquals("handler-not-called", contextSeenByHandler.get());
  }
}

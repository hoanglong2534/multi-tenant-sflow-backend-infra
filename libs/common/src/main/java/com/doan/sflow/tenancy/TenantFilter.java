package com.doan.sflow.tenancy;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/** Nạp tenant từ JWT đã xác thực; chỉ các route đăng nhập công khai mới lấy mã từ URL. */
public class TenantFilter extends OncePerRequestFilter {
  private final ObjectMapper objectMapper;
  private final JdbcTemplate jdbc;
  private final String internalToken;

  public TenantFilter(ObjectMapper objectMapper, JdbcTemplate jdbc, String internalToken) {
    this.objectMapper = objectMapper;
    this.jdbc = jdbc;
    this.internalToken = internalToken;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    boolean internal = isInternalApi(request);
    if (internal && !validInternalToken(request)) {
      writeForbidden(response);
      return;
    }
    String tenantCode = internal ? tenantCodeFromInternalPath(request) : tenantCodeFromPreLoginPath(request);
    // Public pre-login routes carry the tenant in the URL but must still read the master
    // registry (tenant branding, reset tokens), so the context stays unbound here. AuthService
    // binds it explicitly around the statements that touch the tenant database.
    boolean preLoginRoute = !internal && tenantCode != null;
    if (Boolean.TRUE.equals(request.getAttribute("sflow.internal.tenant-not-found"))) {
      writeNotFound(response);
      return;
    }
    if (isPlatformApi(request) && !isPublicPlatformAuthentication(request)) {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      // Let Spring Security return 401 when no valid bearer token was supplied. This filter only
      // rejects a tenant-scoped token used against a platform endpoint.
      if (authentication instanceof JwtAuthenticationToken jwtAuthentication
          && hasTenantClaim(jwtAuthentication)) {
        writeForbidden(response);
        return;
      }
    }
    if (tenantCode == null && (isTenantApi(request) || isInternalUserCall(request))) {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
        writeUnauthorized(response);
        return;
      }
      tenantCode = jwtAuthentication.getToken().getClaimAsString("tenant");
      if (tenantCode == null || tenantCode.isBlank()) {
        writeForbidden(response);
        return;
      }
    }

    // Platform metadata endpoints address a tenant in the URL but must query the
    // master database. Binding TenantContext here would route JdbcTemplate to the
    // tenant database before the controller can read public.tenants.
    boolean bindTenantContext = (!internal || isInternalUserCall(request)) && !preLoginRoute;
    if (tenantCode != null && bindTenantContext) {
      try {
        TenantContext.set(tenantCode);
      } catch (IllegalArgumentException invalidTenant) {
        writeNotFound(response);
        return;
      }
    }
    request.setAttribute("sflow.tenant", tenantCode);
    try {
      chain.doFilter(request, response);
    } finally {
      TenantContext.clear();
    }
  }

  private boolean isInternalApi(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path.equals("/internal") || path.startsWith("/internal/");
  }

  private boolean validInternalToken(HttpServletRequest request) {
    String provided = request.getHeader("X-Internal-Token");
    return internalToken != null && !internalToken.isBlank() && provided != null
        && MessageDigest.isEqual(internalToken.getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8));
  }

  private String tenantCodeFromInternalPath(HttpServletRequest request) {
    String path = request.getRequestURI();
    String prefix = "/internal/tenants/";
    if (!path.startsWith(prefix)) return null;
    String tenantCode = path.substring(prefix.length()).split("/", 2)[0];
    if (!tenantCode.matches("^[a-z0-9-]{3,30}$")) {
      request.setAttribute("sflow.internal.tenant-not-found", Boolean.TRUE);
      return null;
    }
    Boolean exists = jdbc.queryForObject(
        "select exists(select 1 from public.tenants where code=?)", Boolean.class, tenantCode);
    if (!Boolean.TRUE.equals(exists)) {
      request.setAttribute("sflow.internal.tenant-not-found", Boolean.TRUE);
      return null;
    }
    return tenantCode;
  }

  private boolean isInternalUserCall(HttpServletRequest request) {
    String path = request.getRequestURI();
    return isInternalApi(request)
        && !path.startsWith("/internal/tenants/")
        && !path.equals("/internal/tenants")
        && !("POST".equals(request.getMethod()) && "/internal/permissions/evict".equals(path));
  }

  private String tenantCodeFromPreLoginPath(HttpServletRequest request) {
    String path = request.getRequestURI();
    if (!path.startsWith("/api/t/")) {
      return null;
    }
    String[] parts = path.split("/");
    if (parts.length < 6 || !"auth".equals(parts[4])) {
      return null;
    }
    String route = path.substring(path.indexOf("/api/t/") + "/api/t/".length());
    String[] routeParts = route.split("/");
    boolean loginInfo =
        routeParts.length == 3
            && "auth".equals(routeParts[1])
            && "login-info".equals(routeParts[2])
            && "GET".equals(request.getMethod());
    boolean login =
        routeParts.length == 3
            && "auth".equals(routeParts[1])
            && ("login".equals(routeParts[2]) || "refresh".equals(routeParts[2]))
            && "POST".equals(request.getMethod());
    boolean forgot =
        routeParts.length == 3
            && "auth".equals(routeParts[1])
            && "forgot-password".equals(routeParts[2])
            && "POST".equals(request.getMethod());
    boolean reset =
        routeParts.length == 3
            && "auth".equals(routeParts[1])
            && "reset-password".equals(routeParts[2])
            && "POST".equals(request.getMethod());
    boolean verify =
        routeParts.length == 4
            && "auth".equals(routeParts[1])
            && "reset-password".equals(routeParts[2])
            && "verify".equals(routeParts[3])
            && "POST".equals(request.getMethod());
    if (!(loginInfo || login || forgot || reset || verify)) {
      return null;
    }
    return parts[3];
  }

  private boolean isTenantApi(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path.startsWith("/api/")
        && !path.startsWith("/api/admin/")
        && !path.startsWith("/api/public/")
        && !path.startsWith("/api/payment/")
        && !path.startsWith("/api/reports/admin/");
  }

  private boolean isPlatformApi(HttpServletRequest request) {
    return request.getRequestURI().startsWith("/api/admin/");
  }

  private boolean isPublicPlatformAuthentication(HttpServletRequest request) {
    String path = request.getRequestURI();
    if (!path.startsWith("/api/admin/auth/")) return false;
    String suffix = path.substring("/api/admin/auth/".length());
    return "POST".equals(request.getMethod())
        && ("login".equals(suffix)
            || "refresh".equals(suffix)
            || "forgot-password".equals(suffix)
            || "reset-password".equals(suffix)
            || "reset-password/verify".equals(suffix));
  }

  private boolean hasTenantClaim(JwtAuthenticationToken authentication) {
    String tenant = authentication.getToken().getClaimAsString("tenant");
    return tenant != null && !tenant.isBlank();
  }

  private void writeForbidden(HttpServletResponse response) throws IOException {
    response.setStatus(HttpStatus.FORBIDDEN.value());
    response.setContentType("application/json");
    ApiError error =
        ApiError.builder().code("MSG-30").message("Tenant context is missing or invalid").build();
    objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(error));
  }

  private void writeUnauthorized(HttpServletResponse response) throws IOException {
    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    response.setContentType("application/json");
    ApiError error = ApiError.builder().code("MSG-16")
        .message("Cần đăng nhập hoặc mã thông báo không hợp lệ").build();
    objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(error));
  }

  private void writeNotFound(HttpServletResponse response) throws IOException {
    response.setStatus(HttpStatus.NOT_FOUND.value());
    response.setContentType("application/json");
    ApiError error = ApiError.builder().code("MSG-32").message("Không tìm thấy doanh nghiệp").build();
    objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(error));
  }
}

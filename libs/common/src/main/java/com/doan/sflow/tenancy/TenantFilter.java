package com.doan.sflow.tenancy;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** Nạp tenant từ JWT đã xác thực; chỉ các route đăng nhập công khai mới lấy mã từ URL. */
public class TenantFilter extends OncePerRequestFilter {
    private final ObjectMapper objectMapper;

    public TenantFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String tenantCode = tenantCodeFromPreLoginPath(request);
        if (isPlatformApi(request) && !isPublicPlatformAuthentication(request)) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                    || hasTenantClaim(jwtAuthentication)) {
                writeForbidden(response);
                return;
            }
        }
        if (tenantCode == null && isTenantApi(request)) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
                tenantCode = jwtAuthentication.getToken().getClaimAsString("tenant");
            }
            if (tenantCode == null || tenantCode.isBlank()) {
                writeForbidden(response);
                return;
            }
        }

        if (tenantCode != null) {
            try {
                TenantContext.set(tenantCode);
            } catch (IllegalArgumentException invalidTenant) {
                writeForbidden(response);
                return;
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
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
        boolean loginInfo = routeParts.length == 3 && "auth".equals(routeParts[1])
                && "login-info".equals(routeParts[2])
                && "GET".equals(request.getMethod());
        boolean login = routeParts.length == 3 && "auth".equals(routeParts[1])
                && "login".equals(routeParts[2])
                && "POST".equals(request.getMethod());
        boolean forgot = routeParts.length == 3 && "auth".equals(routeParts[1])
                && "forgot-password".equals(routeParts[2])
                && "POST".equals(request.getMethod());
        boolean reset = routeParts.length == 3 && "auth".equals(routeParts[1])
                && "reset-password".equals(routeParts[2])
                && "POST".equals(request.getMethod());
        boolean verify = routeParts.length == 4 && "auth".equals(routeParts[1])
                && "reset-password".equals(routeParts[2])
                && "verify".equals(routeParts[3]) && "POST".equals(request.getMethod());
        if (!(loginInfo || login || forgot || reset || verify)) {
            return null;
        }
        return parts[3];
    }

    private boolean isTenantApi(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/")
                && !path.startsWith("/api/admin/")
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
                && ("login".equals(suffix) || "forgot-password".equals(suffix)
                || "reset-password".equals(suffix) || "reset-password/verify".equals(suffix));
    }

    private boolean hasTenantClaim(JwtAuthenticationToken authentication) {
        String tenant = authentication.getToken().getClaimAsString("tenant");
        return tenant != null && !tenant.isBlank();
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/json");
        ApiError error = ApiError.builder().code("MSG-30").message("Tenant context is missing or invalid").build();
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(error));
    }
}

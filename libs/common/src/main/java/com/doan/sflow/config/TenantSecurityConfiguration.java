package com.doan.sflow.config;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.security.AccessTokenRevocationStore;
import com.doan.sflow.security.AccessTokenRevocationValidator;
import com.doan.sflow.tenancy.TenantFilter;
import com.doan.sflow.response.RequestIdFilter;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

/** Xác thực JWT và nạp ngữ cảnh tenant dùng chung cho các service. */
@Configuration
public class TenantSecurityConfiguration {
  @Bean
  TenantFilter tenantFilter(ObjectMapper objectMapper, JdbcTemplate jdbc,
      @Value("${sflow.security.internal-token:}") String internalToken) {
    return new TenantFilter(objectMapper, jdbc, internalToken);
  }

  @Bean
  JwtDecoder sflowJwtDecoder(
      @Value("${sflow.security.jwt-secret-base64}") String secretBase64,
      AccessTokenRevocationStore revocationStore) {
    if (secretBase64 == null || secretBase64.isBlank()) {
      throw new IllegalStateException("SFLOW_JWT_SECRET_BASE64 phải được cấu hình");
    }
    byte[] secret = Base64.getDecoder().decode(secretBase64);
    if (secret.length < 32) {
      throw new IllegalStateException("SFLOW_JWT_SECRET_BASE64 phải giải mã thành ít nhất 32 byte");
    }
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withSecretKey(new SecretKeySpec(secret, "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    OAuth2TokenValidator<Jwt> defaults = JwtValidators.createDefault();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            defaults, new AccessTokenRevocationValidator(revocationStore)));
    return decoder;
  }

  @Bean
  SecurityFilterChain sflowSecurityFilterChain(
      HttpSecurity http,
      TenantFilter tenantFilter,
      ObjectMapper objectMapper,
      JwtDecoder sflowJwtDecoder)
      throws Exception {
    DefaultBearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
    BearerTokenResolver resolver =
        request ->
            isPreLogin(request.getMethod(), request.getRequestURI())
                    || isPublicPlatformAuthentication(request.getMethod(), request.getRequestURI())
                ? null
                : defaultResolver.resolve(request);

    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/actuator/health/**",
                        "/api/public/**",
                        "/api/payment/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/t/*/auth/login-info")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/t/*/auth/login",
                        "/api/t/*/auth/refresh",
                        "/api/t/*/auth/forgot-password",
                        "/api/t/*/auth/reset-password/**")
                    .permitAll()
                    .requestMatchers(
                        HttpMethod.POST,
                        "/api/admin/auth/login",
                        "/api/admin/auth/refresh",
                        "/api/admin/auth/forgot-password",
                        "/api/admin/auth/reset-password/**")
                    .permitAll()
                    .requestMatchers("/internal/tenants", "/internal/tenants/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, "/internal/permissions/evict")
                    .permitAll()
                    .requestMatchers("/internal/**")
                    .authenticated()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            exceptions ->
                exceptions
                    .authenticationEntryPoint(
                        (request, response, cause) ->
                            writeError(
                                objectMapper,
                                response,
                                401,
                                "MSG-16",
                                "Cần đăng nhập hoặc mã thông báo không hợp lệ"))
                    .accessDeniedHandler(
                        (request, response, cause) ->
                            writeError(
                                objectMapper,
                                response,
                                403,
                                "MSG-30",
                                "Bạn không có quyền truy cập tài nguyên này")))
        .oauth2ResourceServer(
            resource ->
                resource
                    .bearerTokenResolver(resolver)
                    .authenticationEntryPoint(
                        (request, response, cause) ->
                            writeError(
                                objectMapper,
                                response,
                                401,
                                "MSG-16",
                                "Cần đăng nhập hoặc mã thông báo không hợp lệ"))
                    .jwt(jwt -> jwt.decoder(sflowJwtDecoder)))
        .addFilterAfter(tenantFilter, BearerTokenAuthenticationFilter.class);
    return http.build();
  }

  @Bean
  FilterRegistrationBean<TenantFilter> tenantFilterRegistration(TenantFilter tenantFilter) {
    FilterRegistrationBean<TenantFilter> registration = new FilterRegistrationBean<>(tenantFilter);
    registration.setEnabled(false);
    registration.setOrder(Ordered.LOWEST_PRECEDENCE);
    return registration;
  }

  @Bean
  FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
    FilterRegistrationBean<RequestIdFilter> registration =
        new FilterRegistrationBean<>(new RequestIdFilter());
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }

  private boolean isPreLogin(String method, String path) {
    if (!path.startsWith("/api/t/")) return false;
    String[] parts = path.split("/");
    if (parts.length < 6 || !"auth".equals(parts[4])) return false;
    String route = path.substring(path.indexOf("/api/t/") + "/api/t/".length());
    String[] routeParts = route.split("/");
    if (routeParts.length < 3) return false;
    String endpoint = routeParts[2];
    return ("GET".equals(method) && "login-info".equals(endpoint) && routeParts.length == 3)
        || ("POST".equals(method)
            && (("login".equals(endpoint) || "forgot-password".equals(endpoint)
                    || "reset-password".equals(endpoint))
                || ("reset-password".equals(endpoint) && routeParts.length == 4
                    && "verify".equals(routeParts[3]))));
  }

  private boolean isPublicPlatformAuthentication(String method, String path) {
    if (!path.startsWith("/api/admin/auth/") || !"POST".equals(method)) return false;
    String route = path.substring("/api/admin/auth/".length());
    return "login".equals(route)
        || "forgot-password".equals(route)
        || "reset-password".equals(route)
        || "reset-password/verify".equals(route);
  }

  private void writeError(
      ObjectMapper mapper,
      jakarta.servlet.http.HttpServletResponse response,
      int status,
      String code,
      String message)
      throws java.io.IOException {
    response.setStatus(status);
    response.setContentType("application/json");
    mapper.writeValue(
        response.getOutputStream(),
        ApiResponse.fail(ApiError.builder().code(code).message(message).build()));
  }
}

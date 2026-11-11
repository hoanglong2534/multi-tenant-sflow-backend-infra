package com.doan.sflow.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/** Emits one structured request/response summary without logging bodies or credentials. */
@Slf4j
public class RequestAuditFilter extends OncePerRequestFilter {
  public static final String HANDLER_CLASS = RequestAuditFilter.class.getName() + ".handlerClass";
  public static final String HANDLER_METHOD = RequestAuditFilter.class.getName() + ".handlerMethod";
  private static final ObjectMapper JSON = new ObjectMapper();
  private final String serviceName;

  public RequestAuditFilter(String serviceName) {
    this.serviceName = serviceName;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    ContentCachingResponseWrapper wrapped = new ContentCachingResponseWrapper(response);
    long started = System.nanoTime();
    try {
      chain.doFilter(request, wrapped);
    } finally {
      long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
      String handlerClass = value(request.getAttribute(HANDLER_CLASS), "unresolved");
      String handlerMethod = value(request.getAttribute(HANDLER_METHOD), "unresolved");
      int status = wrapped.getStatus();
      String level = status >= 500 ? "error" : status >= 400 ? "warn" : "info";
      String errorCode = value(MDC.get("errorCode"), "-");
      String errorMessage = value(MDC.get("errorMessage"), "-");
      Map<String, Object> audit = new LinkedHashMap<>();
      audit.put("event", "http_request");
      audit.put("timestamp", Instant.now().toString());
      audit.put("service", serviceName);
      audit.put("method", request.getMethod());
      audit.put("path", request.getRequestURI());
      audit.put("query", request.getQueryString() == null ? "-" : request.getQueryString());
      audit.put("requestContentType", value(request.getContentType(), "-"));
      audit.put("requestContentLength", request.getContentLengthLong());
      audit.put("status", status);
      audit.put("responseContentType", value(wrapped.getContentType(), "-"));
      audit.put("responseBytes", wrapped.getContentSize());
      audit.put("durationMs", durationMs);
      audit.put("handlerClass", handlerClass);
      audit.put("handlerMethod", handlerMethod);
      audit.put("requestId", value(request.getAttribute("sflow.requestId"), "-"));
      audit.put("tenant", value(request.getAttribute("sflow.tenant"), "-"));
      audit.put("username", username());
      audit.put("errorCode", errorCode);
      audit.put("errorMessage", errorMessage);
      String message = toJson(audit);
      if ("error".equals(level)) log.error(message);
      else if ("warn".equals(level)) log.warn(message);
      else log.info(message);
      wrapped.copyBodyToResponse();
    }
  }

  private static String username() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      return "-";
    }
    if (authentication instanceof JwtAuthenticationToken jwt) {
      String username = jwt.getToken().getClaimAsString("username");
      if (username == null || username.isBlank()) {
        username = jwt.getToken().getClaimAsString("preferred_username");
      }
      return value(username, value(jwt.getName(), "-"));
    }
    return value(authentication.getName(), "-");
  }

  private static String toJson(Map<String, Object> audit) {
    try {
      return JSON.writeValueAsString(audit);
    } catch (JsonProcessingException exception) {
      return "{\"event\":\"http_request\",\"serializationError\":true}";
    }
  }

  private static String value(Object value, String fallback) {
    return value == null || value.toString().isBlank() ? fallback : value.toString();
  }
}

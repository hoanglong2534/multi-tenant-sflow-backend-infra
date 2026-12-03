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
import org.springframework.web.filter.OncePerRequestFilter;

/** Emits one structured request/response summary without buffering or logging bodies. */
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
    long started = System.nanoTime();
    try {
      chain.doFilter(request, response);
    } finally {
      long durationNanos = System.nanoTime() - started;
      String handlerClass = value(request.getAttribute(HANDLER_CLASS), "unresolved");
      String handlerMethod = value(request.getAttribute(HANDLER_METHOD), "unresolved");
      int status = response.getStatus();
      String level = status >= 500 ? "error" : status >= 400 ? "warn" : "info";
      String errorCode = value(MDC.get("errorCode"), "-");
      String requestId = value(request.getAttribute("sflow.requestId"), "-");
      String path = request.getRequestURI();
      String timestamp = Instant.now().toString();
      Map<String, Object> audit = new LinkedHashMap<>();
      audit.put("event", "http_request");
      audit.put("@timestamp", timestamp);
      audit.put("timestamp", timestamp);
      audit.put("service", serviceName);
      audit.put("service.name", serviceName);
      audit.put("trace.id", requestId);
      audit.put("requestId", requestId);
      audit.put("method", request.getMethod());
      audit.put("http.request.method", request.getMethod());
      audit.put("path", path);
      audit.put("url.path", path);
      audit.put("requestContentType", value(request.getContentType(), "-"));
      audit.put("requestContentLength", request.getContentLengthLong());
      audit.put("status", status);
      audit.put("http.response.status_code", status);
      audit.put("responseContentType", value(response.getContentType(), "-"));
      audit.put("responseBytes", response.getHeader("Content-Length"));
      audit.put("durationMs", TimeUnit.NANOSECONDS.toMillis(durationNanos));
      audit.put("event.duration", durationNanos);
      audit.put("handlerClass", handlerClass);
      audit.put("handlerMethod", handlerMethod);
      audit.put("tenant", value(request.getAttribute("sflow.tenant"), "-"));
      audit.put("errorCode", errorCode);
      String message = toJson(audit);
      if ("error".equals(level)) log.error(message);
      else if ("warn".equals(level)) log.warn(message);
      else log.info(message);
    }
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

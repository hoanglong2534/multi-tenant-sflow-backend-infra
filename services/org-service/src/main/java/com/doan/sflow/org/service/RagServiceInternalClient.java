package com.doan.sflow.org.service;

import com.doan.sflow.tenancy.TenantContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Gọi các điểm cuối nội bộ của `rag-service` (hợp đồng §6.2 — kiểu A:
 * chuyển tiếp mã thông báo của người đang thao tác, kèm `X-Internal-Token`):
 * <ul>
 *   <li>{@code GET /internal/personal-data/{userId}} — xuất dữ liệu cá nhân,</li>
 *   <li>{@code POST /internal/personal-data/{userId}/anonymize} — xoá phiên hỏi đáp khi ẩn danh,</li>
 *   <li>{@code GET /internal/storage/knowledge-files} — dung lượng tệp tri thức.</li>
 * </ul>
 * Lỗi của rag-service không chặn nghiệp vụ org-service: trả `null` và ghi cảnh báo.
 */
@Component
public class RagServiceInternalClient {
  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(3))
      .build();
  private final String baseUrl;
  private final String internalToken;
  private final ObjectMapper mapper = new ObjectMapper();

  public RagServiceInternalClient(
      @Value("${sflow.rag-service.base-url:http://rag-service:8086}") String baseUrl,
      @Value("${sflow.security.internal-token:}") String internalToken) {
    this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "http://rag-service:8086" : baseUrl;
    this.internalToken = internalToken;
  }

  /** Trả danh mục dữ liệu cá nhân của người dùng trong rag-service, hoặc `null` khi không gọi được. */
  @SuppressWarnings("unchecked")
  public Map<String, Object> fetchPersonalData(long userId) {
    return call(request(HttpRequest.newBuilder(), "GET", "/internal/personal-data/" + userId));
  }

  /** Xoá toàn bộ phiên hỏi đáp của người dùng; trả `{deletedSessions, deletedMessages}` hoặc `null`. */
  @SuppressWarnings("unchecked")
  public Map<String, Object> anonymizePersonalData(long userId) {
    return call(request(HttpRequest.newBuilder()
        .POST(HttpRequest.BodyPublishers.ofString("{}")), "POST",
        "/internal/personal-data/" + userId + "/anonymize"));
  }

  /** Tổng dung lượng tệp tri thức của tenant, hoặc `null` khi không gọi được. */
  @SuppressWarnings("unchecked")
  public Map<String, Object> fetchKnowledgeStorageBytes() {
    return call(request(HttpRequest.newBuilder(), "GET", "/internal/storage/knowledge-files"));
  }

  private HttpRequest request(HttpRequest.Builder body, String method, String path) {
    body.uri(URI.create(baseUrl + path))
        .timeout(Duration.ofSeconds(5))
        .header("X-Internal-Token", internalToken == null ? "" : internalToken)
        .header("Accept", MediaType.APPLICATION_JSON_VALUE);
    forwardUserAuthorization().ifPresent(token -> body.header(HttpHeaders.AUTHORIZATION, token));
    if ("POST".equals(method)) body.header("Content-Type", MediaType.APPLICATION_JSON_VALUE);
    return body.build();
  }

  /** Kiểu A: chuyển tiếp nguyên văn mã thông báo của người đang thao tác. */
  private java.util.Optional<String> forwardUserAuthorization() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
      String header = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
      if (header != null && !header.isBlank()) return java.util.Optional.of(header);
    }
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication
        && jwtAuthentication.getPrincipal() instanceof Jwt jwt) {
      return java.util.Optional.of("Bearer " + jwt.getTokenValue());
    }
    return java.util.Optional.empty();
  }

  private Map<String, Object> call(HttpRequest request) {
    try {
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        log.warn("rag-service internal call failed: {} -> {}", request.uri(), response.statusCode());
        return null;
      }
      Map<String, Object> envelope = mapper.readValue(response.body(), Map.class);
      Object data = envelope.get("data");
      return data instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    } catch (Exception ex) {
      log.warn("rag-service internal call to {} failed", request.uri(), ex);
      return null;
    }
  }

  private static final org.slf4j.Logger log =
      org.slf4j.LoggerFactory.getLogger(RagServiceInternalClient.class);
}

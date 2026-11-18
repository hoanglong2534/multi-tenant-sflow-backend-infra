package com.doan.sflow.org.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Gọi điểm cuối nội bộ của `auth-service`. Hiện tại chỉ dùng để buộc làm mới
 * bộ đệm quyền (`POST /internal/permissions/evict`) sau khi đổi chức danh,
 * vai trò mặc định của chức danh hoặc khoá/mở khoá người dùng.
 * Lỗi của auth-service không chặn nghiệp vụ org-service.
 */
@Component
public class AuthServiceInternalClient {
  private final HttpClient http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(3))
      .build();
  private final String baseUrl;
  private final String internalToken;

  public AuthServiceInternalClient(
      @Value("${sflow.auth-service.base-url:http://auth-service:8081}") String baseUrl,
      @Value("${sflow.security.internal-token:}") String internalToken) {
    this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "http://auth-service:8081" : baseUrl;
    this.internalToken = internalToken;
  }

  /** Xoá bộ đệm quyền của một người dùng; lỗi chỉ ghi cảnh báo, không ném. */
  public void evictPermissionCache(long userId) {
    try {
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(baseUrl + "/internal/permissions/evict"))
          .timeout(Duration.ofSeconds(5))
          .header("X-Internal-Token", internalToken == null ? "" : internalToken)
          .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
          .POST(HttpRequest.BodyPublishers.ofString("{\"userId\":" + userId + "}"))
          .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() < 200 || response.statusCode() >= 300)
        org.slf4j.LoggerFactory.getLogger(AuthServiceInternalClient.class)
            .warn("auth-service internal evict failed: {}", response.statusCode());
    } catch (Exception ex) {
      org.slf4j.LoggerFactory.getLogger(AuthServiceInternalClient.class)
          .warn("auth-service internal evict to {} failed", baseUrl, ex);
    }
  }
}

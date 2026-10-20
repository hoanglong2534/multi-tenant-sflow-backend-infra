package com.doan.sflow.auth.security;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RateLimitFilter extends OncePerRequestFilter {
  private static final long WINDOW_LIMIT = 30;
  private static final Duration WINDOW = Duration.ofMinutes(1);
  private final StringRedisTemplate redis;
  private final ObjectMapper mapper;

  public RateLimitFilter(StringRedisTemplate redis, ObjectMapper mapper) {
    this.redis = redis;
    this.mapper = mapper;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !"POST".equalsIgnoreCase(request.getMethod())
        || !request.getRequestURI().startsWith("/api/t/")
            && !request.getRequestURI().startsWith("/api/admin/auth/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String address = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    String key = "sflow:rate:auth:" + address + ":" + request.getRequestURI();
    Long hits = redis.opsForValue().increment(key);
    if (hits != null && hits == 1L) redis.expire(key, WINDOW);
    if (hits != null && hits > WINDOW_LIMIT) {
      response.setStatus(429);
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      mapper.writeValue(
          response.getOutputStream(),
          ApiResponse.fail(
              ApiError.builder()
                  .code("MSG-17")
                  .message("Vượt giới hạn yêu cầu; vui lòng thử lại sau một phút.")
                  .build()));
      return;
    }
    chain.doFilter(request, response);
  }
}

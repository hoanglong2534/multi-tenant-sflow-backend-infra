package com.doan.sflow.security;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;


@Component
public class AccessTokenRevocationStore {
  public static final long ACCESS_TOKEN_TTL_SECONDS = 8 * 60 * 60;
  private static final Duration WATERMARK_TTL = Duration.ofSeconds(ACCESS_TOKEN_TTL_SECONDS + 300);
  private static final DefaultRedisScript<Long> MARK = new DefaultRedisScript<>(
      """
      local cur = redis.call('GET', KEYS[1])
      local v = tonumber(ARGV[1])
      if not cur or v >= tonumber(cur) then
        redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
        return 1
      end
      return 0
      """,
      Long.class);

  private final StringRedisTemplate redis;

  public AccessTokenRevocationStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public static String scope(String tenantCode) {
    return tenantCode == null || tenantCode.isBlank() ? "platform" : "tenant:" + tenantCode;
  }

  public void markIssued(String tenantCode, long userId, Instant issuedAt) {
    if (issuedAt == null) return;
    redis.execute(
        MARK,
        List.of(key(tenantCode, userId)),
        Long.toString(issuedAt.getEpochSecond()),
        Long.toString(WATERMARK_TTL.getSeconds()));
  }

  public boolean isRevoked(String tenantCode, long userId, Instant issuedAt) {
    if (issuedAt == null) return true;
    String value = redis.opsForValue().get(key(tenantCode, userId));
    if (value == null || value.isBlank()) return false;
    try {
      long minIssuedAt = Long.parseLong(value);
      return issuedAt.getEpochSecond() < minIssuedAt;
    } catch (NumberFormatException ex) {
      return true;
    }
  }

  private String key(String tenantCode, long userId) {
    return "sflow:auth:atver:" + scope(tenantCode) + ":" + userId;
  }
}

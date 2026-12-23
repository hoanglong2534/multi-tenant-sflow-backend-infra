package com.doan.sflow.auth.service;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class RefreshSessions {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Duration LIFETIME = Duration.ofDays(7);
  // Keep the original deadline. A concurrent logout or rotation must win over stale reads.
  private static final DefaultRedisScript<Long> ROTATE = new DefaultRedisScript<>("""
      if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
      redis.call('SET', KEYS[1], ARGV[2], 'KEEPTTL')
      return 1
      """, Long.class);
  private final StringRedisTemplate redis;
  private final JwtService jwt;

  private String key(String tenant, String sid) {
    return "sflow:refresh:" + (tenant == null ? "admin" : "tenant:" + tenant) + ":" + sid;
  }

  private String random() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private String fingerprint(String token, String passwordHash) {
    try {
      return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
          .digest((token + ":" + passwordHash).getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  Map<String, Object> start(String tenant, long id, String passwordHash) {
    String sid = random();
    String token = sid + "." + random();
    redis.opsForValue().set(key(tenant, sid), id + ":" + fingerprint(token, passwordHash), LIFETIME);
    return tokens(tenant, id, sid, token);
  }

  record Account(String passwordHash, String status, OffsetDateTime lockedUntil) {}

  Map<String, Object> rotate(String tenant, String token,
      java.util.function.LongFunction<Account> lookup) {
    if (token == null || !token.matches("[A-Za-z0-9_-]{43}[.][A-Za-z0-9_-]{43}")) throw invalid();
    String sid = token.substring(0, 43);
    String key = key(tenant, sid);
    String stored = redis.opsForValue().get(key);
    if (stored == null) throw invalid();
    long id = Long.parseLong(stored.substring(0, stored.indexOf(':')));
    Account account = lookup.apply(id);
    if (account == null || !"ACTIVE".equals(account.status())
        || (account.lockedUntil() != null && account.lockedUntil().isAfter(OffsetDateTime.now()))
        || !stored.equals(id + ":" + fingerprint(token, account.passwordHash()))) throw invalid();
    String next = sid + "." + random();
    String value = id + ":" + fingerprint(next, account.passwordHash());
    if (!Long.valueOf(1).equals(redis.execute(ROTATE, List.of(key), stored, value))) throw invalid();
    return tokens(tenant, id, sid, next);
  }

  void revoke(Jwt access) {
    String sid = access.getClaimAsString("sid");
    if (sid != null) redis.delete(key(access.getClaimAsString("tenant"), sid));
  }

  private Map<String, Object> tokens(String tenant, long id, String sid, String refresh) {
    long ttl = AuthContractServiceImpl.TOKEN_TTL;
    return Map.of("token", jwt.encode(id, tenant, ttl, sid),
        "expiresAt", Instant.now().plusSeconds(ttl).toString(), "refreshToken", refresh);
  }

  private BusinessException invalid() {
    return new BusinessException("MSG-16", "Mã làm mới không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
  }
}

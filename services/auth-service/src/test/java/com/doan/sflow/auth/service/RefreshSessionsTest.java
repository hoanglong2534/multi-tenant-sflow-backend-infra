package com.doan.sflow.auth.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.security.AccessTokenRevocationStore;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.security.oauth2.jwt.Jwt;

class RefreshSessionsTest {
  @Test
  @SuppressWarnings("unchecked")
  void rotatesWithinScopeAndRejectsReplayPasswordChangesAndLogout() {
    var redis = mock(StringRedisTemplate.class);
    ValueOperations<String, String> values = mock(ValueOperations.class);
    var data = new HashMap<String, String>();
    when(redis.opsForValue()).thenReturn(values);
    doAnswer(i -> data.put(i.getArgument(0), i.getArgument(1)))
        .when(values).set(anyString(), anyString(), eq(Duration.ofDays(7)));
    when(values.get(anyString())).thenAnswer(i -> data.get(i.getArgument(0)));
    when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString()))
        .thenAnswer(i -> {
          List<String> keys = i.getArgument(1);
          return data.replace(keys.getFirst(), i.getArgument(2), i.getArgument(3)) ? 1L : 0L;
        });
    when(redis.delete(anyString())).thenAnswer(i -> data.remove(i.getArgument(0)) != null);
    var jwt = mock(JwtService.class);
    when(jwt.issue(eq(7L), eq("acme"), eq(28800L), anyString()))
        .thenReturn(new JwtService.IssuedToken("access", Instant.parse("2026-03-17T00:00:00Z")));
    var revocations = mock(AccessTokenRevocationStore.class);
    var sessions = new RefreshSessions(redis, jwt, revocations);
    var account = new RefreshSessions.Account("hash", "ACTIVE", null);
    String token = (String) sessions.start("acme", 7, "hash").get("refreshToken");
    verify(revocations).markIssued("acme", 7L, Instant.parse("2026-03-17T00:00:00Z"));
    assertThrows(BusinessException.class, () -> sessions.rotate(null, token, id -> account));
    assertThrows(BusinessException.class, () -> sessions.rotate("other", token, id -> account));
    assertThrows(BusinessException.class, () -> sessions.rotate("acme", token,
        id -> new RefreshSessions.Account("changed", "ACTIVE", null)));
    var next = (String) sessions.rotate("acme", token, id -> account).get("refreshToken");
    assertNotEquals(token, next);
    assertThrows(BusinessException.class, () -> sessions.rotate("acme", token, id -> account));
    sessions.revoke(Jwt.withTokenValue("access").header("alg", "HS256")
        .subject("7").claim("tenant", "acme").claim("sid", token.substring(0, 43)).build());
    assertThrows(BusinessException.class, () -> sessions.rotate("acme", next, id -> account));
    verify(revocations, times(2)).markIssued(eq("acme"), eq(7L), any(Instant.class));
  }
}

package com.doan.sflow.auth.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class PermissionCacheService {
  private final JdbcTemplate jdbc;
  private final Cache<String, Set<String>> cache =
      Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(60)).maximumSize(20_000).build();

  public PermissionCacheService(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Set<String> getPermissions(Long userId, String tenantCode) {
    return cache.get(
        tenantCode + ":" + userId,
        key ->
            Set.copyOf(
                jdbc.query(
                    "select distinct rp.permission_code from user_roles ur join role_permissions rp"
                        + " on rp.role_id=ur.role_id where ur.user_id=?",
                    (rs, row) -> rs.getString(1),
                    userId)));
  }

  public void evict(Long userId, String tenantCode) {
    cache.invalidate(tenantCode + ":" + userId);
  }
}

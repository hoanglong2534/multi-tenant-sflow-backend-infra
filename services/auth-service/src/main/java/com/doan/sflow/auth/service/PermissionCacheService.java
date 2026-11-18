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
                    "select distinct rp.permission_code from role_permissions rp where rp.role_id in ("
                        + "select role_id from user_roles where user_id=? union "
                        + "select pr.role_id from position_roles pr join users u on"
                        + " u.position_id=pr.position_id where u.id=?)",
                    (rs, row) -> rs.getString(1),
                    userId,
                    userId)));
  }

  public void evict(Long userId, String tenantCode) {
    cache.invalidate(tenantCode + ":" + userId);
  }

  /** Xoá mọi mục cache quyền của người dùng (mọi tenant) — dùng khi đổi chức danh/vai trò. */
  public void evictUser(Long userId) {
    String suffix = ":" + userId;
    cache.asMap().keySet().removeIf(key -> key.endsWith(suffix));
  }
}

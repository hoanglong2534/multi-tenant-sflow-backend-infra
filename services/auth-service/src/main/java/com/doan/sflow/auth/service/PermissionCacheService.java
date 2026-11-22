package com.doan.sflow.auth.service;

import com.doan.sflow.auth.repository.AuthJpaSupport;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class PermissionCacheService {
  private final AuthJpaSupport jpa;
  private final Cache<String, Set<String>> cache =
      Caffeine.newBuilder().expireAfterWrite(Duration.ofSeconds(60)).maximumSize(20_000).build();

  public PermissionCacheService(AuthJpaSupport jpa) {
    this.jpa = jpa;
  }

  public Set<String> getPermissions(Long userId, String tenantCode) {
    return cache.get(
        tenantCode + ":" + userId,
        key ->
            Set.copyOf(jpa.findPermissionCodes(userId)));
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

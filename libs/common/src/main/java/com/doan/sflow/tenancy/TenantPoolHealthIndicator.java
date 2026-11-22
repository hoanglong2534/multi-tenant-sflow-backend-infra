package com.doan.sflow.tenancy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

/**
 * Chỉ báo bể kết nối của doanh nghiệp (`/actuator/health`, khối `tenantPools`) — `04` §4.7.
 * Bao giờ UP: bể mở được bao nhiêu báo bấy nhiêu, thiếu bể là lỗi provisioning của từng
 * doanh nghiệp chứ không phải lỗi sức khoẻ của service.
 */
@Component("tenantPoolsHealthIndicator")
public class TenantPoolHealthIndicator implements HealthIndicator {
  private final ObjectProvider<TenantDatabaseDataSource> dataSource;

  public TenantPoolHealthIndicator(ObjectProvider<TenantDatabaseDataSource> dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Health health() {
    TenantDatabaseDataSource router = dataSource.getIfAvailable();
    Map<String, Object> details = new LinkedHashMap<>();
    if (router == null) {
      details.put("mode", "shared-master");
      details.put("openPools", 0);
      details.put("pools", List.of());
      return Health.status(Status.UP).withDetails(details).build();
    }
    List<Map<String, Object>> pools = new ArrayList<>();
    for (TenantDatabaseDataSource.PoolStats stats : router.poolStats()) {
      pools.add(Map.of(
          "tenant", stats.getTenantCode(),
          "idle", stats.getIdle(),
          "active", stats.getActive()));
    }
    details.put("mode", "database-per-tenant");
    details.put("openPools", pools.size());
    details.put("pools", pools);
    return Health.status(Status.UP).withDetails(details).build();
  }
}

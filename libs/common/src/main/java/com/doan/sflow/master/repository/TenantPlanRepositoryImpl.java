package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.ServicePackage;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.domain.master.TenantSubscription;
import com.doan.sflow.master.dto.TenantPlan;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;

/** Ghép subscription active và package fallback bằng repository JPA, không dùng SQL trong service. */
@Repository
public class TenantPlanRepositoryImpl implements TenantPlanRepository {

  private static final List<String> CURRENT_STATUSES = List.of("ACTIVE", "PENDING");

  private final TenantRepository tenants;
  private final TenantSubscriptionRepository subscriptions;
  private final ServicePackageRepository packages;
  private final ObjectMapper mapper = new ObjectMapper();

  public TenantPlanRepositoryImpl(
      TenantRepository tenants,
      TenantSubscriptionRepository subscriptions,
      ServicePackageRepository packages) {
    this.tenants = tenants;
    this.subscriptions = subscriptions;
    this.packages = packages;
  }

  @Override
  public TenantPlan findByTenantCode(String tenantCode) {
    Tenant tenant = tenants.findByCode(tenantCode).orElse(null);
    if (tenant == null) return TenantPlan.builder().build();
    ServicePackage current = currentPackage(tenant);
    // left join cũ trả features_json NULL khi tenant chưa có gói -> coalesce(tickets, true).
    if (current == null) return TenantPlan.builder().ticketsEnabled(true).build();
    return TenantPlan.builder()
        .packageName(current.getPackageName())
        .maxUsers(current.getMaxUsers())
        .maxTicketsPerMonth(current.getMaxTicketsPerMonth())
        .ticketsEnabled(feature(current.getFeaturesJson(), "tickets", true))
        .reportEnabled(feature(current.getFeaturesJson(), "report", false))
        .aiEnabled(feature(current.getFeaturesJson(), "ai", false))
        .build();
  }

  @Override
  public TenantPlan findPackageFeaturesByTenantCode(String tenantCode) {
    Tenant tenant = tenants.findByCode(tenantCode).orElse(null);
    if (tenant == null || tenant.getPackageId() == null)
      return TenantPlan.builder().ticketsEnabled(true).build();
    ServicePackage pkg = packages.findById(tenant.getPackageId()).orElse(null);
    if (pkg == null) return TenantPlan.builder().ticketsEnabled(true).build();
    return TenantPlan.builder()
        .ticketsEnabled(feature(pkg.getFeaturesJson(), "tickets", true))
        .reportEnabled(feature(pkg.getFeaturesJson(), "report", false))
        .aiEnabled(feature(pkg.getFeaturesJson(), "ai", false))
        .build();
  }

  private ServicePackage currentPackage(Tenant tenant) {
    List<TenantSubscription> active =
        subscriptions.findCurrent(tenant.getId(), CURRENT_STATUSES, LocalDate.now());
    if (!active.isEmpty()) {
      ServicePackage subscribed = packages.findById(active.getFirst().getPackageId()).orElse(null);
      if (subscribed != null) return subscribed;
    }
    return tenant.getPackageId() == null
        ? null
        : packages.findById(tenant.getPackageId()).orElse(null);
  }

  private boolean feature(String featuresJson, String name, boolean fallback) {
    if (featuresJson == null || featuresJson.isBlank()) return fallback;
    try {
      JsonNode node = mapper.readTree(featuresJson).get(name);
      return node == null || node.isNull() ? fallback : node.asBoolean(fallback);
    } catch (Exception ignored) {
      return fallback;
    }
  }
}

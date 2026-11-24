package com.doan.sflow.master.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.doan.sflow.domain.master.ServicePackage;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.domain.master.TenantSubscription;
import com.doan.sflow.master.dto.TenantPlan;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TenantPlanRepositoryImplTest {

  private final TenantRepository tenants = mock(TenantRepository.class);
  private final TenantSubscriptionRepository subscriptions = mock(TenantSubscriptionRepository.class);
  private final ServicePackageRepository packages = mock(ServicePackageRepository.class);
  private final TenantPlanRepository repository =
      new TenantPlanRepositoryImpl(tenants, subscriptions, packages);

  @Test
  void meModulesLayTuPackageIdCuaTenantKhongPhuocThuocKyThuBao() {
    Tenant tenant = Tenant.builder().id(9L).code("acme").packageId(1L).build();
    when(tenants.findByCode("acme")).thenReturn(Optional.of(tenant));
    when(subscriptions.findCurrent(eq(9L), any(), any()))
        .thenReturn(List.of(TenantSubscription.builder().packageId(2L).build()));
    when(packages.findById(1L))
        .thenReturn(
            Optional.of(
                ServicePackage.builder()
                    .featuresJson("{\"tickets\":true,\"report\":true,\"ai\":true}")
                    .build()));
    when(packages.findById(2L))
        .thenReturn(
            Optional.of(
                ServicePackage.builder()
                    .featuresJson("{\"tickets\":false,\"report\":false,\"ai\":false}")
                    .build()));

    TenantPlan me = repository.findPackageFeaturesByTenantCode("acme");
    TenantPlan current = repository.findByTenantCode("acme");

    // Ngữ nghĩa /api/t/me trên bản deploy: lấy gói ghi trên tenants.package_id.
    assertThat(me.isTicketsEnabled()).isTrue();
    assertThat(me.isReportEnabled()).isTrue();
    assertThat(me.isAiEnabled()).isTrue();
    // Hàm dùng cho hạn mức vẫn lấy gói kỳ thuê bao hiện hành.
    assertThat(current.isTicketsEnabled()).isFalse();
  }
}

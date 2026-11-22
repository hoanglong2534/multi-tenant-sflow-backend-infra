package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.Tenant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository DB master — chỉ đọc bảng đăng ký doanh nghiệp. */
public interface TenantRepository extends JpaRepository<Tenant, Long> {

  Optional<Tenant> findByCode(String code);

  Optional<Tenant> findByCodeAndStatus(String code, String status);

  Optional<Tenant> findByCodeAndStatusIn(String code, java.util.List<String> statuses);
}

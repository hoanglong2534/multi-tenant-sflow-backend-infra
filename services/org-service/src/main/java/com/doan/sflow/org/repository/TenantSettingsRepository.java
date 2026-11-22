package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.TenantSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantSettingsRepository extends JpaRepository<TenantSettings, Short> {

  Optional<TenantSettings> findById(Short id);
}

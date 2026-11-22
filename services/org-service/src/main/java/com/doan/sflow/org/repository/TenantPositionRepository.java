package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.Position;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantPositionRepository extends JpaRepository<Position, Long> {

  boolean existsByPositionCodeIgnoreCase(String positionCode);
}

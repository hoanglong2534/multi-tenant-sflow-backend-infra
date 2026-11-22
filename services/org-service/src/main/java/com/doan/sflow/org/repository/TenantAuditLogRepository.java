package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.TenantAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantAuditLogRepository extends JpaRepository<TenantAuditLog, Long> {}

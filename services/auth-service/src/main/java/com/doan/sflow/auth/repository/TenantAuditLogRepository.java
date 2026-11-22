package com.doan.sflow.auth.repository;

import com.doan.sflow.domain.entity.TenantAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** Nhật ký audit nằm trong cùng CSDL tenant với bảng `users`. */
@Transactional
public interface TenantAuditLogRepository extends JpaRepository<TenantAuditLog, Long> {}

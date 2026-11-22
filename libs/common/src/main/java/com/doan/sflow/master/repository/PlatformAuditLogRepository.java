package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.PlatformAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository DB master cho nhật ký quản trị nền tảng. */
public interface PlatformAuditLogRepository extends JpaRepository<PlatformAuditLog, Long> {}

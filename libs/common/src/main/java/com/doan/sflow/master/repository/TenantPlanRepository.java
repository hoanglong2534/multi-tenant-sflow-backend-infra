package com.doan.sflow.master.repository;

import com.doan.sflow.master.dto.TenantPlan;

/** Gói dịch vụ đang hiệu lực của một tenant — service chỉ gọi repository này. */
public interface TenantPlanRepository {

  TenantPlan findByTenantCode(String tenantCode);
}

package com.doan.sflow.master.repository;

import com.doan.sflow.master.dto.TenantPlan;

/** Gói dịch vụ đang hiệu lực của một tenant — service chỉ gọi repository này. */
public interface TenantPlanRepository {

  TenantPlan findByTenantCode(String tenantCode);

  /**
   * Module flags lấy từ gói ghi trực tiếp trên tenant (`tenants.package_id`), không xét kỳ thuê bao
   * hiện hành. Đây là ngữ nghĩa của `/api/t/me` trên bản deploy; dùng cho contract FE.
   */
  TenantPlan findPackageFeaturesByTenantCode(String tenantCode);
}

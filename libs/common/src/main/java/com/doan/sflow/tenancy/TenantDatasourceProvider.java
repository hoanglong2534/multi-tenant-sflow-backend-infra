package com.doan.sflow.tenancy;

/**
 * Nguồn thông số kết nối CSDL riêng của từng tenant (hợp đồng rag-service §5.1.1/§7).
 * Service nào bật chế độ mỗi tenant một CSDL (`sflow.tenancy.database-per-tenant=true`)
 * phải cung cấp một implementation, đọc từ Master `tenants.db_*` và giải mã
 * `db_password_encrypted` bằng {@link TenantSecretCipher}.
 */
public interface TenantDatasourceProvider {
  /** CSDL của tenant; trả `null` khi tenant chưa được cấp datasource riêng. */
  TenantDatasource datasource(String tenantCode);
}

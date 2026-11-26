package com.doan.sflow.org.config;

import com.doan.sflow.org.repository.OrgMasterRepository;
import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import com.doan.sflow.tenancy.TenantSecretCipher;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Đọc thông số CSDL riêng của từng tenant từ Master `public.tenants.db_*` qua repository JPA
 * và giải mã mật khẩu bằng khoá chung `SFLOW_APP_AES_KEY_BASE64`
 * (hợp đồng rag-service §2.2, §5.1.1, §7). Tenant chưa được cấp datasource
 * (các cột `db_*` rỗng) trả `null`; bộ định tuyến coi đó là lỗi provisioning
 * thay vì đọc nhầm CSDL master.
 */
@Configuration
@ConditionalOnProperty(prefix = "sflow.tenancy", name = "database-per-tenant", havingValue = "true")
public class TenantDatasourceProviderConfiguration {
  @Bean
  TenantDatasourceProvider tenantDatasourceProvider(
      OrgMasterRepository master,
      @Value("${sflow.security.app-aes-key-base64:}") String appAesKeyBase64,
      @Value("${SFLOW_DB_HOST:cluster-postgres-rw.sflow-postgres-namespace.svc.cluster.local}") String defaultHost,
      @Value("${SFLOW_DB_PORT:5432}") int defaultPort) {
    TenantSecretCipher cipher = new TenantSecretCipher(appAesKeyBase64);
    return tenantCode -> {
      Map<String, Object> row = master.datasource(tenantCode).orElse(null);
      if (row == null) return null;
      Object host = row.get("db_host");
      Object port = row.get("db_port");
      Object name = row.get("db_name");
      Object user = row.get("db_user");
      Object encrypted = row.get("db_password_encrypted");
      if (name == null || user == null || encrypted == null) return null;
      String password;
      try {
        password = cipher.decrypt((String) encrypted);
      } catch (RuntimeException ex) {
        throw new IllegalStateException("Cannot decrypt tenant datasource password", ex);
      }
      return new TenantDatasource(
          host == null ? defaultHost : (String) host,
          port == null ? defaultPort : ((Number) port).intValue(),
          (String) name,
          (String) user,
          password);
    };
  }
}

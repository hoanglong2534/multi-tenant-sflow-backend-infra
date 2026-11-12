package com.doan.sflow.org.config;

import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import com.doan.sflow.tenancy.TenantSecretCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Đọc thông số CSDL riêng của từng tenant từ Master `public.tenants.db_*`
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
      @Qualifier("tenantPool") DataSource tenantPool,
      @Value("${sflow.security.app-aes-key-base64:}") String appAesKeyBase64,
      @Value("${SFLOW_DB_HOST:cluster-postgres-rw.sflow-postgres-namespace.svc.cluster.local}") String defaultHost,
      @Value("${SFLOW_DB_PORT:5432}") int defaultPort) {
    TenantSecretCipher cipher = new TenantSecretCipher(appAesKeyBase64);
    JdbcTemplate masterJdbc = new JdbcTemplate(tenantPool);
    return tenantCode -> {
      var rows = masterJdbc.queryForList(
          "select db_host,db_port,db_name,db_user,db_password_encrypted from public.tenants where code=?",
          tenantCode);
      if (rows.isEmpty()) return null;
      var row = rows.get(0);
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
          (String) name, (String) user, password);
    };
  }
}

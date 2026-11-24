package com.doan.sflow.config;

import com.doan.sflow.tenancy.TenantDatabaseDataSource;
import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import com.doan.sflow.tenancy.TenantSchemaDataSource;
import com.doan.sflow.tenancy.TenantSecretCipher;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Định tuyến kết nối theo TenantContext:
 * mặc định dùng một bể chung qua {@link TenantSchemaDataSource} (schema-per-tenant);
 * khi service khai báo một {@link TenantDatasourceProvider} và bật
 * `sflow.tenancy.database-per-tenant=true`, kết nối được mở thẳng vào CSDL riêng của tenant
 * (hợp đồng rag-service §7 — mỗi tenant một CSDL PostgreSQL).
 */
@Configuration
public class TenantDataSourceConfiguration {
  private static final Logger log = LoggerFactory.getLogger(TenantDataSourceConfiguration.class);

  @Bean(name = "tenantPool")
  @ConfigurationProperties("spring.datasource.hikari")
  @ConditionalOnMissingBean(name = "tenantPool")
  HikariDataSource tenantPool(
      @Value("${spring.datasource.url}") String jdbcUrl,
      @Value("${spring.datasource.username}") String username,
      @Value("${spring.datasource.password}") String password) {
    HikariDataSource pool = new HikariDataSource();
    pool.setJdbcUrl(jdbcUrl);
    pool.setUsername(username);
    pool.setPassword(password);
    return pool;
  }

  @Bean
  @ConditionalOnProperty(prefix = "sflow.tenancy", name = "database-per-tenant", havingValue = "true")
  @ConditionalOnMissingBean(TenantDatasourceProvider.class)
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

  @Bean
  @Primary
  DataSource dataSource(
      @Qualifier("tenantPool") DataSource tenantPool,
      @Value("${sflow.tenancy.schema-prefix:tenant_}") String schemaPrefix,
      @Value("${sflow.tenancy.database-per-tenant:false}") boolean databasePerTenant,
      ObjectProvider<TenantDatasourceProvider> datasourceProvider) {
    if (databasePerTenant) {
      // Provider phải được resolve LAZY. Provider của org-service đọc master qua masterEntityManager;
      // masterEntityManagerFactory lại phụ thuộc dataSourceScriptDatabaseInitializer của chính
      // dataSource này (Spring Boot EntityManagerFactoryDependsOnPostProcessor). Resolve ngay ở đây
      // sẽ tạo vòng lặp bean và service không khởi động được trên production
      // (SFLOW_DATABASE_PER_TENANT=true).
      TenantDatasourceProvider lazyProvider =
          tenantCode -> {
            TenantDatasourceProvider actual = datasourceProvider.getIfAvailable();
            if (actual == null)
              throw new IllegalStateException(
                  "sflow.tenancy.database-per-tenant=true requires a TenantDatasourceProvider");
            return actual.datasource(tenantCode);
          };
      log.info(
          "Tenant routing: database-per-tenant=true (each tenant connects to its own PostgreSQL"
              + " database)");
      return new TenantDatabaseDataSource(tenantPool, lazyProvider);
    }
    log.info("Tenant routing: schema-per-tenant with prefix '{}'", schemaPrefix);
    return new TenantSchemaDataSource(tenantPool, schemaPrefix);
  }
}

package com.doan.sflow.tenancy;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Bộ định tuyến nguồn dữ liệu theo TenantContext: mỗi tenant mở kết nối thẳng vào CSDL
 * riêng của mình (hợp đồng rag-service §7) thay vì đặt `search_path` trên một bể chung.
 * Không có TenantContext thì dùng bể mặc định (master DB). Có TenantContext nhưng tenant
 * chưa được cấp CSDL là lỗi provisioning, không được lặng lẽ đọc master DB.
 */
public final class TenantDatabaseDataSource extends AbstractDataSource {
  private final DataSource defaultDataSource;
  private final TenantDatasourceProvider provider;

  public TenantDatabaseDataSource(DataSource defaultDataSource, TenantDatasourceProvider provider) {
    this.defaultDataSource = defaultDataSource;
    this.provider = provider;
  }

  @Override
  public Connection getConnection() throws SQLException {
    String tenantCode = TenantContext.current();
    if (tenantCode == null) {
      return defaultDataSource.getConnection();
    }
    DataSource pool = poolFor(tenantCode);
    if (pool == null) {
      // Falling back to the master pool would read legacy tables from the wrong database and
      // hide provisioning errors. Every tenant that reaches an API request must have a
      // provisioned tenant database.
      throw new IllegalStateException("Tenant " + tenantCode + " has no provisioned database");
    }
    return pool.getConnection();
  }

  @Override
  public Connection getConnection(String username, String password) throws SQLException {
    return defaultDataSource.getConnection(username, password);
  }

  private DataSource poolFor(String tenantCode) {
    TenantDatasource datasource = provider.datasource(tenantCode);
    if (datasource == null) return null;
    return new DriverManagerDataSource(
        datasource.jdbcUrl(), datasource.dbUser(), datasource.dbPassword());
  }
}

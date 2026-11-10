package com.doan.sflow.tenancy;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Bộ định tuyến nguồn dữ liệu theo TenantContext: mỗi tenant mở kết nối thẳng vào CSDL
 * riêng của mình (hợp đồng rag-service §7) thay vì đặt `search_path` trên một bể chung.
 * Bể mặc định (schema-per-tenant) được giữ làm dự phòng cho tenant chưa được cấp CSDL.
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
      return defaultDataSource.getConnection();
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

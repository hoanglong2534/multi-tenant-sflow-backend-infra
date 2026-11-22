package com.doan.sflow.tenancy;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import lombok.Getter;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bộ định tuyến nguồn dữ liệu theo TenantContext: mỗi tenant có một bể {@link HikariDataSource}
 * riêng kết nối thẳng vào CSDL của mình (hợp đồng rag-service §7) thay vì đặt `search_path`
 * trên một bể chung hay mở kết nối mới cho từng truy vấn (BE-59).
 *
 * <p>Trần mỗi bể: 2 kết nối, `minimumIdle=0`, kết nối nhàn rỗi quá 30 phút bị thu hồi và bể
 * rỗng quá lâu bị đóng lại (NFR-05, NFR-06; `01` §2.2.3). Khi thông số CSDL của tenant đổi
 * (đổi mật khẩu, đổi cụm) bể cũ bị đóng và dựng lại.</p>
 *
 * <p>Không có TenantContext thì dùng bể mặc định (master DB). Có TenantContext nhưng tenant
 * chưa được cấp CSDL là lỗi provisioning, không được lặng lẽ đọc master DB.</p>
 */
public final class TenantDatabaseDataSource extends AbstractDataSource implements AutoCloseable {
  private static final Logger log = LoggerFactory.getLogger(TenantDatabaseDataSource.class);
  /** Trần kết nối mỗi service giữ tới CSDL của một doanh nghiệp (NFR-05). */
  private static final int MAX_POOL_SIZE = 2;
  /** Kết nối nhàn rỗi quá 30 phút bị thu hồi; bể rỗng cũng được đóng khi lấy lại. */
  private static final long IDLE_TIMEOUT_MS = 30 * 60 * 1000L;
  /** Bể không được dùng tới trong 60 phút và đã rỗng thì đóng hẳn để trả tài nguyên. */
  private static final long POOL_RECLAIM_AFTER_MS = 60 * 60 * 1000L;

  private final DataSource defaultDataSource;
  private final TenantDatasourceProvider provider;
  private final Map<String, PooledTenant> pools = new ConcurrentHashMap<>();
  private final Map<String, Long> lastAccess = new ConcurrentHashMap<>();

  @Getter
  private static final class PooledTenant {
    private final HikariDataSource pool;
    private final String jdbcUrl;
    private final String user;
    private final String password;

    private PooledTenant(
        HikariDataSource pool, String jdbcUrl, String user, String password) {
      this.pool = pool;
      this.jdbcUrl = jdbcUrl;
      this.user = user;
      this.password = password;
    }

    boolean matches(TenantDatasource ds) {
      return jdbcUrl.equals(ds.getJdbcUrl())
          && user.equals(ds.getDbUser())
          && password.equals(ds.getDbPassword());
    }
  }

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
    lastAccess.put(tenantCode, System.currentTimeMillis());
    reclaimIdlePools(tenantCode);
    TenantDatasource datasource = provider.datasource(tenantCode);
    if (datasource == null) {
      closePool(tenantCode);
      return null;
    }
    PooledTenant cached = pools.get(tenantCode);
    if (cached != null && cached.matches(datasource)) return cached.getPool();
    return createPool(tenantCode, datasource);
  }

  /**
   * Đóng các bể của doanh nghiệp khác đã rỗng và không được dùng quá {@link #POOL_RECLAIM_AFTER_MS}.
   * Mỗi lần có yêu cầu tenant đều quét cơ hội — không cần bộ lập lịch riêng.
   */
  private void reclaimIdlePools(String activeTenant) {
    long cutoff = System.currentTimeMillis() - POOL_RECLAIM_AFTER_MS;
    for (Map.Entry<String, PooledTenant> entry : pools.entrySet()) {
      String tenantCode = entry.getKey();
      if (tenantCode.equals(activeTenant)) continue;
      long last = lastAccess.getOrDefault(tenantCode, 0L);
      if (last > cutoff) continue;
      var mx = entry.getValue().getPool().getHikariPoolMXBean();
      if (mx == null || mx.getActiveConnections() > 0 || mx.getIdleConnections() > 0) continue;
      closePool(tenantCode);
    }
  }

  private synchronized DataSource createPool(String tenantCode, TenantDatasource datasource) {
    // Kiểm lại trong khoá: luồng khác có thể vừa dựng xong cùng một bể.
    PooledTenant cached = pools.get(tenantCode);
    if (cached != null && cached.matches(datasource)) return cached.getPool();
    if (cached != null) {
      close(cached.getPool(), tenantCode);
    }
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(datasource.getJdbcUrl());
    config.setUsername(datasource.getDbUser());
    config.setPassword(datasource.getDbPassword());
    config.setPoolName("tenant-" + tenantCode);
    config.setMaximumPoolSize(MAX_POOL_SIZE);
    config.setMinimumIdle(0);
    config.setIdleTimeout(IDLE_TIMEOUT_MS);
    // Kết nối phải sẵn sàng nhanh: chờ lâu hơn có nghĩa là cụm doanh nghiệp đang chết.
    config.setConnectionTimeout(10_000);
    config.setValidationTimeout(5_000);
    HikariDataSource pool = new HikariDataSource(config);
    pools.put(tenantCode, new PooledTenant(pool, datasource.getJdbcUrl(), datasource.getDbUser(), datasource.getDbPassword()));
    return pool;
  }

  private synchronized void closePool(String tenantCode) {
    PooledTenant cached = pools.remove(tenantCode);
    lastAccess.remove(tenantCode);
    if (cached != null) close(cached.getPool(), tenantCode);
  }

  private void close(HikariDataSource pool, String tenantCode) {
    try {
      pool.close();
    } catch (RuntimeException exception) {
      log.warn("Could not close the stale tenant connection pool; tenantCode={}", tenantCode, exception);
    }
  }

  @Override
  public synchronized void close() {
    for (Map.Entry<String, PooledTenant> entry : new ArrayList<>(pools.entrySet())) {
      if (pools.remove(entry.getKey(), entry.getValue()))
        close(entry.getValue().getPool(), entry.getKey());
    }
    lastAccess.clear();
  }

  /** Đếm bể đang mở — dùng cho chỉ báo sức khoẻ (`/actuator/health`, khối `tenantPools`). */
  public int openPoolCount() {
    return pools.size();
  }

  /** Một bể đang mở: mã doanh nghiệp và số kết nối nhàn rỗi/đang dùng. */
  @Getter
  public static final class PoolStats {
    private final String tenantCode;
    private final int idle;
    private final int active;

    public PoolStats(String tenantCode, int idle, int active) {
      this.tenantCode = tenantCode;
      this.idle = idle;
      this.active = active;
    }
  }

  /** Thống kê bể hiện có, mã doanh nghiệp tăng dần — dùng cho `/actuator/health`. */
  public List<PoolStats> poolStats() {
    return pools.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .map(e -> new PoolStats(
            e.getKey(),
            e.getValue().getPool().getHikariPoolMXBean() == null
                ? 0 : e.getValue().getPool().getHikariPoolMXBean().getIdleConnections(),
            e.getValue().getPool().getHikariPoolMXBean() == null
                ? 0 : e.getValue().getPool().getHikariPoolMXBean().getActiveConnections()))
        .toList();
  }
}

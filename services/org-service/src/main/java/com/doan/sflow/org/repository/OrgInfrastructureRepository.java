package com.doan.sflow.org.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.hibernate.Session;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.stereotype.Repository;

/**
 * Hạ tầng DB không biểu diễn được bằng HQL: advisory lock, metadata kết nối, DDL/catalog và tạo/xoá
 * CSDL tenant. Service chỉ gọi các phương thức có ngữ nghĩa ở đây; mọi `Connection`/`Statement` nằm
 * gọn trong repository.
 */
@Repository
public class OrgInfrastructureRepository {

  private final EntityManager entityManager;
  private final DataSource tenantPool;

  public OrgInfrastructureRepository(
      @Qualifier("entityManagerFactory") EntityManagerFactory entityManagerFactory,
      @Qualifier("tenantPool") DataSource tenantPool) {
    this.entityManager = SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
    this.tenantPool = tenantPool;
  }

  /** Khoá theo IP trong transaction hiện tại để chống spam yêu cầu liên hệ. */
  public void advisoryTransactionLock(String value) {
    session()
        .doWork(
            connection -> {
              try (PreparedStatement statement =
                  connection.prepareStatement("select pg_advisory_xact_lock(hashtext(?))")) {
                statement.setString(1, value);
                statement.execute();
              }
            });
  }

  /** Thông tin kết nối tenant hiện tại, lấy qua metadata của EntityManager định tuyến. */
  public Map<String, Object> currentConnectionInfo(String fallbackDatabase, int fallbackPort) {
    return session()
        .doReturningWork(
            connection -> {
              var metadata = connection.getMetaData();
              URI uri = URI.create(metadata.getURL().substring("jdbc:".length()));
              String path = uri.getPath();
              Map<String, Object> result = new LinkedHashMap<>();
              result.put("host", String.valueOf(uri.getHost() == null ? "" : uri.getHost()));
              result.put("port", uri.getPort() < 0 ? fallbackPort : uri.getPort());
              result.put(
                  "dbName",
                  path == null || path.length() < 2 ? fallbackDatabase : path.substring(1));
              result.put("dbUser", metadata.getUserName());
              return result;
            });
  }

  public String jdbcHost(String fallback) {
    try {
      return session()
          .doReturningWork(
              connection -> {
                String url = connection.getMetaData().getURL();
                if (url != null && url.startsWith("jdbc:")) {
                  URI uri = URI.create(url.substring("jdbc:".length()));
                  if (uri.getHost() != null) return uri.getHost();
                }
                return fallback;
              });
    } catch (RuntimeException ex) {
      return fallback;
    }
  }

  public int jdbcPort(int fallback) {
    try {
      return session()
          .doReturningWork(
              connection -> {
                String url = connection.getMetaData().getURL();
                if (url != null && url.startsWith("jdbc:")) {
                  URI uri = URI.create(url.substring("jdbc:".length()));
                  if (uri.getPort() > 0) return uri.getPort();
                }
                return fallback;
              });
    } catch (RuntimeException ex) {
      return fallback;
    }
  }

  public String currentDatabase() {
    return String.valueOf(
        entityManager.createNativeQuery("select current_database()").getSingleResult());
  }

  public boolean schemaExists(String schema) {
    Object exists =
        entityManager
            .createNativeQuery(
                "select exists(select 1 from information_schema.schemata where schema_name=?1)")
            .setParameter(1, schema)
            .getSingleResult();
    return Boolean.TRUE.equals(exists);
  }

  public void dropSchema(String schema) {
    executeDdl("drop schema if exists " + quoteIdentifier(schema) + " cascade");
  }

  public void truncateTables(String schema, List<String> tables) {
    for (String table : tables)
      executeDdl(
          "truncate table " + quoteIdentifier(schema) + "." + quoteIdentifier(table) + " cascade");
  }

  /** Tạo role/CSDL và cấp quyền. DDL bắt buộc chạy ngoài transaction nên dùng pool gốc. */
  public void provisionDatabase(String code, String dbPassword, int connectionLimit) {
    String dbName = "tenant_" + code;
    String roleName = ("tenant_" + code + "_app").replace("-", "_");
    String quotedDb = quoteIdentifier(dbName);
    String quotedRole = quoteIdentifier(roleName);
    try (Connection connection = tenantPool.getConnection()) {
      connection.setAutoCommit(true);
      String adminRole = currentUser(connection);
      if (!roleExists(connection, roleName)) {
        try (Statement statement = connection.createStatement()) {
          statement.execute("CREATE ROLE " + quotedRole + " LOGIN");
        }
      }
      try (Statement statement = connection.createStatement()) {
        statement.execute(
            "ALTER ROLE " + quotedRole + " LOGIN PASSWORD '" + dbPassword.replace("'", "''") + "'");
        statement.execute("ALTER ROLE " + quotedRole + " CONNECTION LIMIT " + connectionLimit);
        statement.execute("GRANT " + quotedRole + " TO " + quoteIdentifier(adminRole) + " WITH SET TRUE");
      }
      if (!databaseExists(connection, dbName)) {
        try (Statement statement = connection.createStatement()) {
          statement.execute("CREATE DATABASE " + quotedDb + " OWNER " + quotedRole);
        }
      }
      try (Statement statement = connection.createStatement()) {
        statement.execute("REVOKE CONNECT ON DATABASE " + quotedDb + " FROM PUBLIC");
        statement.execute("GRANT CONNECT ON DATABASE " + quotedDb + " TO " + quotedRole);
        statement.execute("GRANT CONNECT ON DATABASE " + quotedDb + " TO \"sflow_system_admin\"");
      }
    } catch (SQLException ex) {
      throw new IllegalStateException(
          "Cannot provision PostgreSQL database " + dbName + ": " + ex.getMessage(), ex);
    }
  }

  public void dropDatabase(String code, String database) {
    if (!database.equals("tenant_" + code) || !code.matches("[a-z0-9][a-z0-9-]{0,29}"))
      throw new IllegalArgumentException("Invalid tenant database identifier");
    String role = ("tenant_" + code + "_app").replace("-", "_");
    try (Connection connection = tenantPool.getConnection();
        Statement statement = connection.createStatement()) {
      connection.setAutoCommit(true);
      statement.execute(
          "REVOKE CONNECT ON DATABASE " + quoteIdentifier(database)
              + " FROM PUBLIC, " + quoteIdentifier(role) + ", \"sflow_system_admin\"");
      statement.execute(
          "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname="
              + quoteLiteral(database) + " AND pid <> pg_backend_pid()");
      statement.execute("SET ROLE " + quoteIdentifier(role));
      statement.execute("DROP DATABASE IF EXISTS " + quoteIdentifier(database));
      statement.execute("RESET ROLE");
      statement.execute("DROP ROLE IF EXISTS " + quoteIdentifier(role));
    } catch (SQLException ex) {
      throw new IllegalStateException("Cannot clean up tenant database " + database, ex);
    }
  }

  /** Kiểm tra và tạo extension bắt buộc trên CSDL của cluster tenant vừa dựng xong. */
  public void ensureTenantExtensions(String jdbcUrl, String username, String password) {
    ensureTenantExtensions(new DriverManagerDataSource(jdbcUrl, username, password));
  }

  /** Giữ overload DataSource để test với mock; mọi câu SQL nằm ở {@link OrgQueryText}. */
  public static void ensureTenantExtensions(DataSource dataSource) {
    Set<String> required = Set.of("vector", "unaccent");
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement();
        ResultSet extensions = statement.executeQuery(OrgQueryText.Q_CLUSTER_AVAILABLE_EXTENSIONS)) {
      Set<String> available = new HashSet<>();
      while (extensions.next()) available.add(extensions.getString("name"));
      if (!available.containsAll(required)) {
        Set<String> missing = new HashSet<>(required);
        missing.removeAll(available);
        throw new IllegalStateException(
            "Tenant PostgreSQL image does not provide required extensions: " + missing);
      }
      statement.execute(OrgQueryText.Q_CLUSTER_CREATE_EXTENSION_VECTOR);
      statement.execute(OrgQueryText.Q_CLUSTER_CREATE_EXTENSION_UNACCENT);
    } catch (SQLException exception) {
      throw new IllegalStateException(
          "Could not ensure required extensions in the tenant database", exception);
    }
  }

  private Session session() {
    return entityManager.unwrap(Session.class);
  }

  private void executeDdl(String sql) {
    session().doWork(connection -> connection.createStatement().execute(sql));
  }

  private static String currentUser(Connection connection) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("select current_user");
        ResultSet result = statement.executeQuery()) {
      if (!result.next()) throw new IllegalStateException("Cannot determine PostgreSQL admin role");
      return result.getString(1);
    }
  }

  private static boolean roleExists(Connection connection, String roleName) throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement("select 1 from pg_roles where rolname=?")) {
      statement.setString(1, roleName);
      try (ResultSet result = statement.executeQuery()) {
        return result.next();
      }
    }
  }

  private static boolean databaseExists(Connection connection, String dbName) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("select 1 from pg_database where datname=?")) {
      statement.setString(1, dbName);
      try (ResultSet result = statement.executeQuery()) {
        return result.next();
      }
    }
  }

  private static String quoteIdentifier(String identifier) {
    return "\"" + identifier.replace("\"", "\"\"") + "\"";
  }

  private static String quoteLiteral(String value) {
    return "'" + value.replace("'", "''") + "'";
  }
}

package com.doan.sflow.org.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import java.net.URI;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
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
import tools.jackson.databind.ObjectMapper;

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

  /**
   * Kiểm tra bảng trong CSDL tenant hiện tại. Phải đi qua EntityManager định tuyến: dùng master EM
   * sẽ thấy `public` của DB master và luôn trả `false` cho mọi bảng tenant.
   */
  public boolean tableExists(String table) {
    Object exists =
        entityManager
            .createNativeQuery(OrgQueryText.Q_TENANT_TABLE_EXISTS)
            .setParameter(1, table)
            .getSingleResult();
    return Boolean.TRUE.equals(exists);
  }

  /** Flyway history của CSDL tenant hiện tại (chỉ dùng cho chế độ database-per-tenant). */
  public boolean flywayTableExists(String schema) {
    Object exists =
        entityManager
            .createNativeQuery(OrgQueryText.Q_TENANT_FLYWAY_TABLE_EXISTS)
            .setParameter(1, effectiveSchema(schema))
            .getSingleResult();
    return Boolean.TRUE.equals(exists);
  }

  /** Phiên bản Flyway mới nhất thành công của CSDL tenant hiện tại. */
  public String latestFlywayVersion(String schema) {
    String safeSchema = effectiveSchema(schema).replace("\"", "\"\"");
    Object version =
        entityManager
            .createNativeQuery(
                OrgQueryText.Q_TENANT_FLYWAY_LATEST_PREFIX
                    + safeSchema
                    + OrgQueryText.Q_TENANT_FLYWAY_LATEST_SUFFIX)
            .getSingleResult();
    return version == null ? null : String.valueOf(version);
  }

  /** Danh sách bảng của tenant phục vụ backup/restore, trên đúng CSDL tenant. */
  public List<String> baseTables(String schema, boolean ordered) {
    String sql =
        ordered
            ? OrgQueryText.Q_TENANT_BASE_TABLES_ORDERED
            : OrgQueryText.Q_TENANT_BASE_TABLES;
    @SuppressWarnings("unchecked")
    List<String> tables =
        entityManager
            .createNativeQuery(sql)
            .setParameter(1, effectiveSchema(schema))
            .getResultList();
    return tables;
  }

  /** Toàn bộ dòng của một bảng tenant, dạng map giữ nguyên tên cột. */
  public List<Map<String, Object>> tableRows(String schema, String table) {
    Query query =
        entityManager.createNativeQuery(
            OrgQueryText.Q_66
                + quoteIdentifier(effectiveSchema(schema))
                + "."
                + quoteIdentifier(resolveTableName(schema, table)),
            Tuple.class);
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Object item : query.getResultList()) {
      Tuple tuple = (Tuple) item;
      Map<String, Object> row = new LinkedHashMap<>();
      for (var element : tuple.getElements()) row.put(element.getAlias(), tuple.get(element));
      rows.add(row);
    }
    return rows;
  }

  public boolean isPostgres() {
    return session().doReturningWork(connection ->
        "PostgreSQL".equals(connection.getMetaData().getDatabaseProductName()));
  }

  /** Dùng kiểu JSON của PostgreSQL để giữ nguyên JSONB, bytea, vector và timestamp. */
  public String snapshotTableJson(String schema, String table) {
    String qualified = quoteIdentifier(effectiveSchema(schema)) + "." + quoteIdentifier(table);
    return (String) entityManager.createNativeQuery(
        "select cast(coalesce(jsonb_agg(to_jsonb(t)), '[]') as text) from " + qualified + " t")
        .getSingleResult();
  }

  private record SnapshotColumn(String name, String type, String sequence) {}
  private record SnapshotConstraint(String table, String name) {}

  public void lockSnapshotTables(String schema, List<String> tables) {
    String qualified = String.join(", ", qualifiedSnapshotTables(schema, tables));
    executeDdl("lock table " + qualified + " in access exclusive mode");
  }

  private List<String> qualifiedSnapshotTables(String schema, List<String> tables) {
    String prefix = quoteIdentifier(effectiveSchema(schema)) + ".";
    return tables.stream().sorted().map(table -> prefix + quoteIdentifier(table)).toList();
  }

  public void restorePostgresSnapshot(
      String schema, List<String> tables, Map<?, ?> snapshot, ObjectMapper mapper, boolean nativeSnapshot) {
    String actualSchema = effectiveSchema(schema);
    Map<String, List<SnapshotColumn>> columns = new LinkedHashMap<>();
    List<SnapshotConstraint> changedConstraints = new ArrayList<>();
    session().doWork(connection -> {
      String quotedSchema = quoteIdentifier(actualSchema);
      List<String> qualifiedTables = qualifiedSnapshotTables(schema, tables);
      try (Statement statement = connection.createStatement()) {
        try (PreparedStatement metadata = connection.prepareStatement("""
            select t.relname, c.conname from pg_constraint c
            join pg_class t on t.oid=c.conrelid join pg_namespace n on n.oid=t.relnamespace
            where n.nspname=? and c.contype='f' and not c.condeferrable
            order by t.relname,c.conname
            """)) {
          metadata.setString(1, actualSchema);
          try (ResultSet constraints = metadata.executeQuery()) {
            while (constraints.next()) {
              String table = constraints.getString(1);
              if (tables.contains(table)) changedConstraints.add(new SnapshotConstraint(table, constraints.getString(2)));
            }
          }
        }
        for (SnapshotConstraint constraint : changedConstraints) {
          statement.execute("alter table " + quotedSchema + "." + quoteIdentifier(constraint.table())
              + " alter constraint " + quoteIdentifier(constraint.name()) + " deferrable");
        }
        statement.execute("set constraints all deferred");
        // Truncate all tenant tables together. PostgreSQL rejects references from outside this set.
        statement.execute("truncate table " + String.join(", ", qualifiedTables));
        for (Map.Entry<?, ?> tableEntry : snapshot.entrySet()) {
          String table = tableEntry.getKey().toString();
          String qualified = quotedSchema + "." + quoteIdentifier(table);
          List<SnapshotColumn> tableColumns = snapshotColumns(connection, actualSchema, table, qualified);
          columns.put(qualified, tableColumns);
          Map<List<String>, List<Map<String, Object>>> rowsByColumns = new LinkedHashMap<>();
          for (Object item : (java.util.Collection<?>) tableEntry.getValue()) {
            Map<?, ?> row = (Map<?, ?>) item;
            Map<String, Object> values = new LinkedHashMap<>();
            for (SnapshotColumn column : tableColumns) {
              if (row.containsKey(column.name())) {
                Object value = row.get(column.name());
                values.put(column.name(), nativeSnapshot ? value : legacyPostgresSnapshotValue(mapper, column, value));
              }
            }
            if (values.isEmpty()) throw new IllegalArgumentException("Empty snapshot row: " + table);
            List<String> names = List.copyOf(values.keySet());
            rowsByColumns.computeIfAbsent(names, ignored -> new ArrayList<>()).add(values);
          }
          for (var batch : rowsByColumns.entrySet()) {
            String names = String.join(", ", batch.getKey().stream()
                .map(OrgInfrastructureRepository::quoteIdentifier).toList());
            try (PreparedStatement insert = connection.prepareStatement(
                "insert into " + qualified + " (" + names + ") overriding system value select " + names
                    + " from jsonb_populate_recordset(null::" + qualified + ", cast(? as jsonb))")) {
              insert.setString(1, mapper.writeValueAsString(batch.getValue()));
              insert.executeUpdate();
            }
          }
        }
        statement.execute("set constraints all immediate");
        for (SnapshotConstraint constraint : changedConstraints) {
          statement.execute("alter table " + quotedSchema + "." + quoteIdentifier(constraint.table())
              + " alter constraint " + quoteIdentifier(constraint.name()) + " not deferrable");
        }
        // An imported id can be ahead of the sequence, including when restoring into a new CSDL.
        for (var tableEntry : columns.entrySet()) {
          for (SnapshotColumn column : tableEntry.getValue()) {
            if (column.sequence() == null) continue;
            try (PreparedStatement sequence = connection.prepareStatement(
                "select setval(cast(? as regclass), greatest(max(" + quoteIdentifier(column.name())
                    + "), pg_sequence_last_value(cast(? as regclass)))) from " + tableEntry.getKey()
                    + " having count(*)>0")) {
              sequence.setString(1, column.sequence());
              sequence.setString(2, column.sequence());
              sequence.executeQuery().close();
            }
          }
        }
      }
    });
  }

  private List<SnapshotColumn> snapshotColumns(
      Connection connection, String schema, String table, String qualified) throws SQLException {
    List<SnapshotColumn> columns = new ArrayList<>();
    try (PreparedStatement statement = connection.prepareStatement("""
        select column_name,udt_name,pg_get_serial_sequence(?,column_name)
        from information_schema.columns where table_schema=? and table_name=? and is_generated='NEVER'
        order by ordinal_position
        """)) {
      statement.setString(1, qualified);
      statement.setString(2, schema);
      statement.setString(3, table);
      try (ResultSet results = statement.executeQuery()) {
        while (results.next()) {
          columns.add(new SnapshotColumn(results.getString(1), results.getString(2), results.getString(3)));
        }
      }
    }
    return columns;
  }

  private Object legacyPostgresSnapshotValue(ObjectMapper mapper, SnapshotColumn column, Object value) {
    String type = column.type();
    if (value instanceof Map<?, ?> wrapper && type.equals(wrapper.get("type")) && wrapper.containsKey("value"))
      value = wrapper.get("value");
    if (value instanceof String text) {
      if ("bytea".equals(type) && !text.startsWith("\\x"))
        return "\\x" + java.util.HexFormat.of().formatHex(Base64.getDecoder().decode(text));
      if ("json".equals(type) || "jsonb".equals(type))
        return mapper.readValue(text, Object.class);
    }
    return value;
  }

  /**
   * Chèn một dòng vào CSDL tenant hiện tại (dùng khi phục hồi bản sao). Snapshot JSON biểu diễn
   * mọi giá trị dạng chuỗi; PostgreSQL không tự cast varchar sang timestamptz/date/numeric nên phải
   * bind theo kiểu cột thật từ JDBC metadata. Dùng chung kết n/transaction của EntityManager định
   * tuyến (không mở kết nối riêng).
   */
  public void insertRow(String schema, String table, List<String> columns, Object[] values) {
    String actualTable = resolveTableName(schema, table);
    String qualified = quoteIdentifier(effectiveSchema(schema)) + "." + quoteIdentifier(actualTable);
    Map<String, Integer> columnTypes = columnTypes(effectiveSchema(schema), actualTable);
    // H2 trả tên cột hoa, PostgreSQL trả thường; map theo metadata để identifier được quote đúng.
    List<String> actualColumns =
        columns.stream()
            .map(
                requested ->
                    columnTypes.keySet().stream()
                        .filter(actual -> actual.equalsIgnoreCase(requested))
                        .findFirst()
                        .orElse(requested))
            .toList();
    String sql =
        OrgQueryText.Q_67
            + qualified
            + " ("
            + String.join(",", actualColumns.stream().map(OrgInfrastructureRepository::quoteIdentifier).toList())
            + ") values ("
            + String.join(",", java.util.Collections.nCopies(values.length, "?"))
            + ")";
    session()
        .doWork(
            connection -> {
              try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int i = 0; i < values.length; i++) {
                  int sqlType = columnTypes.getOrDefault(actualColumns.get(i), Types.OTHER);
                  Object value = convertSnapshotValue(values[i], sqlType);
                  // PG JDBC báo timestamptz là Types.TIMESTAMP; snapshot có 'Z' phải bind với
                  // TIMESTAMP_WITH_TIMEZONE để giữ nguyên instant, không bị shift theo timezone.
                  int bindType =
                      value instanceof OffsetDateTime ? Types.TIMESTAMP_WITH_TIMEZONE : sqlType;
                  if (value == null) statement.setNull(i + 1, bindType);
                  else statement.setObject(i + 1, value, bindType);
                }
                statement.executeUpdate();
              }
            });
  }

  private Map<String, Integer> columnTypes(String schema, String table) {
    Map<String, Integer> types = new HashMap<>();
    session()
        .doReturningWork(
            connection -> {
              try (ResultSet columns =
                  connection.getMetaData().getColumns(null, schema, table, null)) {
                while (columns.next())
                  types.put(columns.getString("COLUMN_NAME"), columns.getInt("DATA_TYPE"));
              }
              return null;
            });
    return types;
  }

  /** Chuyển chuỗi trong snapshot về kiểu Java tương ứng với kiểu SQL của cột đích. */
  private static Object convertSnapshotValue(Object value, int sqlType) {
    if (!(value instanceof String text) || text.isEmpty()) return value;
    try {
      return switch (sqlType) {
        case Types.TIMESTAMP_WITH_TIMEZONE, Types.TIMESTAMP -> parseTimestamp(text);
        case Types.DATE -> LocalDate.parse(text);
        case Types.TIME_WITH_TIMEZONE, Types.TIME -> LocalTime.parse(text);
        case Types.BOOLEAN, Types.BIT -> Boolean.valueOf(text);
        case Types.BIGINT -> Long.valueOf(text);
        case Types.INTEGER -> Integer.valueOf(text);
        case Types.SMALLINT, Types.TINYINT -> Short.valueOf(text);
        case Types.NUMERIC, Types.DECIMAL -> new java.math.BigDecimal(text);
        case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY -> Base64.getDecoder().decode(text);
        default -> value;
      };
    } catch (RuntimeException ex) {
      throw new IllegalArgumentException(
          "Không chuyển được giá trị snapshot sang kiểu SQL " + sqlType, ex);
    }
  }

  private static Object parseTimestamp(String text) {
    String normalized = text.replace(' ', 'T');
    if (normalized.endsWith("Z") || normalized.matches(".*[+-]\\d{2}(:\\d{2})?$"))
      return OffsetDateTime.parse(normalized);
    return LocalDateTime.parse(normalized);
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

  /**
   * `database-per-tenant` dùng schema `public`; trên PostgreSQL đó cũng là current_schema(). H2
   * (test) đặt tên schema theo tên CSDL nên cần lấy schema hiện tại để metadata/backup chạy được.
   */
  private String effectiveSchema(String schema) {
    if (!"public".equals(schema)) return schema;
    Object current = entityManager.createNativeQuery("select current_schema()").getSingleResult();
    String name = current == null ? null : String.valueOf(current);
    // Trả đúng tên do driver trả về (PostgreSQL: "public", H2: "PUBLIC") để khớp information_schema.
    return name == null || name.isBlank() ? schema : name;
  }

  /** Tên bảng thật trong catalog (PostgreSQL thường viết thường, H2 viết hoa). */
  private String resolveTableName(String schema, String table) {
    @SuppressWarnings("unchecked")
    List<String> names =
        entityManager
            .createNativeQuery(
                "select table_name from information_schema.tables"
                    + " where table_schema=?1 and lower(table_name)=lower(?2)")
            .setParameter(1, effectiveSchema(schema))
            .setParameter(2, table)
            .getResultList();
    return names.isEmpty() ? table : names.getFirst();
  }

  private static String quoteIdentifier(String identifier) {
    return "\"" + identifier.replace("\"", "\"\"") + "\"";
  }

  private static String quoteLiteral(String value) {
    return "'" + value.replace("'", "''") + "'";
  }
}

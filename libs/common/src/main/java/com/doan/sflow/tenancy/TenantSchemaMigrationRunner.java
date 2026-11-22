package com.doan.sflow.tenancy;

import java.util.List;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Applies the shared tenant-schema migrations to every provisioned active tenant. */
@Component
@ConditionalOnProperty(prefix = "sflow.tenancy.migration", name = "enabled", havingValue = "true")
public class TenantSchemaMigrationRunner implements ApplicationRunner {
  private static final Logger log = LoggerFactory.getLogger(TenantSchemaMigrationRunner.class);
  private static final Pattern TENANT_CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,29}");

  private final DataSource tenantPool;
  private final JdbcTemplate jdbc;
  private final String schemaPrefix;
  private final String location;
  private final boolean databasePerTenant;

  public TenantSchemaMigrationRunner(
      @Qualifier("tenantPool") DataSource tenantPool,
      @Value("${sflow.tenancy.schema-prefix:tenant_}") String schemaPrefix,
      @Value("${sflow.tenancy.migration.location:classpath:db/tenant}") String location,
      @Value("${sflow.tenancy.database-per-tenant:false}") boolean databasePerTenant,
      ObjectProvider<TenantDatasourceProvider> datasourceProvider) {
    this.tenantPool = tenantPool;
    this.jdbc = new JdbcTemplate(tenantPool);
    this.schemaPrefix = schemaPrefix;
    this.location = location;
    this.databasePerTenant = databasePerTenant;
    this.datasourceProvider = databasePerTenant ? datasourceProvider.getIfAvailable() : null;
  }

  private final TenantDatasourceProvider datasourceProvider;

  private DataSource perTenantDataSource(String tenantCode, TenantDatasource datasource) {
    // Credentials can rotate when provisioning is retried. Do not retain a
    // datasource built with a previous password.
    return new org.springframework.jdbc.datasource.DriverManagerDataSource(
        datasource.getJdbcUrl(), datasource.getDbUser(), datasource.getDbPassword());
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!masterTenantRegistryExists()) {
      log.info(
          "Master tenant registry is not present yet; tenant schema migrations will run after"
              + " provisioning");
      return;
    }
    List<String> codes =
        jdbc.queryForList(
            "select code from public.tenants where status='ACTIVE' order by id", String.class);
    int migrated = 0;
    for (String code : codes) {
      try {
        migrateTenant(code);
        migrated++;
      } catch (RuntimeException ex) {
        log.error("Tenant schema migration failed at startup; tenantCode={}", code, ex);
      }
    }
    log.info("Applied tenant schema migrations for {}/{} active tenants", migrated, codes.size());
  }

  public void migrateTenant(String tenantCode) {
    if (tenantCode == null || !TENANT_CODE.matcher(tenantCode).matches()) {
      throw new IllegalArgumentException("Invalid tenant code for schema migration");
    }
    DataSource migrationDataSource = tenantPool;
    if (databasePerTenant && datasourceProvider != null) {
      TenantDatasource datasource = datasourceProvider.datasource(tenantCode);
      if (datasource != null) {
        migrationDataSource = perTenantDataSource(tenantCode, datasource);
        Flyway.configure()
            .dataSource(migrationDataSource)
            .locations(location)
            .defaultSchema("public")
            .validateOnMigrate(true)
            .load()
            .migrate();
        grantTenantDatabaseReadAccess(migrationDataSource);
        return;
      }

    }
    String schema = schemaPrefix + tenantCode;
    Boolean exists =
        jdbc.queryForObject(
            "select exists(select 1 from information_schema.schemata where schema_name=?)",
            Boolean.class,
            schema);
    if (!Boolean.TRUE.equals(exists)) {
      throw new IllegalStateException(
          "Tenant schema " + schema + " must be provisioned before migrations run");
    }
    Flyway.configure()
        .dataSource(tenantPool)
        .locations(location)
        .schemas(schema)
        .defaultSchema(schema)
        .createSchemas(false)
        .validateOnMigrate(true)
        .load()
        .migrate();
  }

  private void grantTenantDatabaseReadAccess(DataSource migrationDataSource) {
    JdbcTemplate tenantJdbc = new JdbcTemplate(migrationDataSource);
    Boolean systemAdminExists =
        tenantJdbc.queryForObject(
            "select exists(select 1 from pg_roles where rolname='sflow_system_admin')",
            Boolean.class);
    if (!Boolean.TRUE.equals(systemAdminExists)) {
      return;
    }
    tenantJdbc.execute("GRANT USAGE ON SCHEMA public TO sflow_system_admin");
    tenantJdbc.execute("GRANT SELECT ON ALL TABLES IN SCHEMA public TO sflow_system_admin");
    tenantJdbc.execute(
        "GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO sflow_system_admin");
    tenantJdbc.execute(
        "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO sflow_system_admin");
    tenantJdbc.execute(
        "ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO sflow_system_admin");
  }

  /** Provisions an existing tenant and applies migrations to its configured storage. */
  public void provisionTenantSchema(String tenantCode) {
    if (tenantCode == null || !TENANT_CODE.matcher(tenantCode).matches()) {
      throw new IllegalArgumentException("Invalid tenant code for schema provisioning");
    }
    Boolean registered =
        jdbc.queryForObject(
            "select exists(select 1 from public.tenants where code=?)", Boolean.class, tenantCode);
    if (!Boolean.TRUE.equals(registered))
      throw new IllegalArgumentException(
          "Tenant must exist in the master registry before schema provisioning");
    if (databasePerTenant) {
      // The tenant database has its own public schema. Creating tenant_<code> in
      // the master database would silently turn DB-per-tenant into a hybrid layout.
      migrateTenant(tenantCode);
      return;
    }
    String schema = schemaPrefix + tenantCode;
    jdbc.execute("create schema if not exists \"" + schema.replace("\"", "\"\"") + "\"");
    grantTenantSchemaPrivileges(schema);
    migrateTenant(tenantCode);
  }

  private void grantTenantSchemaPrivileges(String schema) {
    String quotedSchema = "\"" + schema.replace("\"", "\"\"") + "\"";
    jdbc.execute(
        "GRANT USAGE, CREATE ON SCHEMA "
            + quotedSchema
            + " TO sflow_auth_app, sflow_org_app, sflow_form_app, sflow_workflow_app,"
            + " sflow_ticket_app, sflow_rag_app");
  }

  private boolean masterTenantRegistryExists() {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "select exists(select 1 from information_schema.tables where table_schema='public' and"
                + " table_name='tenants')",
            Boolean.class));
  }
}

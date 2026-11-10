package com.doan.sflow.org.service;

import com.doan.sflow.tenancy.TenantContext;
import com.doan.sflow.tenancy.TenantSchemaMigrationRunner;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Runs one schema-upgrade batch sequentially while isolating failures to each tenant. */
@Slf4j
@Service
public class SchemaUpgradeWorker {
  private static final Pattern FAILED_SCRIPT = Pattern.compile("(V\\d+__[A-Za-z0-9_.-]+\\.sql)");

  private final JdbcTemplate jdbc;
  private final ObjectProvider<TenantSchemaMigrationRunner> migrationRunner;

  @Value("${sflow.tenancy.database-per-tenant:false}")
  private boolean databasePerTenant;

  public SchemaUpgradeWorker(JdbcTemplate jdbc,
      ObjectProvider<TenantSchemaMigrationRunner> migrationRunner) {
    this.jdbc = jdbc;
    this.migrationRunner = migrationRunner;
  }

  @Async("schemaUpgradeExecutor")
  public void run(String runCode, long actorId) {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select u.id,u.tenant_id,t.code,t.status,u.from_version from public.tenant_schema_upgrades u "
            + "join public.tenants t on t.id=u.tenant_id where u.run_code=?::uuid order by u.id", runCode);
    for (Map<String, Object> row : rows) runTenant(runCode, row);
    try {
      jdbc.update("insert into public.platform_audit_logs(actor_admin_id,action,detail) "
              + "values(?, 'SCHEMA_UPGRADE', jsonb_build_object('runCode',?,'tenantCount',?))",
          actorId, runCode, rows.size());
    } catch (RuntimeException ex) {
      log.error("Could not write schema-upgrade audit record; runCode={}", runCode, ex);
    }
  }

  private void runTenant(String runCode, Map<String, Object> row) {
    long id = ((Number) row.get("id")).longValue();
    long tenantId = ((Number) row.get("tenant_id")).longValue();
    String code = Objects.toString(row.get("code"), "");
    String status = Objects.toString(row.get("status"), "");
    long started = System.nanoTime();
    if (!List.of("ACTIVE", "SUSPENDED", "EXPIRED").contains(status)) {
      finish(id, "FAILED", Objects.toString(row.get("from_version"), null), null,
          "Tenant không ở trạng thái được phép nâng cấp", started);
      return;
    }
    try {
      TenantSchemaMigrationRunner runner = migrationRunner.getIfAvailable();
      if (runner == null) throw new IllegalStateException("Tenant schema migration runner is unavailable");
      runner.migrateTenant(code);
      String actual = currentSchemaVersion(code);
      if (actual == null) throw new IllegalStateException("Migration không ghi nhận phiên bản schema sau khi chạy");
      jdbc.update("update public.tenants set schema_version=?,updated_at=now() where id=?", actual, tenantId);
      finish(id, "SUCCESS", actual, null, null, started);
    } catch (Exception ex) {
      String message = Objects.toString(ex.getMessage(), ex.getClass().getSimpleName());
      if (message.length() > 2000) message = message.substring(0, 2000);
      Matcher matcher = FAILED_SCRIPT.matcher(message);
      String failedScript = matcher.find() ? matcher.group(1) : null;
      String previous = Objects.toString(row.get("from_version"), null);
      finish(id, "FAILED", previous, failedScript, message, started);
      log.error("Tenant schema upgrade failed; runCode={} tenantId={}", runCode, tenantId, ex);
    }
  }

  private String currentSchemaVersion(String tenantCode) {
    if (databasePerTenant) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(tenantCode);
        Boolean exists = jdbc.queryForObject(
            "select exists(select 1 from information_schema.tables where table_schema='public' and table_name='flyway_schema_history')",
            Boolean.class);
        if (Boolean.TRUE.equals(exists)) {
          List<String> versions = jdbc.queryForList(
              "select version from public.flyway_schema_history where success=true and version is not null order by installed_rank desc limit 1",
              String.class);
          if (!versions.isEmpty()) return versions.getFirst();
        }
      } catch (Exception ex) {
        log.warn("Could not read tenant schema version for {}: {}", tenantCode, ex.getMessage());
      } finally {
        if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
      }
    }
    String schema = "tenant_" + tenantCode;
    Boolean exists = jdbc.queryForObject(
        "select exists(select 1 from information_schema.tables where table_schema=? "
            + "and table_name='flyway_schema_history')", Boolean.class, schema);
    if (!Boolean.TRUE.equals(exists)) return null;
    List<String> versions = jdbc.queryForList("select version from \"" + schema.replace("\"", "\"\"")
        + "\".flyway_schema_history where success=true and version is not null "
        + "order by installed_rank desc limit 1", String.class);
    return versions.isEmpty() ? null : versions.getFirst();
  }

  private void finish(long rowId, String status, String toVersion, String failedScript,
      String errorMessage, long startedNanos) {
    long durationMs = Math.max(0, (System.nanoTime() - startedNanos) / 1_000_000);
    jdbc.update("update public.tenant_schema_upgrades set status=?,to_version=?,failed_script=?,"
            + "error_message=?,finished_at=now(),duration_ms=?,updated_at=now() where id=?",
        status, toVersion, failedScript, errorMessage, durationMs, rowId);
  }
}

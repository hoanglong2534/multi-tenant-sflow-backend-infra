package com.doan.sflow.org.service;

import com.doan.sflow.master.repository.SchemaUpgradeRepository;
import com.doan.sflow.org.repository.OrgInfrastructureRepository;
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
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Runs one schema-upgrade batch sequentially while isolating failures to each tenant. */
@Slf4j
@Service
public class SchemaUpgradeWorker {
  private static final Pattern FAILED_SCRIPT = Pattern.compile("(V\\d+__[A-Za-z0-9_.-]+\\.sql)");

  private final SchemaUpgradeRepository upgrades;
  private final OrgInfrastructureRepository infrastructure;
  private final ObjectProvider<TenantSchemaMigrationRunner> migrationRunner;

  @Value("${sflow.tenancy.database-per-tenant:false}")
  private boolean databasePerTenant;

  public SchemaUpgradeWorker(
      SchemaUpgradeRepository upgrades,
      OrgInfrastructureRepository infrastructure,
      ObjectProvider<TenantSchemaMigrationRunner> migrationRunner) {
    this.upgrades = upgrades;
    this.infrastructure = infrastructure;
    this.migrationRunner = migrationRunner;
  }

  @Async("schemaUpgradeExecutor")
  public void run(String runCode, long actorId) {
    List<Map<String, Object>> rows = upgrades.findRuns(runCode);
    for (Map<String, Object> row : rows) runTenant(runCode, row);
    try {
      upgrades.writeAudit(actorId, runCode, rows.size());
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
      upgrades.updateTenantSchemaVersion(actual, tenantId);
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
        // Đọc Flyway history trên CSDL tenant qua EM định tuyến, không phải DB master.
        if (infrastructure.flywayTableExists("public"))
          return infrastructure.latestFlywayVersion("public");
      } catch (Exception ex) {
        log.warn("Could not read tenant schema version for {}: {}", tenantCode, ex.getMessage());
      } finally {
        if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
      }
    }
    String schema = "tenant_" + tenantCode;
    return upgrades.flywayTableExists(schema) ? upgrades.latestFlywayVersion(schema) : null;
  }

  private void finish(long rowId, String status, String toVersion, String failedScript,
      String errorMessage, long startedNanos) {
    long durationMs = Math.max(0, (System.nanoTime() - startedNanos) / 1_000_000);
    upgrades.finish(rowId, status, toVersion, failedScript, errorMessage, durationMs);
  }
}

package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.PlatformAuditLog;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Truy vấn DB master cho luồng nâng cấp schema tenant. */
@Repository
public class SchemaUpgradeRepository {

  private final MasterQueryRepository query;

  public SchemaUpgradeRepository(MasterQueryRepository query) {
    this.query = query;
  }

  public List<Map<String, Object>> findRuns(String runCode) {
    return query.rows(
        "select u.id as id,u.tenantId as tenant_id,t.code as code,t.status as status,"
            + "u.fromVersion as from_version from TenantSchemaUpgrade u"
            + " join Tenant t on t.id=u.tenantId where u.runCode=?1 order by u.id",
        UUID.fromString(runCode));
  }

  public void writeAudit(long actorId, String runCode, int tenantCount) {
    String detail = "{\"runCode\":\"" + runCode + "\",\"tenantCount\":" + tenantCount + "}";
    query.save(
        PlatformAuditLog.builder()
            .actorAdminId(actorId)
            .action("SCHEMA_UPGRADE")
            .detail(detail)
            .createdAt(OffsetDateTime.now())
            .build());
  }

  public void updateTenantSchemaVersion(String version, long tenantId) {
    query.execute(
        "update Tenant t set t.schemaVersion=?1, t.updatedAt=?2 where t.id=?3",
        version,
        OffsetDateTime.now(),
        tenantId);
  }

  public void finish(
      long rowId,
      String status,
      String toVersion,
      String failedScript,
      String errorMessage,
      long durationMs) {
    OffsetDateTime now = OffsetDateTime.now();
    query.execute(
        "update TenantSchemaUpgrade u set u.status=?1, u.toVersion=?2, u.failedScript=?3,"
            + " u.errorMessage=?4, u.finishedAt=?5, u.durationMs=?6, u.updatedAt=?5"
            + " where u.id=?7",
        status,
        toVersion,
        failedScript,
        errorMessage,
        now,
        (int) durationMs,
        rowId);
  }

  public boolean flywayTableExists(String schema) {
    String safeSchema = schema.replace("\"", "\"\"");
    Boolean exists =
        query.nativeScalar(
            "select exists(select 1 from information_schema.tables"
                + " where table_schema=?1 and table_name='flyway_schema_history')",
            Boolean.class,
            safeSchema);
    return Boolean.TRUE.equals(exists);
  }

  public String latestFlywayVersion(String schema) {
    String safeSchema = schema.replace("\"", "\"\"");
    return query.nativeScalar(
        "select version from \"" + safeSchema + "\".flyway_schema_history"
            + " where success=true and version is not null order by installed_rank desc limit 1",
        String.class);
  }
}

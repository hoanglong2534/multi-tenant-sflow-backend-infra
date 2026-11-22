package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Một lần nâng cấp schema tenant được ghi lại trong DB master. */
@Entity
@Table(name = "tenant_schema_upgrades", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSchemaUpgrade {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "run_code", nullable = false)
  private UUID runCode;

  @Column(name = "tenant_id", nullable = false)
  private Long tenantId;

  @Column(name = "from_version", length = 20)
  private String fromVersion;

  @Column(name = "target_version", nullable = false, length = 20)
  private String targetVersion;

  @Column(name = "to_version", length = 20)
  private String toVersion;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "failed_script", length = 255)
  private String failedScript;

  @Column(name = "error_message", length = 2000)
  private String errorMessage;

  @Column(name = "started_at", nullable = false)
  private OffsetDateTime startedAt;

  @Column(name = "finished_at")
  private OffsetDateTime finishedAt;

  @Column(name = "duration_ms")
  private Integer durationMs;

  @Column(name = "triggered_by_admin_id")
  private Long triggeredByAdminId;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}

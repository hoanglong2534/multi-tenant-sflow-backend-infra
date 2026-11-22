package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bản sao lưu cấu trúc/dữ liệu tenant trong DB master. */
@Entity
@Table(name = "tenant_backups", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantBackup {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false)
  private Long tenantId;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "backup_type", nullable = false, length = 30)
  private String backupType;

  @Column(name = "file_key")
  private String fileKey;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @Column(name = "file_size_bytes")
  private Long fileSizeBytes;

  @Column(name = "checksum_sha256", length = 64)
  private String checksumSha256;

  @Column(name = "file_content")
  private byte[] fileContent;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "completed_at")
  private OffsetDateTime completedAt;

  @Column(name = "created_by_admin_id")
  private Long createdByAdminId;

  @Column(name = "schema_version", length = 20)
  private String schemaVersion;
}

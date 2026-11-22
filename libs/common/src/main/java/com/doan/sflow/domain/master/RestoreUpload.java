package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** File backup được upload để khôi phục, lưu tạm trong DB master. */
@Entity
@Table(name = "restore_uploads", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RestoreUpload {

  @Id private UUID id;

  @Column(name = "tenant_id", nullable = false)
  private Long tenantId;

  @Column(name = "file_content", nullable = false)
  private byte[] fileContent;

  @Column(name = "tenant_code", nullable = false, length = 30)
  private String tenantCode;

  @Column(name = "checksum_sha256", length = 64)
  private String checksumSha256;

  @Column(name = "expires_at", nullable = false)
  private OffsetDateTime expiresAt;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}

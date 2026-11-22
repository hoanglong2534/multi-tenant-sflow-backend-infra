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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Kết quả một lần nhập hàng loạt cấu hình tenant trong DB master. */
@Entity
@Table(name = "bulk_import_jobs", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkImportJob {

  @Id private UUID id;

  @Column(name = "tenant_code", nullable = false, length = 30)
  private String tenantCode;

  @Column(name = "file_name", nullable = false, length = 255)
  private String fileName;

  @Column(name = "total_rows", nullable = false)
  private int totalRows;

  @Column(name = "created_rows", nullable = false)
  private int createdRows;

  @Column(name = "skipped_rows", nullable = false)
  private int skippedRows;

  @Column(nullable = false, length = 20)
  private String status;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "error_details", nullable = false)
  private String errorDetails;

  @Column(name = "created_by", nullable = false)
  private Long createdBy;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}

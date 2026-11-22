package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Số liệu dùng AI/knowledge của một tenant theo tháng trong DB master. */
@Entity
@Table(name = "tenant_usages", schema = "public")
@IdClass(TenantUsage.Key.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantUsage {

  @Id
  @Column(name = "tenant_id")
  private Long tenantId;

  @Id
  @Column(name = "usage_month")
  private LocalDate usageMonth;

  @Column(name = "ai_call_count", nullable = false)
  private long aiCallCount;

  @Column(name = "knowledge_chunk_count", nullable = false)
  private long knowledgeChunkCount;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  /** Khoá chính ghép, không dùng record để giữ nhất quán với các DTO/entity khác. */
  public static class Key implements Serializable {
    private Long tenantId;
    private LocalDate usageMonth;

    public Key() {}

    public Key(Long tenantId, LocalDate usageMonth) {
      this.tenantId = tenantId;
      this.usageMonth = usageMonth;
    }

    @Override
    public boolean equals(Object other) {
      if (this == other) return true;
      if (!(other instanceof Key key)) return false;
      return Objects.equals(tenantId, key.tenantId) && Objects.equals(usageMonth, key.usageMonth);
    }

    @Override
    public int hashCode() {
      return Objects.hash(tenantId, usageMonth);
    }
  }
}

package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tiến độ từng bước cấp phát tenant trong DB master. */
@Entity
@Table(name = "tenant_provisioning_steps", schema = "public")
@IdClass(TenantProvisioningStep.Key.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantProvisioningStep {

  @Id
  @Column(name = "tenant_id")
  private Long tenantId;

  @Id
  @Column(name = "step_no")
  private Short stepNo;

  @Column(name = "step_name", nullable = false, length = 40)
  private String stepName;

  @Column(nullable = false, length = 12)
  private String state;

  @Column(name = "duration_ms")
  private Long durationMs;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  /** Khoá chính ghép của bước cấp phát. */
  public static class Key implements Serializable {
    private Long tenantId;
    private Short stepNo;

    public Key() {}

    public Key(Long tenantId, Short stepNo) {
      this.tenantId = tenantId;
      this.stepNo = stepNo;
    }

    @Override
    public boolean equals(Object other) {
      if (this == other) return true;
      if (!(other instanceof Key key)) return false;
      return Objects.equals(tenantId, key.tenantId) && Objects.equals(stepNo, key.stepNo);
    }

    @Override
    public int hashCode() {
      return Objects.hash(tenantId, stepNo);
    }
  }
}

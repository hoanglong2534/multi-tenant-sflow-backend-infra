package com.doan.sflow.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tenant_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSettings {

  /** Bảng chỉ có đúng một bản ghi với id = 1 (xem V12__rag_settings_contract.sql). */
  @Id
  @Column(name = "id")
  private Short id;

  @Column(name = "llm_api_key_encrypted", length = 500)
  private String llmApiKeyEncrypted;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}

package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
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

@Entity
@Table(name = "tenant_audit_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantAuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "actor_user_id")
  private Long actorUserId;

  @Column(name = "action", nullable = false, length = 100)
  private String action;

  @Column(name = "entity_type", length = 100)
  private String entityType;

  @Column(name = "target_id", length = 100)
  private String targetId;

  @JdbcType(RawJsonStringJdbcType.class)
  @Column(name = "detail", nullable = false, columnDefinition = "jsonb")
  @Builder.Default
  private String detail = "{}";

  @Column(name = "ip_address", columnDefinition = "inet")
  private String ipAddress;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}

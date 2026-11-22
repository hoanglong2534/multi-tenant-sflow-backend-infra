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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Nhật ký thao tác quản trị nền tảng trong DB master. */
@Entity
@Table(name = "platform_audit_logs", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformAuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "actor_admin_id")
  private Long actorAdminId;

  @Column(nullable = false, length = 100)
  private String action;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private String detail;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}

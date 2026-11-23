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

/** Yêu cầu liên hệ từ trang công khai trong DB master. */
@Entity
@Table(name = "contact_requests", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContactRequest {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "company_name", nullable = false, length = 255)
  private String companyName;

  @Column(name = "contact_name", nullable = false, length = 100)
  private String contactName;

  @Column(nullable = false, length = 100)
  private String email;

  @Column(nullable = false, length = 30)
  private String phone;

  @Column(name = "package_id")
  private Long packageId;

  @Column(name = "expected_users")
  private Integer expectedUsers;

  @Column(length = 1000)
  private String message;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(length = 1000)
  private String note;

  @Column(name = "tenant_id")
  private Long tenantId;

  // INET trên PostgreSQL: Hibernate bind bằng PGobject("inet"), tương đương ?::inet.
  @JdbcTypeCode(SqlTypes.INET)
  @Column(name = "ip_address", length = 50)
  private String ipAddress;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}

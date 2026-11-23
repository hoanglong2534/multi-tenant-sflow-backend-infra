package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bản ghi doanh nghiệp trong DB master. Không dùng cho bảng `users` của tenant. */
@Entity
@Table(name = "tenants", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tenant {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 30)
  private String code;

  @Column(name = "display_name", nullable = false, length = 200)
  private String displayName;

  @Column(name = "package_id")
  private Long packageId;

  @Column(name = "branding_display_name", length = 200)
  private String brandingDisplayName;

  @Column(name = "logo_url")
  private String logoUrl;

  @Column(name = "primary_color", length = 7)
  private String primaryColor;

  @Column(name = "default_language", length = 5)
  private String defaultLanguage;

  @Column(nullable = false, length = 20)
  private String status;

  @Column(name = "expire_date")
  private LocalDate expireDate;

  @Column(name = "effective_date")
  private LocalDate effectiveDate;

  @Column(name = "tax_code")
  private String taxCode;

  @Column(name = "admin_email")
  private String adminEmail;

  @Column(name = "admin_full_name")
  private String adminFullName;

  @Column(name = "admin_username")
  private String adminUsername;

  private String phone;

  private String address;

  @Column(name = "db_host")
  private String dbHost;

  @Column(name = "db_port")
  private Integer dbPort;

  @Column(name = "db_name")
  private String dbName;

  @Column(name = "db_user")
  private String dbUser;

  @Column(name = "db_password_encrypted")
  private String dbPasswordEncrypted;

  @Column(name = "provisioning_error")
  private String provisioningError;

  @Column(name = "schema_version")
  private String schemaVersion;

  @Column(name = "max_knowledge_chunks")
  private Integer maxKnowledgeChunks;

  @Column(name = "terminated_at")
  private OffsetDateTime terminatedAt;

  @Column(name = "created_at")
  private OffsetDateTime createdAt;

  @Column(name = "updated_at")
  private OffsetDateTime updatedAt;
}

package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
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
}

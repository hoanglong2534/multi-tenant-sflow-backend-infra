package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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

  @Id private Long id;

  @Column(nullable = false, length = 30)
  private String code;

  @Column(name = "display_name", nullable = false, length = 200)
  private String displayName;

  @Column(name = "package_id")
  private Long packageId;
}

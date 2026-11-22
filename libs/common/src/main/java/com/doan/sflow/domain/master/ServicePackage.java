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

/** Gói dịch vụ trong DB master — nguồn giới hạn khi tenant không có subscription active. */
@Entity
@Table(name = "service_packages", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServicePackage {

  @Id private Long id;

  @Column(name = "package_code", nullable = false, length = 30)
  private String packageCode;

  @Column(name = "package_name", nullable = false, length = 100)
  private String packageName;

  @Column(name = "max_users")
  private Integer maxUsers;

  @Column(name = "max_tickets_per_month")
  private Integer maxTicketsPerMonth;

  @Column(name = "features_json", nullable = false, length = 1000)
  private String featuresJson;

  @Column(name = "is_active", nullable = false)
  private boolean active;
}

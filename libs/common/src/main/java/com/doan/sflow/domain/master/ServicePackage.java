package com.doan.sflow.domain.master;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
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

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "package_code", nullable = false, length = 30)
  private String packageCode;

  @Column(name = "package_name", nullable = false, length = 100)
  private String packageName;

  @Column(length = 500)
  private String description;

  @Column(name = "max_users")
  private Integer maxUsers;

  @Column(name = "max_departments")
  private Integer maxDepartments;

  @Column(name = "storage_limit_gb")
  private Integer storageLimitGb;

  @Column(name = "max_form_templates")
  private Integer maxFormTemplates;

  @Column(name = "max_tickets_per_month")
  private Integer maxTicketsPerMonth;

  @Column(name = "max_ai_calls_per_month")
  private Integer maxAiCallsPerMonth;

  @Column(name = "max_knowledge_chunks")
  private Integer maxKnowledgeChunks;

  @Column(name = "features_json", nullable = false, length = 1000)
  private String featuresJson;

  @Column(name = "cpu_limit_cores")
  private Integer cpuLimitCores;

  @Column(name = "cpu_limit_millicores")
  private Integer cpuLimitMillicores;

  @Column(name = "ram_limit_mb")
  private Integer ramLimitMb;

  @Column(nullable = false, precision = 15, scale = 2)
  private BigDecimal price;

  @Column(name = "duration_months", nullable = false)
  private Integer durationMonths;

  @Column(name = "is_active", nullable = false)
  private boolean active;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;
}

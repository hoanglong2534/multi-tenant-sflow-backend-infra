package com.doan.sflow.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Ánh xạ chỉ-đọc tới bảng do rag-service sở hữu trong CSDL tenant. Chỉ dùng để tính tổng dung
 * lượng tệp (`tenant_usage`/`tenant_quotas`); mọi ghi/đọc nội dung đi qua rag-service. Bảng được
 * rag-service tạo lazy, nên caller phải kiểm tra sự tồn tại bằng {@code tenantTableExists} trước
 * khi chạy HQL.
 */
@Entity
@Immutable
@Table(name = "knowledge_files")
public class KnowledgeFile {

  @Id
  private Long id;

  @Column(name = "file_size")
  private Long fileSize;
}

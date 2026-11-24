package com.doan.sflow.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Ánh xạ chỉ-đọc tới bảng do rag-service sở hữu trong CSDL tenant. Chỉ dùng để đếm số tài liệu
 * (`tenant_summary`); mọi ghi/đọc nội dung đi qua rag-service. Bảng được rag-service tạo lazy, nên
 * caller phải kiểm tra sự tồn tại bằng {@code tenantTableExists} trước khi chạy HQL.
 */
@Entity
@Immutable
@Table(name = "knowledge_documents")
public class KnowledgeDocument {

  @Id
  private Long id;

  @Column(name = "doc_name")
  private String docName;
}

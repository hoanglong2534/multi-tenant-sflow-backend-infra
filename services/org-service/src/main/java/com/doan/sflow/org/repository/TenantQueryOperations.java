package com.doan.sflow.org.repository;

import java.util.List;
import java.util.Map;

/**
 * Phần custom của repository tenant: HQL động, projection giữ nguyên alias JSON, phân trang,
 * bulk update và vài câu native không diễn đạt được bằng derived query. Service chỉ thấy interface
 * repository; implementation vẫn dùng EntityManager định tuyến tenant ở bên dưới.
 */
public interface TenantQueryOperations {

  /** Truy vấn nhiều cột; alias HQL giữ nguyên tên khoá JSON mà API đang trả về. */
  List<Map<String, Object>> rows(String hql, Object... args);

  /** Giống {@link #rows(String, Object...)} nhưng áp limit/offset bằng API của JPA. */
  List<Map<String, Object>> rowsPaged(String hql, int limit, int offset, Object... args);

  <T> List<T> scalars(String hql, Class<T> type, Object... args);

  <T> List<T> scalarsPaged(String hql, Class<T> type, int limit, int offset, Object... args);

  <T> T scalar(String hql, Class<T> type, Object... args);

  long count(String hql, Object... args);

  boolean exists(String hql, Object... args);

  int execute(String hql, Object... args);

  <T> T save(T entity);

  void delete(Object entity);

  void flush();

  boolean isPostgres();

  /** Chỉ cho cấu trúc không diễn đạt được bằng HQL (PostgreSQL advisory lock). */
  @SuppressWarnings("unchecked")
  <T> T nativeScalar(String sql, Class<T> type, Object... args);

  /** Native DML trên CSDL tenant — dùng cho upsert nguyên tử (`on conflict do nothing`). */
  int nativeUpdate(String sql, Object... args);
}

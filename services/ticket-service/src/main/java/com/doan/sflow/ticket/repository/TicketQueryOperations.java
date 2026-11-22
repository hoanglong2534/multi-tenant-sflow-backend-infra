package com.doan.sflow.ticket.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Phần custom của repository ticket: HQL động, projection, khoá hàng và upsert native tối thiểu. */
public interface TicketQueryOperations {

  /** Chọn cú pháp upsert đúng của CSDL mà không đổi luồng tenant. */
  boolean isPostgreSQL();

  List<Map<String, Object>> rows(String hql, Object... args);

  /** Giữ nguyên ngữ nghĩa {@code LIMIT} của SQL cũ mà không đẩy dữ liệu thừa lên Java. */
  List<Map<String, Object>> rowsLimited(String hql, int maxResults, Object... args);

  /** Phân trang cho HQL {@code select new map(...)}, giữ nguyên alias JSON. */
  List<Map<String, Object>> mapsPaged(String hql, int limit, int offset, Object... args);

  Map<String, Object> firstRow(String hql, Object... args);

  <T> List<T> list(String hql, Class<T> type, Object... args);

  /** Giữ nguyên ngữ nghĩa {@code LIMIT} của SQL cũ mà không đẩy dữ liệu thừa lên Java. */
  <T> List<T> listLimited(String hql, Class<T> type, int maxResults, Object... args);

  <T> List<T> list(String hql, Class<T> type, LockModeType lock, Object... args);

  <T> T scalar(String hql, Class<T> type, Object... args);

  <T> T firstScalar(String hql, Class<T> type, Object... args);

  long count(String hql, Object... args);

  int execute(String hql, Object... args);

  /** Chỉ dùng cho `code_sequences`: upsert + FOR UPDATE như SQL gốc. */
  int nativeUpdate(String sql, Object... args);

  /** Xem {@link #nativeUpdate(String, Object...)}; trả về kết quả scalar đầu tiên. */
  <T> T nativeScalar(String sql, Class<T> type, Object... args);

  <T> T find(Class<T> type, Object id);

  <T> T findLocked(Class<T> type, Object id);

  <T> List<T> locked(String hql, Class<T> type, Object... args);

  <T> T lockedFirst(String hql, Class<T> type, Object... args);

  <T> T saveAndFlush(T entity);

  void delete(Object entity);

  void flush();

  /** Ngày của CSDL tenant, giữ nguyên ngữ nghĩa {@code current_date} của SQL cũ. */
  LocalDate currentDate();
}

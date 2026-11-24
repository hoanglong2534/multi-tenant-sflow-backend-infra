package com.doan.sflow.master.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Repository truy vấn DB master dùng chung cho org-service. Service chỉ gọi repository này; mọi
 * câu HQL/native đều nằm ở tầng repository, EntityManager master không bao giờ lọt ra service.
 *
 * <p>DB master có transaction manager riêng. Ghi được bọc trong {@code TransactionTemplate} để vẫn
 * chạy đúng ngay cả khi service đang mở transaction tenant.</p>
 */
@Repository
public class MasterQueryRepository {

  private final EntityManager entityManager;
  private final TransactionTemplate transactionTemplate;

  public MasterQueryRepository(
      @Qualifier("masterEntityManager") EntityManager entityManager,
      @Qualifier("masterTransactionManager") PlatformTransactionManager transactionManager) {
    this.entityManager = entityManager;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  public List<Map<String, Object>> rows(String hql, Object... args) {
    Query query = bind(entityManager.createQuery(hql, Tuple.class), args);
    return tuples(query);
  }

  public List<Map<String, Object>> rowsPaged(String hql, int limit, int offset, Object... args) {
    Query query = bind(entityManager.createQuery(hql, Tuple.class), args);
    query.setMaxResults(limit);
    query.setFirstResult(offset);
    return tuples(query);
  }

  @SuppressWarnings("unchecked")
  public <T> List<T> scalars(String hql, Class<T> type, Object... args) {
    return (List<T>) bind(entityManager.createQuery(hql, type), args).getResultList();
  }

  /** Một hàng duy nhất dạng map; trả {@code null} khi không có kết quả. */
  public Map<String, Object> row(String hql, Object... args) {
    List<Map<String, Object>> result = rows(hql, args);
    return result.isEmpty() ? null : result.getFirst();
  }

  public <T> T scalar(String hql, Class<T> type, Object... args) {
    List<T> result = scalars(hql, type, args);
    return result.isEmpty() ? null : result.getFirst();
  }

  public long count(String hql, Object... args) {
    Long value = scalar(hql, Long.class, args);
    return value == null ? 0L : value;
  }

  public boolean exists(String hql, Object... args) {
    return count(hql, args) > 0;
  }

  public int execute(String hql, Object... args) {
    return write(
        () -> bind(entityManager.createQuery(hql), args).executeUpdate());
  }

  public <T> T save(T entity) {
    return write(
        () -> {
          entityManager.persist(entity);
          return entity;
        });
  }

  /**
   * Chạy khối đọc-sửa-ghi trong MỘT transaction master (khoá hàng bằng {@code find(...,
   * PESSIMISTIC_WRITE)} khi cần ngữ nghĩa atomic của update-returning). Chỉ dành cho tầng repository.
   */
  public <T> T inWriteTransaction(java.util.function.Function<EntityManager, T> work) {
    return write(() -> work.apply(entityManager));
  }

  public void delete(Object entity) {
    write(
        () -> {
          entityManager.remove(entity);
          return null;
        });
  }

  public void flush() {
    write(
        () -> {
          entityManager.flush();
          return null;
        });
  }

  public boolean isPostgres() {
    String product =
        entityManager
            .unwrap(org.hibernate.Session.class)
            .doReturningWork(connection -> connection.getMetaData().getDatabaseProductName());
    return product != null && product.toLowerCase(java.util.Locale.ROOT).contains("postgres");
  }

  /** Chỉ dùng cho DDL/catalog hoặc câu có ngữ nghĩa DB riêng không diễn đạt được bằng HQL. */
  @SuppressWarnings("unchecked")
  public <T> T nativeScalar(String sql, Class<T> type, Object... args) {
    Query query = bind(entityManager.createNativeQuery(sql), args);
    List<T> result = (List<T>) query.getResultList();
    return result.isEmpty() ? null : result.getFirst();
  }

  public Map<String, Object> nativeRow(String sql, Object... args) {
    List<Map<String, Object>> result = nativeRows(sql, args);
    return result.isEmpty() ? null : result.getFirst();
  }

  /**
   * Trả về map hàng dạng {@link ArrayList} có thể mutate. Code service được giữ nguyên từ thời
   * {@code JdbcTemplate.queryForList()} (vốn trả list mutable) nên không được dùng {@code
   * Stream.toList()} ở đây.
   */
  private List<Map<String, Object>> mutableTuples(Query query) {
    List<?> result = query.getResultList();
    return result.stream()
        .map(Tuple.class::cast)
        .map(
            tuple -> {
              Map<String, Object> row = new LinkedHashMap<>();
              for (var element : tuple.getElements()) row.put(element.getAlias(), tuple.get(element));
              return row;
            })
        .collect(Collectors.toCollection(ArrayList::new));
  }

  @SuppressWarnings("unchecked")
  public <T> List<T> nativeScalars(String sql, Class<T> type, Object... args) {
    Query query = bind(entityManager.createNativeQuery(sql), args);
    return (List<T>) query.getResultList();
  }

  /** Trả về danh sách hàng dạng map cho câu native; alias cột được giữ nguyên. */
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> nativeRows(String sql, Object... args) {
    Query query = bind(entityManager.createNativeQuery(sql, Tuple.class), args);
    return mutableTuples(query);
  }

  /** Giữ ngữ nghĩa "on conflict do nothing" của SQL gốc. */
  public int nativeUpdate(String sql, Object... args) {
    return write(
        () -> bind(entityManager.createNativeQuery(sql), args).executeUpdate());
  }

  private <T> T write(Supplier<T> work) {
    return transactionTemplate.execute(status -> work.get());
  }

  private List<Map<String, Object>> tuples(Query query) {
    return mutableTuples(query);
  }

  private Query bind(Query query, Object[] args) {
    for (int i = 0; i < args.length; i++) query.setParameter(i + 1, args[i]);
    return query;
  }
}

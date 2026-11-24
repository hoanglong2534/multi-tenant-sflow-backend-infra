package com.doan.sflow.org.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Custom repository implementation — entity được inject bởi Spring Data, không phải service. */
public class TenantQueryOperationsImpl implements TenantQueryOperations {

  private final EntityManager entityManager;

  public TenantQueryOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public List<Map<String, Object>> rows(String hql, Object... args) {
    Query query = bind(entityManager.createQuery(hql, Tuple.class), args);
    return mutableTuples(query);
  }

  @Override
  public List<Map<String, Object>> rowsPaged(String hql, int limit, int offset, Object... args) {
    Query query = bind(entityManager.createQuery(hql, Tuple.class), args);
    query.setMaxResults(limit);
    query.setFirstResult(offset);
    return mutableTuples(query);
  }

  /**
   * Service vẫn mutate list hàng như thời {@code JdbcTemplate.queryForList()}, nên trả {@link
   * ArrayList} thay vì {@code Stream.toList()} (immutable).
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

  @Override
  @SuppressWarnings("unchecked")
  public <T> List<T> scalars(String hql, Class<T> type, Object... args) {
    Query query = bind(entityManager.createQuery(hql, type), args);
    return (List<T>) query.getResultList();
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> List<T> scalarsPaged(String hql, Class<T> type, int limit, int offset, Object... args) {
    Query query = bind(entityManager.createQuery(hql, type), args);
    query.setMaxResults(limit);
    query.setFirstResult(offset);
    return (List<T>) query.getResultList();
  }

  @Override
  public <T> T scalar(String hql, Class<T> type, Object... args) {
    List<T> result = scalars(hql, type, args);
    return result.isEmpty() ? null : result.getFirst();
  }

  @Override
  public long count(String hql, Object... args) {
    Long value = scalar(hql, Long.class, args);
    return value == null ? 0L : value;
  }

  @Override
  public boolean exists(String hql, Object... args) {
    return count(hql, args) > 0;
  }

  @Override
  public int execute(String hql, Object... args) {
    return bind(entityManager.createQuery(hql), args).executeUpdate();
  }

  @Override
  public <T> T save(T entity) {
    entityManager.persist(entity);
    return entity;
  }

  @Override
  public void delete(Object entity) {
    entityManager.remove(entity);
  }

  @Override
  public void flush() {
    entityManager.flush();
  }

  @Override
  public boolean isPostgres() {
    String product = entityManager.unwrap(org.hibernate.Session.class)
        .doReturningWork(connection -> connection.getMetaData().getDatabaseProductName());
    return product != null && product.toLowerCase(java.util.Locale.ROOT).contains("postgres");
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> T nativeScalar(String sql, Class<T> type, Object... args) {
    Query query = bind(entityManager.createNativeQuery(sql), args);
    List<T> result = (List<T>) query.getResultList();
    return result.isEmpty() ? null : result.getFirst();
  }

  @Override
  public int nativeUpdate(String sql, Object... args) {
    return bind(entityManager.createNativeQuery(sql), args).executeUpdate();
  }

  private Query bind(Query query, Object[] args) {
    for (int i = 0; i < args.length; i++) query.setParameter(i + 1, args[i]);
    return query;
  }
}

package com.doan.sflow.ticket.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.Query;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hibernate.Session;

/** Custom repository implementation — EntityManager được Spring Data inject, không phải service. */
public class TicketQueryOperationsImpl implements TicketQueryOperations {

  private final EntityManager em;

  public TicketQueryOperationsImpl(EntityManager em) {
    this.em = em;
  }

  @Override
  public boolean isPostgreSQL() {
    return em.unwrap(Session.class)
        .doReturningWork(connection ->
            connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("postgresql"));
  }

  @Override
  public List<Map<String, Object>> rows(String hql, Object... args) {
    Query query = bind(em.createQuery(hql), args);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> result = query.getResultList();
    return result;
  }

  @Override
  public List<Map<String, Object>> rowsLimited(String hql, int maxResults, Object... args) {
    Query query = bind(em.createQuery(hql), args);
    query.setMaxResults(maxResults);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> result = query.getResultList();
    return result;
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> mapsPaged(String hql, int limit, int offset, Object... args) {
    Query query = bind(em.createQuery(hql), args);
    query.setMaxResults(limit);
    query.setFirstResult(offset);
    return (List<Map<String, Object>>) query.getResultList();
  }

  @Override
  public Map<String, Object> firstRow(String hql, Object... args) {
    List<Map<String, Object>> rows = rowsLimited(hql, 1, args);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  @Override
  public <T> List<T> list(String hql, Class<T> type, Object... args) {
    return bind(em.createQuery(hql, type), args).getResultList();
  }

  @Override
  public <T> List<T> listLimited(String hql, Class<T> type, int maxResults, Object... args) {
    Query query = bind(em.createQuery(hql, type), args);
    query.setMaxResults(maxResults);
    @SuppressWarnings("unchecked")
    List<T> result = query.getResultList();
    return result;
  }

  @Override
  public <T> List<T> list(String hql, Class<T> type, LockModeType lock, Object... args) {
    Query query = bind(em.createQuery(hql, type), args);
    query.setLockMode(lock);
    @SuppressWarnings("unchecked")
    List<T> result = query.getResultList();
    return result;
  }

  @Override
  public <T> T scalar(String hql, Class<T> type, Object... args) {
    List<T> values = list(hql, type, args);
    return values.isEmpty() ? null : values.getFirst();
  }

  @Override
  public <T> T firstScalar(String hql, Class<T> type, Object... args) {
    List<T> values = listLimited(hql, type, 1, args);
    return values.isEmpty() ? null : values.getFirst();
  }

  @Override
  public long count(String hql, Object... args) {
    Long value = scalar(hql, Long.class, args);
    return value == null ? 0L : value;
  }

  @Override
  public int execute(String hql, Object... args) {
    return bind(em.createQuery(hql), args).executeUpdate();
  }

  @Override
  public int nativeUpdate(String sql, Object... args) {
    return bind(em.createNativeQuery(sql), args).executeUpdate();
  }

  @Override
  public <T> T nativeScalar(String sql, Class<T> type, Object... args) {
    Object value = bind(em.createNativeQuery(sql), args).getSingleResult();
    return value == null ? null : type.cast(value);
  }

  @Override
  public <T> T find(Class<T> type, Object id) {
    return em.find(type, id);
  }

  @Override
  public <T> T findLocked(Class<T> type, Object id) {
    return em.find(type, id, LockModeType.PESSIMISTIC_WRITE);
  }

  @Override
  public <T> List<T> locked(String hql, Class<T> type, Object... args) {
    return list(hql, type, LockModeType.PESSIMISTIC_WRITE, args);
  }

  @Override
  public <T> T lockedFirst(String hql, Class<T> type, Object... args) {
    Query query = bind(em.createQuery(hql, type), args);
    query.setMaxResults(1);
    query.setLockMode(LockModeType.PESSIMISTIC_WRITE);
    @SuppressWarnings("unchecked")
    List<T> result = query.getResultList();
    return result.isEmpty() ? null : result.getFirst();
  }

  @Override
  public <T> T saveAndFlush(T entity) {
    em.persist(entity);
    em.flush();
    return entity;
  }

  @Override
  public void delete(Object entity) {
    if (entity != null) em.remove(entity);
  }

  @Override
  public void flush() {
    em.flush();
  }

  @Override
  public LocalDate currentDate() {
    Object value = em.createQuery("select current_date").getSingleResult();
    if (value instanceof Date date) return date.toLocalDate();
    if (value instanceof LocalDate date) return date;
    return LocalDate.now(ZoneOffset.ofHours(7));
  }

  private Query bind(Query query, Object... args) {
    for (int i = 0; i < args.length; i++) query.setParameter(i + 1, args[i]);
    return query;
  }
}

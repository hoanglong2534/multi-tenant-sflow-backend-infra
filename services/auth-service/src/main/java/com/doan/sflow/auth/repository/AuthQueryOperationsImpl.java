package com.doan.sflow.auth.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Map;

/** Custom repository implementation — EntityManager do Spring Data inject. */
public class AuthQueryOperationsImpl implements AuthQueryOperations {

  /** Các khoá giữ nguyên với hợp đồng frontend trước khi refactor SQL sang HQL. */
  private static final String MANAGED_DEPARTMENT_IDS =
      "select d.id from Department d where d.managerUserId = :id order by d.id";
  private static final String ACTING_FOR_ROWS =
      "select new map(u.fullName as fullName, d.endDate as toDate) from Delegation d"
          + " join User u on u.id = d.delegatorId"
          + " where d.delegateId = :id and d.status = 'ACTIVE'"
          + " and current_date between d.startDate and d.endDate"
          + " order by d.endDate, u.fullName";
  private static final String ROLE_NAMES =
      "select distinct r.name from Role r"
          + " where r.id in (select ur.id.roleId from UserRole ur where ur.id.userId = :id)"
          + " or r.id in (select pr.id.roleId from PositionRole pr"
          + " join User u on u.position.id = pr.id.positionId where u.id = :id)"
          + " order by r.name";
  private static final String TENANT_ADMIN_EXISTS =
      "select case when count(r) > 0 then true else false end from Role r"
          + " where (r.roleCode = 'TENANT_ADMIN' or r.name = 'TENANT_ADMIN')"
          + " and (r.id in (select ur.id.roleId from UserRole ur where ur.id.userId = :id)"
          + " or r.id in (select pr.id.roleId from PositionRole pr"
          + " join User u on u.position.id = pr.id.positionId where u.id = :id))";
  private static final String DEPARTMENT_NAME =
      "select d.name from Department d where d.id = :id";
  private static final String POSITION_NAME = "select p.name from Position p where p.id = :id";
  private static final String ACTIVE_USER_ID_BY_EMAIL =
      "select u.id from User u where lower(u.email) = lower(:email)"
          + " and u.status = 'ACTIVE'";
  private static final String ACTIVE_USER_BY_EMAIL =
      "select new map(u.id as id,u.fullName as fullName,u.email as email,u.language as language)"
          + " from User u where lower(u.email) = lower(:email) and u.status = 'ACTIVE'";
  private static final String PERMISSIONS_QUERY =
      "select distinct rp.id.permissionCode from RolePermission rp"
          + " where rp.id.roleId in (select ur.id.roleId from UserRole ur where ur.id.userId = :userId)"
          + " or rp.id.roleId in (select pr.id.roleId from PositionRole pr"
          + " join User u on u.position.id = pr.id.positionId where u.id = :userId)";

  private final EntityManager entityManager;

  public AuthQueryOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public List<Long> findManagedDepartmentIds(long userId) {
    return query(MANAGED_DEPARTMENT_IDS, Long.class, Map.of("id", userId)).getResultList();
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findActingFor(long userId) {
    return (List<Map<String, Object>>)
        bind(entityManager.createQuery(ACTING_FOR_ROWS), Map.of("id", userId)).getResultList();
  }

  @Override
  public List<String> findRoleNames(long userId) {
    return query(ROLE_NAMES, String.class, Map.of("id", userId)).getResultList();
  }

  @Override
  public boolean isTenantAdmin(long userId) {
    Boolean allowed = scalar(TENANT_ADMIN_EXISTS, Boolean.class, Map.of("id", userId));
    return Boolean.TRUE.equals(allowed);
  }

  @Override
  public String findDepartmentName(long departmentId) {
    return first(DEPARTMENT_NAME, String.class, Map.of("id", departmentId));
  }

  @Override
  public String findPositionName(long positionId) {
    return first(POSITION_NAME, String.class, Map.of("id", positionId));
  }

  @Override
  public Long findActiveUserIdByEmail(String email) {
    return first(ACTIVE_USER_ID_BY_EMAIL, Long.class, Map.of("email", email));
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> findActiveUserByEmail(String email) {
    return (Map<String, Object>) first(ACTIVE_USER_BY_EMAIL, Map.class, Map.of("email", email));
  }

  @Override
  public List<String> findPermissionCodes(long userId) {
    return query(PERMISSIONS_QUERY, String.class, Map.of("userId", userId)).getResultList();
  }

  private <T> TypedQuery<T> query(String hql, Class<T> type, Map<String, Object> params) {
    return bind(entityManager.createQuery(hql, type), params);
  }

  private <T> T first(String hql, Class<T> type, Map<String, Object> params) {
    return query(hql, type, params).getResultStream().findFirst().orElse(null);
  }

  private <T> T scalar(String hql, Class<T> type, Map<String, Object> params) {
    return query(hql, type, params).getSingleResult();
  }

  private <Q extends Query> Q bind(Q query, Map<String, Object> params) {
    params.forEach(query::setParameter);
    return query;
  }
}

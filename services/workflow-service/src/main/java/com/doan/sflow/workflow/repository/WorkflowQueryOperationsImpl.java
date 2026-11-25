package com.doan.sflow.workflow.repository;

import com.doan.sflow.util.QueryResultSupport;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Custom repository implementation — EntityManager do Spring Data inject. */
public class WorkflowQueryOperationsImpl implements WorkflowQueryOperations {

  /** Các khoá giữ nguyên với hợp đồng frontend trước khi refactor sang JPA. */
  private static final String WORKFLOW_ROW_SELECT =
      "new map(w.id as id,w.workflowCode as workflowCode,w.name as workflowName,w.description as description,"
          + "w.status as status,"
          + "(select count(distinct ft.formCode) from FormTemplate ft where ft.workflow.id=w.id) as formCount,"
          + "u.id as createdById,u.fullName as createdByName,w.createdAt as createdAt,"
          + "(select ft.id from FormTemplate ft where ft.workflow.id=w.id order by"
          + " case when ft.status='PUBLISHED' then 0 else 1 end, ft.version desc, ft.id desc limit 1) as formId,"
          + "(select count(s) from WorkflowStep s where s.workflow.id=w.id) as stepCount)";

  private static final String WORKFLOW_DETAIL_SELECT =
      "new map(w.id as id,w.workflowCode as workflowCode,w.name as workflowName,w.description as description,"
          + "w.status as status,"
          + "(select ft.id from FormTemplate ft where ft.workflow.id=w.id order by"
          + " case when ft.status='PUBLISHED' then 0 else 1 end, ft.version desc, ft.id desc limit 1) as formId,"
          + "(select count(distinct ft.formCode) from FormTemplate ft where ft.workflow.id=w.id) as formCount,"
          + "(select count(t) from Ticket t join FormTemplate ft on ft.id=t.formId"
          + " where ft.workflow.id=w.id and t.status='PENDING') as runningTicketCount,"
          + "u.id as createdById,u.fullName as createdByName,w.createdAt as createdAt)";

  private static final String STEP_ROW_SELECT =
      "new map(s.id as id,s.stepOrder as stepOrder,s.stepCode as stepCode,s.name as stepName,"
          + "case when s.stepType='INFO' then 'TASK' else s.stepType end as stepType,"
          + "coalesce(s.approverType,case when s.assignmentType='USER' then 'SPECIFIC_USER'"
          + " when s.assignmentType='ROLE' then 'SPECIFIC_ROLE'"
          + " when s.assignmentType='DEPARTMENT_HEAD' then 'DEPARTMENT_MANAGER'"
          + " else 'DEPARTMENT_POOL' end) as approverType,"
          + "s.approverRankLevel as approverRankLevel,"
          + "au.id as approverUserId,au.fullName as approverUserName,"
          + "ar.id as approverRoleId,ar.name as approverRoleName,"
          + "d.id as handlingDepartmentId,d.name as handlingDepartmentName,"
          + "s.assignmentStrategy as assignmentRuleType,"
          + "fu.id as fallbackUserId,fu.fullName as fallbackUserName,"
          + "s.slaHours as slaHours,s.conditions as conditions,s.canDelegate as canDelegate)";

  private static final String WORKFLOW_FROM =
      " from Workflow w left join User u on u.id = w.createdBy";

  private static final String WORKFLOW_WHERE =
      " where w.status in :statuses"
          + " and (:q is null or lower(w.name) like lower(:like) or lower(w.workflowCode) like lower(:like))";

  private static final Map<String, String> SORT_COLUMNS =
      Map.of(
          "id", "w.id",
          "name", "w.name",
          "workflowCode", "w.workflowCode",
          "workflowName", "w.name",
          "createdAt", "w.createdAt");

  private static final String ROLE_MEMBERS =
      "select distinct u.id from User u"
          + " where u.status = 'ACTIVE'"
          + " and (u.id in (select ur.id.userId from UserRole ur where ur.id.roleId = :roleId)"
          + " or u.id in (select holder.id from User holder"
          + " join PositionRole pr on pr.id.positionId = holder.position.id"
          + " where pr.id.roleId = :roleId))"
          + " order by u.id";

  private final EntityManager entityManager;

  public WorkflowQueryOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findWorkflowPage(WorkflowListFilter filter) {
    Query query =
        bind(
            entityManager.createQuery(
                "select "
                    + WORKFLOW_ROW_SELECT
                    + WORKFLOW_FROM
                    + WORKFLOW_WHERE
                    + " order by "
                    + SORT_COLUMNS.get(filter.getSortKey())
                    + " "
                    + filter.getSortDirection()),
            workflowParams(filter));
    query.setMaxResults(filter.getSize());
    query.setFirstResult(filter.getPage() * filter.getSize());
    return (List<Map<String, Object>>) query.getResultList();
  }

  @Override
  public long countWorkflows(WorkflowListFilter filter) {
    Long total =
        bind(
                entityManager.createQuery(
                    "select count(w)" + WORKFLOW_FROM + WORKFLOW_WHERE, Long.class),
                workflowParams(filter))
            .getSingleResult();
    return total == null ? 0L : total;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> findWorkflowRow(long id) {
    List<Map<String, Object>> rows =
        (List<Map<String, Object>>)
            bind(
                    entityManager.createQuery(
                        "select "
                            + WORKFLOW_DETAIL_SELECT
                            + WORKFLOW_FROM
                            + " where w.id = :id"),
                    Map.of("id", id))
                .getResultList();
    return QueryResultSupport.firstRow(rows);
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findStepRows(long workflowId) {
    return (List<Map<String, Object>>)
        bind(
                entityManager.createQuery(
                    "select "
                        + STEP_ROW_SELECT
                        + " from WorkflowStep s"
                        + " left join s.approverUser au"
                        + " left join s.approverRole ar"
                        + " left join s.handlingDepartment d"
                        + " left join s.fallbackUser fu"
                        + " where s.workflow.id = :workflowId order by s.stepOrder, s.id"),
                Map.of("workflowId", workflowId))
            .getResultList();
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findWorkflowForms(long id) {
    return (List<Map<String, Object>>)
        bind(
                entityManager.createQuery(
                    "select new map(f.id as formId,f.formCode as formCode,f.name as formName,"
                        + "f.status as status,f.version as version) from FormTemplate f"
                        + " where f.workflow.id = :id order by f.id"),
                Map.of("id", id))
            .getResultList();
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findFormsUsingWorkflow(long id) {
    return (List<Map<String, Object>>)
        bind(
                entityManager.createQuery(
                    "select new map(f.id as id,f.formCode as formCode) from FormTemplate f"
                        + " where f.workflow.id = :id"),
                Map.of("id", id))
            .getResultList();
  }

  @Override
  public long countRunningTickets(long id) {
    Long count =
        bind(
                entityManager.createQuery(
                    "select count(t) from Ticket t join FormTemplate ft on ft.id=t.formId"
                        + " where ft.workflow.id=:id and t.status='PENDING'",
                    Long.class),
                Map.of("id", id))
            .getSingleResult();
    return count == null ? 0L : count;
  }

  @Override
  public Long findLatestFormId(long workflowId) {
    TypedQuery<Long> query =
        bind(
            entityManager.createQuery(
                "select f.id from FormTemplate f where f.workflow.id = :workflowId order by"
                    + " case when f.status='PUBLISHED' then 0 else 1 end, f.version desc, f.id desc",
                Long.class),
            Map.of("workflowId", workflowId));
    query.setMaxResults(1);
    List<Long> ids = query.getResultList();
    return ids.isEmpty() ? null : ids.getFirst();
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findConditionFields(long formId) {
    return (List<Map<String, Object>>)
        bind(
                entityManager.createQuery(
                    "select new map(f.fieldKey as fieldKey,f.label as fieldLabel,"
                        + "f.fieldType as fieldType,f.options as options) from FormField f"
                        + " where f.form.id = :formId order by f.sortOrder,f.id"),
                Map.of("formId", formId))
            .getResultList();
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findApproverCandidates(List<Long> ids) {
    return (List<Map<String, Object>>)
        bind(
                entityManager.createQuery(
                    "select new map(u.id as userId,u.fullName as fullName,d.name as departmentName,"
                        + "p.name as positionName) from User u left join u.department d left join u.position p"
                        + " where u.id in :ids and u.status='ACTIVE' order by u.fullName,u.id"),
                Map.of("ids", ids))
            .getResultList();
  }

  @Override
  public List<Long> findCandidateIds(CandidateKind kind, Object arg) {
    String hql =
        switch (kind) {
          case SPECIFIC_USER ->
              "select u.id from User u where u.id = :arg and u.status='ACTIVE'";
          case SPECIFIC_ROLE ->
              "select u.id from User u where u.status='ACTIVE' and ("
                  + "exists (select 1 from UserRole ur where ur.user.id=u.id and ur.role.id=:arg)"
                  + " or exists (select 1 from PositionRole pr where pr.position.id=u.position.id and pr.role.id=:arg))";
          case DEPARTMENT_POOL ->
              "select u.id from User u where u.department.id = :arg and u.status='ACTIVE'";
          case DEPARTMENT_MANAGER ->
              "select d.managerUserId from Department d join User requester on requester.department.id=d.id"
                  + " where requester.id = :arg";
          case RANK_THRESHOLD ->
              "select u.id from User u join u.position p where p.rankLevel <= :arg and u.status='ACTIVE'";
        };
    return bind(entityManager.createQuery(hql, Long.class), Map.of("arg", arg)).getResultList()
        .stream()
        .filter(id -> id != null && id > 0)
        .distinct()
        .toList();
  }

  @Override
  public boolean hasPermission(long actor, String code) {
    Long count =
        bind(
                entityManager.createQuery(
                    "select count(distinct rp) from RolePermission rp where rp.id.permissionCode=:code"
                        + " and (exists (select 1 from UserRole ur where ur.id.roleId=rp.id.roleId and ur.id.userId=:actor)"
                        + " or exists (select 1 from PositionRole pr where pr.id.roleId=rp.id.roleId"
                        + " and pr.id.positionId in (select u.position.id from User u where u.id=:actor)))",
                    Long.class),
                Map.of("code", code, "actor", actor))
            .getSingleResult();
    return count != null && count > 0;
  }

  @Override
  public List<Long> findActiveUserId(long userId) {
    return bind(
            entityManager.createQuery(
                "select u.id from User u where u.id = :id and u.status = 'ACTIVE'", Long.class),
            Map.of("id", userId))
        .getResultList();
  }

  @Override
  public List<Long> findRoleMemberIds(long roleId) {
    return bind(entityManager.createQuery(ROLE_MEMBERS, Long.class), Map.of("roleId", roleId))
        .getResultList();
  }

  @Override
  public List<Long> findManagerId(long submitterId) {
    return bind(
            entityManager.createQuery(
                "select u.manager.id from User u where u.id = :id and u.manager is not null",
                Long.class),
            Map.of("id", submitterId))
        .getResultList();
  }

  @Override
  public List<Long> findDepartmentChain(long submitterId) {
    List<Long> department =
        bind(
                entityManager.createQuery(
                    "select u.department.id from User u where u.id = :id", Long.class),
                Map.of("id", submitterId))
            .getResultList();
    if (department.isEmpty() || department.getFirst() == null) return List.of();
    long current = department.getFirst();
    for (int depth = 0; depth < 5 && current > 0; depth++) {
      List<Object[]> row =
          bind(
                  entityManager.createQuery(
                      "select d.managerUserId, d.parent.id from Department d where d.id = :id",
                      Object[].class),
                  Map.of("id", current))
              .getResultList();
      if (row.isEmpty()) return List.of();
      Object[] r = row.getFirst();
      if (r[0] != null) return List.of(((Number) r[0]).longValue());
      Object parent = r[1];
      current = parent instanceof Number n ? n.longValue() : 0;
    }
    return List.of();
  }

  @Override
  public <T> T getReference(Class<T> type, Object id) {
    return entityManager.getReference(type, id);
  }

  @Override
  public <T> T save(T entity) {
    entityManager.persist(entity);
    return entity;
  }

  private Map<String, Object> workflowParams(WorkflowListFilter filter) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("statuses", filter.getStatuses());
    params.put("q", filter.getQ());
    params.put("like", filter.getLike());
    return params;
  }

  private <Q extends Query> Q bind(Q query, Map<String, Object> params) {
    params.forEach(query::setParameter);
    return query;
  }
}

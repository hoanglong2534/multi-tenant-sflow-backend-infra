package com.doan.sflow.form.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import com.doan.sflow.util.QueryResultSupport;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Custom repository implementation — EntityManager do Spring Data inject. */
public class FormQueryOperationsImpl implements FormQueryOperations {

  /** Các khoá giữ nguyên với hợp đồng frontend trước khi refactor sang JPA. */
  private static final String ROW_SELECT =
      "new map(f.id as id,f.formCode as formCode,f.name as formName,f.name as name,"
          + "f.description as description,f.category.id as categoryId,c.name as categoryName,"
          + "f.formType as formType,f.status as status,f.currentVersion as currentVersion,"
          + "f.version as version,f.archiveReason as archiveReason,f.createdBy as createdById,"
          + "u.fullName as createdByName,"
          + "f.workflow.id as workflowId,w.name as workflowName,w.status as workflowStatus,"
          + "(select count(ws) from WorkflowStep ws where ws.workflow.id = w.id) as workflowStepCount,"
          + "(select count(ff) from FormField ff where ff.form.id = f.id) as fieldCount,"
          + "(select count(fv) from FormVersion fv where fv.form.id = f.id) as versionCount,"
          + "(select count(t) from Ticket t where t.formId = f.id) as ticketCount,"
          + "(select count(t2) from Ticket t2 where t2.formId = f.id"
          + " and t2.status in ('PENDING','REVISION_REQUESTED')) as runningTicketCount,"
          + "f.createdAt as createdAt,f.updatedAt as updatedAt)";

  private static final String ROW_FROM =
      " from FormTemplate f"
          + " left join f.category c"
          + " left join User u on u.id = f.createdBy"
          + " left join Workflow w on w.id = f.workflow.id";

  private static final Map<String, String> SORT_COLUMNS =
      Map.of(
          "id", "f.id",
          "formCode", "f.formCode",
          "formName", "f.name",
          "name", "f.name",
          "updatedAt", "f.updatedAt",
          "createdAt", "f.createdAt");

  private final EntityManager entityManager;

  public FormQueryOperationsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> findRows(FormListFilter filter) {
    Query query = bind(entityManager.createQuery("select " + ROW_SELECT + ROW_FROM + where(filter)
        + " order by " + SORT_COLUMNS.get(filter.getSortKey()) + " " + filter.getSortDirection()),
        params(filter));
    query.setFirstResult(filter.getPage() * filter.getSize());
    query.setMaxResults(filter.getSize());
    return (List<Map<String, Object>>) query.getResultList();
  }

  @Override
  public long countRows(FormListFilter filter) {
    Long total = bind(
            entityManager.createQuery("select count(f)" + ROW_FROM + where(filter), Long.class),
            params(filter))
        .getSingleResult();
    return total == null ? 0L : total;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> findRow(long id) {
    List<Map<String, Object>> rows =
        (List<Map<String, Object>>) bind(
                entityManager.createQuery("select " + ROW_SELECT + ROW_FROM + " where f.id = :id"),
                Map.of("id", id))
            .getResultList();
    return QueryResultSupport.firstRow(rows);
  }

  private String where(FormListFilter filter) {
    StringBuilder where = new StringBuilder(" where f.status in :statuses");
    List<Long> real = filter.getSelectedCategories().stream().filter(v -> v != 0L).toList();
    if (filter.getSelectedCategories().contains(0L)) {
      if (real.isEmpty()) where.append(" and f.category.id is null");
      else where.append(" and (f.category.id is null or f.category.id in :categoryIds)");
    } else if (!real.isEmpty()) {
      where.append(" and f.category.id in :categoryIds");
    }
    if (filter.getFormType() != null) where.append(" and f.formType = :formType");
    if (filter.getWorkflowId() != null) where.append(" and f.workflow.id = :workflowId");
    if (filter.getLike() != null)
      where.append(
          " and (lower(f.name) like lower(:like) or lower(coalesce(f.formCode,'')) like lower(:like))");
    return where.toString();
  }

  private Map<String, Object> params(FormListFilter filter) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("statuses", filter.getStatuses());
    List<Long> real = filter.getSelectedCategories().stream().filter(v -> v != 0L).toList();
    if (!real.isEmpty()) params.put("categoryIds", real);
    if (filter.getFormType() != null) params.put("formType", filter.getFormType());
    if (filter.getWorkflowId() != null) params.put("workflowId", filter.getWorkflowId());
    if (filter.getLike() != null) params.put("like", filter.getLike());
    return params;
  }

  private <Q extends Query> Q bind(Q query, Map<String, Object> params) {
    params.forEach(query::setParameter);
    return query;
  }
}

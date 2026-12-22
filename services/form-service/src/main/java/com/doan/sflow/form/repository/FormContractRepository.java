package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormTemplate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface FormContractRepository extends Repository<FormTemplate, Long> {
  String FORM_DETAILS = """
      select new map(f.id as id,
      f.formCode as formCode,
      f.name as formName,
      f.name as name,
      f.description as description,
      f.category.id as categoryId,
      c.name as categoryName,
      f.formType as formType,
      f.status as status,
      f.currentVersion as currentVersion,
      f.version as version,
      f.archiveReason as archiveReason,
      f.createdBy as createdById,
      u.fullName as createdByName,
      f.workflow.id as workflowId,
      w.name as workflowName,
      w.status as workflowStatus,
      (select count(ws) from WorkflowStep ws where ws.workflow.id = w.id) as workflowStepCount,
      (select count(ff) from FormField ff where ff.form.id = f.id) as fieldCount,
      (select count(fv) from FormVersion fv where fv.form.id = f.id) as versionCount,
      (select count(t) from Ticket t where t.formId = f.id) as ticketCount,
      (select count(t2) from Ticket t2 where t2.formId = f.id and t2.status in ('PENDING','REVISION_REQUESTED')) as runningTicketCount,
      f.createdAt as createdAt,
      f.updatedAt as updatedAt) from FormTemplate f
      left join f.category c
      left join User u on u.id = f.createdBy
      left join Workflow w on w.id = f.workflow.id
      """;

  String FILTERS = """
      where f.status in :statuses
        and (:allCategories = true or (:uncategorized = true and f.category is null)
             or f.category.id in :categoryIds)
        and (:formType is null or f.formType = :formType)
        and (:workflowId is null or f.workflow.id = :workflowId)
        and (:pattern is null or lower(f.name) like lower(:pattern)
             or lower(coalesce(f.formCode, '')) like lower(:pattern))
      """;

  @Query(value = FORM_DETAILS + FILTERS, countQuery = "select count(f) from FormTemplate f " + FILTERS)
  Page<Map<String, Object>> findFormPage(
      Set<String> statuses, boolean allCategories, boolean uncategorized,
      List<Long> categoryIds, String formType, Long workflowId, String pattern, Pageable pageable);

  @Query(FORM_DETAILS + "where f.id = :id")
  List<Map<String, Object>> findFormDetails(long id);
}

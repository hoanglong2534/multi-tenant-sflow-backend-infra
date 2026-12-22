package com.doan.sflow.workflow.repository;

import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import com.doan.sflow.domain.entity.Workflow;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRepository extends JpaRepository<Workflow, Long> {

  boolean existsByWorkflowCode(String workflowCode);

  Optional<Workflow> findByWorkflowCode(String workflowCode);

  @Query(value = """
      select new map(w.id as id,
      w.workflowCode as workflowCode,
      w.name as workflowName,
      w.description as description,
      w.status as status,
      (select count(distinct ft.formCode) from FormTemplate ft where ft.workflow.id=w.id) as formCount,
      u.id as createdById,
      u.fullName as createdByName,
      w.createdAt as createdAt,
      (select ft.id from FormTemplate ft where ft.workflow.id=w.id order by case when ft.status='PUBLISHED' then 0 else 1 end, ft.version desc, ft.id desc limit 1) as formId,
      (select count(s) from WorkflowStep s where s.workflow.id=w.id) as stepCount) from Workflow w
      left join User u on u.id = w.createdBy where w.status in :statuses and (:q is null or lower(w.name) like lower(:pattern) or lower(w.workflowCode) like lower(:pattern))
      """, countQuery = """
      select count(w) from Workflow w where w.status in :statuses
        and (:q is null or lower(w.name) like lower(:pattern) or lower(w.workflowCode) like lower(:pattern))
      """)
  Page<Map<String, Object>> findWorkflowPage(
      Set<String> statuses, String q, String pattern, Pageable pageable);
}

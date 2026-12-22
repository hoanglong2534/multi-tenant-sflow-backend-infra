package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.Workflow;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface WorkflowContractRepository extends Repository<Workflow, Long> {
  @Query("""
      select new map(w.id as id,w.workflowCode as workflowCode,w.name as workflowName,w.description
      as description,w.status as status,(select ft.id from FormTemplate ft where
      ft.workflow.id=w.id order by case when ft.status='PUBLISHED' then 0 else 1 end, ft.version
      desc, ft.id desc limit 1) as formId,(select count(distinct ft.formCode) from FormTemplate ft
      where ft.workflow.id=w.id) as formCount,(select count(t) from Ticket t join FormTemplate ft
      on ft.id=t.formId where ft.workflow.id=w.id and t.status='PENDING') as
      runningTicketCount,u.id as createdById,u.fullName as createdByName,w.createdAt as createdAt)
      from Workflow w left join User u on u.id = w.createdBy where w.id = :id
      """)
  Map<String, Object> findWorkflowRow(long id);

  @Query("""
      select new map(s.id as id,s.stepOrder as stepOrder,s.stepCode as stepCode,s.name as
      stepName,case when s.stepType='INFO' then 'TASK' else s.stepType end as
      stepType,coalesce(s.approverType,case when s.assignmentType='USER' then 'SPECIFIC_USER' when
      s.assignmentType='ROLE' then 'SPECIFIC_ROLE' when s.assignmentType='DEPARTMENT_HEAD' then
      'DEPARTMENT_MANAGER' else 'DEPARTMENT_POOL' end) as approverType,s.approverRankLevel as
      approverRankLevel,au.id as approverUserId,au.fullName as approverUserName,ar.id as
      approverRoleId,ar.name as approverRoleName,d.id as handlingDepartmentId,d.name as
      handlingDepartmentName,s.assignmentStrategy as assignmentRuleType,fu.id as
      fallbackUserId,fu.fullName as fallbackUserName,s.slaHours as slaHours,s.conditions as
      conditions,s.canDelegate as canDelegate) from WorkflowStep s left join s.approverUser au left
      join s.approverRole ar left join s.handlingDepartment d left join s.fallbackUser fu where
      s.workflow.id = :workflowId order by s.stepOrder, s.id
      """)
  List<Map<String, Object>> findStepRows(long workflowId);

  @Query("""
      select new map(f.id as formId,f.formCode as formCode,f.name as formName,f.status as
      status,f.version as version) from FormTemplate f where f.workflow.id = :id order by f.id
      """)
  List<Map<String, Object>> findWorkflowForms(long id);

  @Query("""
      select new map(f.id as id,f.formCode as formCode) from FormTemplate f where f.workflow.id =
      :id
      """)
  List<Map<String, Object>> findFormsUsingWorkflow(long id);

  @Query("""
      select count(t) from Ticket t join FormTemplate ft on ft.id=t.formId where ft.workflow.id=:id
      and t.status='PENDING'
      """)
  long countRunningTickets(long id);

  @Query("""
      select f.id from FormTemplate f where f.workflow.id = :workflowId order by case when
      f.status='PUBLISHED' then 0 else 1 end, f.version desc, f.id desc limit 1
      """)
  Long findLatestFormId(long workflowId);

  @Query("""
      select new map(f.fieldKey as fieldKey,f.label as fieldLabel,f.fieldType as
      fieldType,f.options as options) from FormField f where f.form.id = :formId order by
      f.sortOrder,f.id
      """)
  List<Map<String, Object>> findConditionFields(long formId);

  @Query("""
      select count(distinct rp)>0 from RolePermission rp where rp.id.permissionCode=:code and
      (exists (select 1 from UserRole ur where ur.id.roleId=rp.id.roleId and ur.id.userId=:actor)
      or exists (select 1 from PositionRole pr where pr.id.roleId=rp.id.roleId and pr.id.positionId
      in (select u.position.id from User u where u.id=:actor)))
      """)
  boolean hasPermission(long actor, String code);
}

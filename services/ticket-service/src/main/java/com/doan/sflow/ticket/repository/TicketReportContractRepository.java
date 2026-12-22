package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.Ticket;
import com.doan.sflow.domain.entity.TicketStep;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;

public interface TicketReportContractRepository extends Repository<Ticket, Long> {

  @Query("select s from TicketStep s where s.status='PENDING' order by s.ticketId,s.stepOrder,s.id")
  List<TicketStep> findPendingSteps();

  @Query("select new map(w.id as id,w.name as name) from WorkflowStep w")
  List<Map<String, Object>> findWorkflowStepNames();

  @Query("""
      select new map(t.id as ticketId,coalesce(t.ticketCode,'T-'||t.id) as
      ticketCode,coalesce(f.name,'') as formName,coalesce(u.fullName,'') as creatorName,t.createdAt
      as createdAt) from Ticket t left join FormTemplate f on f.id=t.formId left join User u on
      u.id=t.submitterId where t.status='PENDING'
      """)
  List<Map<String, Object>> findDashboardTickets();

  @Query("""
      select count(t) from Ticket t where t.submitterId=?1 and t.status in
      ('PENDING','REVISION_REQUESTED')
      """)
  Long countPendingSubmissions(long actor);

  @Query("select count(t) from Ticket t where t.submitterId=?1 and t.status='REVISION_REQUESTED'")
  Long countRevisionRequests(long actor);

  @Query("select count(t) from Ticket t where t.submitterId=?1 and t.status<>'DRAFT'")
  Long countSubmittedTickets(long actor);

  @Query("""
      select new map(t.id as ticketId,coalesce(t.ticketCode,'T-'||t.id) as
      ticketCode,coalesce(f.name,'') as formName,t.status as
      status,coalesce(t.submittedAt,t.createdAt) as submittedAt,case when
      coalesce(t.revisionCount,0)>=3 then 0 else 3-coalesce(t.revisionCount,0) end as
      revisionsLeft,(select w.name from TicketStep s left join WorkflowStep w on
      w.id=s.workflowStepId where s.ticketId=t.id and s.status='PENDING' order by s.stepOrder) as
      stepName) from Ticket t left join FormTemplate f on f.id=t.formId where t.submitterId=?1 and
      t.status<>'DRAFT' order by coalesce(t.submittedAt,t.createdAt) desc
      """)
  List<Map<String, Object>> findRecentSubmissions(long actor);

  @Query("""
      select new map(d.id as id,d.name as name) from Department d where d.managerUserId=?1 order by
      d.sortOrder,d.id
      """)
  List<Map<String, Object>> findManagedDepartments(long actor);

  @Query("""
      select count(u) from User u where u.department.id in ?1 and u.status not in
      ('ANONYMIZED','INACTIVE')
      """)
  Long countDepartmentUsers(Set<Long> tree);

  @Query("""
      select count(t) from Ticket t, User u where u.id=t.submitterId and u.department.id in ?1 and
      t.status in ('PENDING','REVISION_REQUESTED')
      """)
  Long countPendingDepartmentTickets(Set<Long> tree);

  @Query("""
      select count(t) from Ticket t, User u where u.id=t.submitterId and u.department.id in ?1 and
      t.status='PENDING' and exists(select 1 from TicketStep s where s.ticketId=t.id and
      s.status='PENDING' and s.dueDate<?2 and s.stepOrder=(select min(x.stepOrder) from TicketStep
      x where x.ticketId=t.id and x.status='PENDING'))
      """)
  Long countOverdueDepartmentTickets(Set<Long> tree, OffsetDateTime now);

  @Query("""
      select count(t) from Ticket t, User u where u.id=t.submitterId and u.department.id in ?1 and
      t.completedAt>=?2 and t.completedAt<?3
      """)
  Long countCompletedDepartmentTickets(Set<Long> tree, OffsetDateTime monthStart, OffsetDateTime monthEnd);

  @Query("""
      select new map(t.id as ticketId,coalesce(t.ticketCode,'T-'||t.id) as ticketCode,a.fullName as
      assigneeName,s.dueDate as dueDate) from Ticket t, User u, TicketStep s left join User a on
      a.id=s.assigneeUserId where u.id=t.submitterId and u.department.id in ?1 and
      t.status='PENDING' and s.ticketId=t.id and s.status='PENDING' and s.dueDate<?2 and
      s.stepOrder=(select min(x.stepOrder) from TicketStep x where x.ticketId=t.id and
      x.status='PENDING') order by s.dueDate limit 5
      """)
  List<Map<String, Object>> findOverdueDepartmentTickets(Set<Long> tree, OffsetDateTime now);

  @Query("select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')")
  Long countActiveUsers();

  @Query("select count(d) from Department d")
  Long countDepartments();

  @Query("select count(f) from FormTemplate f where f.status='PUBLISHED'")
  Long countPublishedForms();

  @Query("""
      select new map(t.id as ticketId,coalesce(t.ticketCode,'T-'||t.id) as
      ticketCode,coalesce(s.stepName,w.name,'') as stepName) from TicketStep s left join
      WorkflowStep w on w.id=s.workflowStepId, Ticket t where t.id=s.ticketId and
      t.status='PENDING' and s.status='PENDING' and s.assigneeUserId=?1 and
      s.createdFrom='ADMIN_FALLBACK' order by t.createdAt limit 100
      """)
  List<Map<String, Object>> findConfigurationWarnings(long actor);

  @Query("""
      select distinct new map(w.id as workflowId,w.name as workflowName) from Workflow w,
      WorkflowStep s where s.workflow.id=w.id and w.status='PUBLISHED' and s.stepType='APPROVAL'
      and s.assignmentType in ('ROLE','DEPARTMENT_HEAD','DIRECT_MANAGER','SUBMITTER_DEPT_HEAD') and
      s.assignmentStrategy is null order by w.name
      """)
  List<Map<String, Object>> findUnassignedSteps();

  @Query("select count(l) from OrgLevel l")
  long countOrgLevels();

  @Query("select count(d) from Department d")
  long countAllDepartments();

  @Query("select count(p) from Position p")
  long countPositions();

  @Query("select count(f) from FormTemplate f where f.status='PUBLISHED'")
  long countAllPublishedForms();

  @Query("select count(w) from Workflow w where w.status='PUBLISHED'")
  long countPublishedWorkflows();

  @Query("select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')")
  long countAllActiveUsers();

  @Query("select new map(c.id as id,c.name as name) from FormCategory c order by c.sortOrder,c.name")
  List<Map<String, Object>> findReportCategories();

  @Query("""
      select new map(f.formCode as formCode,f.name as formName,f.id as formId,f.category.id as
      categoryId) from FormTemplate f where f.status='PUBLISHED' order by f.name
      """)
  List<Map<String, Object>> findReportForms();

  @Query("""
      select new map(t.id as id,t.ticketCode as ticketCode,t.status as status,t.submittedAt as
      submittedAt,t.completedAt as completedAt,d.id as departmentId,d.name as
      departmentName,u.fullName as submitterName,f.id as formId,f.formCode as formCode,f.name as
      formName,c.id as categoryId,c.name as categoryName) from Ticket t join User u on
      u.id=t.submitterId left join Department d on d.id=u.department.id left join FormTemplate f on
      f.id=t.formId left join FormCategory c on c.id=f.category.id where t.status<>'DRAFT' and
      (:unrestricted=true or u.department.id in :departments) and (:allStatuses=true or t.status in
      :statuses) and (:start is null or t.submittedAt>=:start) and (:endDate is null or
      t.submittedAt<:endDate) and (:allCategories=true or f.category.id in :categories) and
      (:allForms=true or f.formCode in :forms) order by case when t.submittedAt is null then 1 else
      0 end,t.submittedAt desc,t.id desc
      """)
  List<Map<String, Object>> findReportRows(boolean unrestricted, Set<Long> departments,
      boolean allStatuses, List<String> statuses, OffsetDateTime start, OffsetDateTime endDate,
      boolean allCategories, List<Long> categories, boolean allForms, List<String> forms);
}

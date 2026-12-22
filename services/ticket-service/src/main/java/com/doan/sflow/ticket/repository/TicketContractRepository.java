package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.Ticket;
import com.doan.sflow.domain.entity.TicketStep;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

public interface TicketContractRepository extends JpaRepository<Ticket, Long> {

  @Query("""
      select new map(s.id as id,s.name as name,s.stepType as step_type,s.assignmentType as
      assignment_type,s.assignmentValue as assignment_value,s.assignmentStrategy as
      assignment_strategy,s.stepOrder as step_order,s.slaHours as sla_hours,s.fallbackUser.id as
      fallback_user_id) from WorkflowStep s where s.workflow.id=?1 order by s.stepOrder
      """)
  List<Map<String, Object>> findWorkflowSteps(Long workflowId);

  @Query("""
      select u.id from User u where u.status='ACTIVE' and (exists(select 1 from UserRole ur, Role r
      where ur.user.id=u.id and ur.role.id=r.id and (r.roleCode='TENANT_ADMIN' or
      r.name='TENANT_ADMIN')) or exists(select 1 from PositionRole pr, User holder, Role r where
      holder.id=u.id and pr.position.id=holder.position.id and pr.role.id=r.id and
      (r.roleCode='TENANT_ADMIN' or r.name='TENANT_ADMIN'))) order by u.id
      """)
  Long findTenantAdminId();

  @Query("select f.formCode from FormTemplate f where f.id=?1")
  String findFormCode(long formId);

  @Query("select u.fullName from User u where u.id=?1")
  String findUserName(Long actor);

  @Query("""
      select new map(f.fieldKey as field_key,f.fieldType as field_type,f.required as
      required,f.validationRules as validation_rules,f.options as options) from FormField f where
      f.form.id=?1 order by f.sortOrder,f.id
      """)
  List<Map<String, Object>> findValidationFields(long formId);

  @Query("select count(a) from TicketAttachment a where a.ticketId=?1 and a.fieldKey=?2")
  Long countFieldAttachments(long ticketId, String key);

  @Query("""
      select d.delegateId from Delegation d where d.delegatorId=?1 and d.status='ACTIVE' and
      d.startDate<=?2 and d.endDate>=?2 order by d.id desc limit 1
      """)
  Long findActiveDelegate(long delegator, LocalDate today);

  @Query("select d.id from Department d where d.managerUserId=?1")
  List<Long> findManagedDepartmentIds(long actor);

  @Query("""
      select u.id from User u where u.status='ACTIVE' and (exists(select 1 from UserRole ur where
      ur.user.id=u.id and ur.role.id=?1) or exists(select 1 from PositionRole pr where
      pr.position.id=u.position.id and pr.role.id=?1)) order by u.id
      """)
  List<Long> findActiveRoleMembers(Long id);

  @Query("select p.rankLevel from User u left join u.position p where u.id=?1")
  Integer findPositionRank(long actor);

  @Query("""
      select s.assigneeUserId from TicketStep s where s.ticketId=?1 and s.actionAt is not null and
      s.assigneeUserId is not null
      """)
  List<Long> findPriorAssignees(long ticketId);

  @Query("""
      select new map(u.id as id,u.fullName as fullName,u.username as username,u.avatarUrl as
      avatarUrl,d.name as departmentName,p.name as positionName,p.rankLevel as rankLevel,(select
      count(s) from TicketStep s where s.assigneeUserId=u.id and s.status='PENDING') as
      openStepCount) from User u left join u.department d left join u.position p where
      u.status='ACTIVE' and u.id<>?1 order by case when p.rankLevel is null then 1 else 0 end,
      p.rankLevel,u.fullName
      """)
  List<Map<String, Object>> findForwardCandidates(long actor);

  @Query("select count(s) from TicketStep s where s.ticketId=?1")
  Long countSteps(long ticketId);

  @Query("select s from TicketStep s where s.ticketId=?1 and s.stepOrder>?2")
  List<TicketStep> findLaterSteps(long ticketId, int order);

  @Query("""
      select new map(s.id as id,s.name as name,s.stepType as step_type,s.assignmentType as
      assignment_type,s.assignmentValue as assignment_value,s.stepOrder as step_order) from
      WorkflowStep s where s.workflow.id=?1 order by s.stepOrder
      """)
  List<Map<String, Object>> findPreviewSteps(Long workflow);

  @Query("select count(s) from TicketStep s where s.ticketId=?1 and s.actionAt is not null")
  Long countActedSteps(long id);

  @Modifying
  @Transactional
  @Query("update TicketStep s set s.status='SKIPPED' where s.ticketId=?1 and s.status='PENDING'")
  int cancelRevisionSteps(long id);

  @Query("select t.submissionRound from Ticket t where t.id=?1")
  Integer findSubmissionRound(long id);

  @Query("""
      select new map(t.id as id,t.submissionRound as round,t.data as data) from Ticket t where
      t.id=?1 limit 1
      """)
  Map<String, Object> findSubmissionData(long id);

  @Query("""
      select s from TicketStep s where s.ticketId=?1 and s.status in ('WAITING','PENDING') order by
      s.stepOrder,s.id
      """)
  List<TicketStep> findOpenSteps(long id);

  @Modifying
  @Transactional
  @Query("""
      update TicketStep s set s.status='SKIPPED' where s.ticketId=?1 and s.status in
      ('PENDING','WAITING') and s.id<>?2
      """)
  int skipOtherSteps(long ticketId, long stepId);

  @Query("""
      select f.workflow.id from FormTemplate f where f.id=?1 and f.workflow.status='PUBLISHED'
      order by f.workflow.id
      """)
  Long findFirstWorkflow(long form);

  @Query("select f.currentVersion from FormTemplate f where f.id=?1 and f.status='PUBLISHED'")
  Integer findPublishedVersion(long form);

  @Query("""
      select u.status='ACTIVE' and (u.lockedUntil is null or u.lockedUntil<?2) and not
      exists(select 1 from TicketStep s where s.ticketId=?1 and s.assigneeUserId=u.id and
      s.actionAt is not null) from User u where u.id=?3
      """)
  Boolean isAvailableAssignee(long ticketId, OffsetDateTime timestamp, Long candidate);

  @Query("select count(s) from TicketStep s where s.assigneeUserId=?1 and s.status='PENDING'")
  Long countPendingAssignments(Long candidate);

  @Query("select u.id from User u where u.department.id=?1")
  List<Long> findDepartmentUsers(long targetId);

  @Query("select u.id from User u join u.position p where p.rankLevel<=?1")
  List<Long> findUsersByRank(int rank);

  @Query("select u.manager.id from User u where u.id=?1 and u.manager is not null")
  List<Long> findDirectManagers(long submitter);

  @Query("select u.department.id from User u where u.id=?1 and u.department is not null")
  Long findDepartmentId(long submitter);

  @Query("""
      select new map(d.managerUserId as manager, d.parent.id as parent) from Department d where
      d.id=?1 limit 1
      """)
  Map<String, Object> findDepartmentManager(Long dept);

  @Query("select u.id from User u where u.department.id=?1 and u.status='ACTIVE' order by u.id")
  List<Long> findActiveDepartmentUsers(long targetId);

  @Query("""
      select u.id from User u join u.position p where p.rankLevel<=?1 and u.status='ACTIVE' order
      by p.rankLevel,u.id
      """)
  List<Long> findActiveUsersByRank(int rank);

  @Query("""
      select new map(d.managerUserId as manager,d.parent.id as parent) from Department d where
      d.id=?1 limit 1
      """)
  Map<String, Object> findManagerAndParent(Long dept);

  @Query("""
      select new map(s.id as id,s.workflowStepId as workflow_step_id,s.assigneeUserId as
      assignee_user_id,s.delegatedFromUserId as delegated_from_user_id,s.status as status,s.comment
      as comment,s.actionAt as action_at,s.startedAt as started_at,s.completedAt as
      completed_at,s.dueDate as due_date,s.stepName as step_name,s.stepType as
      step_type,s.assignedByRule as assigned_by_rule,s.createdFrom as created_from,s.stepOrder as
      step_order,u.fullName as assignee_name,u.avatarUrl as assignee_avatar,d.fullName as
      delegated_name,d.avatarUrl as delegated_avatar) from TicketStep s left join User u on
      u.id=s.assigneeUserId left join User d on d.id=s.delegatedFromUserId where s.ticketId=?1
      order by s.stepOrder,s.id
      """)
  List<Map<String, Object>> findTicketSteps(long ticketId);

  @Query("""
      select new map(a.id as id,a.fileName as fileName,a.fileSize as fileSize,a.fieldKey as
      fieldKey,a.uploadedAt as uploadedAt,a.uploadedBy as userId,u.fullName as fullName,u.avatarUrl
      as avatarUrl) from TicketAttachment a left join User u on u.id=a.uploadedBy where
      a.ticketId=?1 order by a.id
      """)
  List<Map<String, Object>> findAttachments(long ticketId);

  @Query("""
      select new map(f.id as id,f.formCode as formCode,f.name as formName,t.formVersionId as
      version,f.category.id as categoryId,fc.name as categoryName) from Ticket t, FormTemplate f
      left join f.category fc where f.id=?1 and t.id=?2 limit 1
      """)
  Map<String, Object> findTicketForm(long formId, Object id);

  @Query("""
      select h.submittedValues from TicketSubmissionHistory h where h.id.ticketId=?1 and
      h.id.submissionRound=?2
      """)
  String findRevisionComment(Object id, int round);

  @Query("select count(s) from TicketStep s where s.ticketId=?1 and s.assigneeUserId=?2")
  Long countAssignedSteps(long id, long actor);

  @Query("""
      select u.department.id from User u where u.id=(select t.submitterId from Ticket t where
      t.id=?1)
      """)
  Long findSubmitterDepartment(long id);

  @Query("""
      select count(rp)>0 from RolePermission rp where rp.id.permissionCode=?1 and (exists(select 1
      from UserRole ur where ur.role.id=rp.role.id and ur.user.id=?2) or exists(select 1 from
      PositionRole pr, User u where pr.role.id=rp.role.id and u.position.id=pr.position.id and
      u.id=?2))
      """)
  Boolean hasPermission(String permission, long actor);

  @Query("""
      select count(r)>0 from Role r where (r.roleCode=?1 or r.name=?1) and (exists(select 1 from
      UserRole ur where ur.role.id=r.id and ur.user.id=?2) or exists(select 1 from PositionRole pr,
      User u where pr.role.id=r.id and u.position.id=pr.position.id and u.id=?2))
      """)
  Boolean hasRole(String roleName, long actor);

  @Query("""
      select count(r)>0 from Role r where r.isSystem=true and (exists(select 1 from UserRole ur
      where ur.role.id=r.id and ur.user.id=?1) or exists(select 1 from PositionRole pr, User u
      where pr.role.id=r.id and u.position.id=pr.position.id and u.id=?1))
      """)
  Boolean hasSystemRole(long actor);

  @Query("select s from TicketStep s where s.ticketId=?1 order by s.stepOrder")
  List<TicketStep> findCurrentSteps(long ticketId);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("""
      select s from TicketStep s where s.ticketId=?1 and s.status='PENDING' order by
      s.stepOrder,s.id
      """)
  List<TicketStep> lockPendingSteps(long ticketId);

  @Query("""
      select s from TicketStep s where s.ticketId=?1 and s.status='PENDING' order by
      s.stepOrder,s.id
      """)
  List<TicketStep> findPendingStepsForTicket(long ticketId);

  @Query("select d.id from Department d where d.parent.id=?1")
  List<Long> findChildDepartments(Long current);

  @Query("select u.manager.id from User u where u.id=?1")
  Long findManagerId(long actor);

  @Query("select ur.user.id from UserRole ur where ur.role.id=?1 order by ur.user.id")
  List<Long> findDirectRoleMembers(long roleId);

  @Query("""
      select u.id from User u, PositionRole pr where pr.role.id=?1 and pr.position.id=u.position.id
      order by u.id
      """)
  List<Long> findPositionRoleMembers(long roleId);

  @Query("""
      select new map(u.id as id,u.fullName as fullName,u.avatarUrl as avatarUrl,d.name as
      departmentName,p.name as positionName,(select count(s) from TicketStep s where
      s.assigneeUserId=u.id and s.status='PENDING') as openStepCount) from User u left join
      u.department d left join u.position p where u.status='ACTIVE' and (:holder is null or
      u.id<>:holder) and (:admin=true or u.department.id in :managed) and exists(select 1 from
      RolePermission rp where rp.id.permissionCode='TICKET_APPROVE' and (rp.role.id in (select
      ur.role.id from UserRole ur where ur.user.id=u.id) or rp.role.id in (select pr.role.id from
      PositionRole pr where pr.position.id=u.position.id))) and (:pattern is null or
      lower(u.fullName) like cast(:pattern as String) or lower(u.username) like cast(:pattern as String)) order by (select count(s)
      from TicketStep s where s.assigneeUserId=u.id and s.status='PENDING'),u.fullName limit 100
      """)
  List<Map<String, Object>> findReassignmentCandidates(Long holder, String pattern, boolean admin, Set<Long> managed);

  default Set<Long> departmentTree(Collection<Long> roots) {
    Set<Long> result = new LinkedHashSet<>();
    ArrayDeque<Long> queue = new ArrayDeque<>();
    for (Long root : roots) if (root != null && result.add(root)) queue.addLast(root);
    while (!queue.isEmpty()) {
      Long current = queue.removeFirst();
      for (Long child : findChildDepartments(current)) {
        if (child != null && result.add(child)) queue.addLast(child);
      }
      if (result.size() > 10000) break;
    }
    return result;
  }

  static List<Long> parseIds(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    return Arrays.stream(raw.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(Long::valueOf)
        .distinct()
        .toList();
  }

  static List<String> statusList(String raw) {
    return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }
  static OffsetDateTime vnStart(LocalDate date) {
    return date.atStartOfDay().atOffset(ZoneOffset.ofHours(7));
  }

  static OffsetDateTime vnEndExclusive(LocalDate date) {
    return date.plusDays(1).atStartOfDay().atOffset(ZoneOffset.ofHours(7));
  }

  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select e from Ticket e where e.id = ?1")
  Ticket findLockedById(long id);

  @Query("select local date")
  LocalDate currentDate();
}

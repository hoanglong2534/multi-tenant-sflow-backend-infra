package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.FormTemplate;
import com.doan.sflow.domain.entity.Ticket;
import com.doan.sflow.domain.entity.TicketStep;
import com.doan.sflow.domain.entity.User;
import jakarta.persistence.criteria.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;

public interface TicketSearchContractRepository extends Repository<Ticket, Long> {

  @Query("""
      select new map(l.action as action,l.actorId as actor_id,u.fullName as actor_name,u.avatarUrl
      as actor_avatar,l.stepId as step_id,l.stepCode as step_code,l.comment as comment,l.createdAt
      as created_at,s.delegatedFromUserId as delegated_from_user_id,d.fullName as
      delegate_name,d.avatarUrl as delegate_avatar,l.targetId as target_id,target.fullName as
      target_name,target.avatarUrl as target_avatar) from TicketApprovalLog l left join User u on
      u.id=l.actorId left join TicketStep s on s.id=l.stepId left join User d on
      d.id=s.delegatedFromUserId left join User target on target.id=l.targetId where l.ticketId=?1
      order by l.createdAt,l.id
      """)
  List<Map<String, Object>> findTimelineEvents(long id);

  @Query("""
      select new map(s.id as id,s.stepName as step_name,s.comment as comment,s.actionAt as
      action_at,s.status as status,s.assigneeUserId as assignee_user_id,s.delegatedFromUserId as
      delegated_from_user_id,u.fullName as actor_name,u.avatarUrl as actor_avatar,d.fullName as
      delegate_name,d.avatarUrl as delegate_avatar) from TicketStep s left join User u on
      u.id=s.assigneeUserId left join User d on d.id=s.delegatedFromUserId where s.ticketId=?1 and
      s.actionAt is not null order by s.stepOrder,s.id
      """)
  List<Map<String, Object>> findTimelineSteps(long id);

  @Query("""
      select s.comment from TicketStep s where s.ticketId=?1 and s.comment is not null and
      trim(s.comment)<>'' order by case when s.actionAt is null then 1 else 0 end, s.actionAt
      desc,s.id desc limit 1
      """)
  String findLatestComment(long id);

  @Query("select u.department.id from User u where u.id=?1")
  Long findSubmitterDepartmentId(long submitterId);

  @Query("""
      select count(d)>0 from Delegation d where d.id=?1 and d.delegateId=?2 and d.delegatorId=?3
      and d.startDate<=?4 and d.endDate>=?4
      """)
  Boolean hasActiveDelegation(long delegationId, long delegate, long delegator, LocalDate day);

  String FILTERS = """
      where (:allStatuses = true or t.status in :statuses)
        and (:pattern = '' or lower(coalesce(t.ticketCode,'')) like cast(:pattern as String)
             or cast(t.id as String) like cast(:pattern as String)
             or lower(cast(t.data as String)) like cast(:pattern as String))
        and (:allCategories = true or t.formId in (select f.id from FormTemplate f where f.category.id in :categories))
        and (:allForms = true or t.formId in :forms)
        and (:allDepartments = true or t.submitterId in (select u.id from User u where u.department.id in :departments))
        and (cast(:submittedFrom as OffsetDateTime) is null or t.submittedAt >= :submittedFrom)
        and (cast(:submittedTo as OffsetDateTime) is null or t.submittedAt < :submittedTo)
        and (cast(:completedFrom as OffsetDateTime) is null or t.completedAt >= :completedFrom)
        and (cast(:completedTo as OffsetDateTime) is null or t.completedAt < :completedTo)
        and (:overdue = false or (t.status = 'PENDING' and exists (
             select 1 from TicketStep pending where pending.ticketId = t.id and pending.status = 'PENDING'
               and pending.dueDate < :now and pending.stepOrder = (
                 select min(firstStep.stepOrder) from TicketStep firstStep
                 where firstStep.ticketId = t.id and firstStep.status = 'PENDING'))))
      """;

  String VISIBILITY = """
        and (:actor is null or t.submitterId = :actor or (:related = true and exists (
             select 1 from TicketStep assigned where assigned.ticketId = t.id and assigned.assigneeUserId = :actor)))
      """;

  @Query(value = "select t.id from Ticket t " + FILTERS + VISIBILITY + """
      order by case when (:sortField = 'submittedAt' and t.submittedAt is null)
                     or (:sortField = 'completedAt' and t.completedAt is null)
                     or (:sortField = 'updatedAt' and t.updatedAt is null)
                     or (:sortField = 'priority' and t.priority is null)
                     or (:sortField = 'ticketCode' and t.ticketCode is null)
                     or (:sortField = 'createdAt' and t.createdAt is null)
                     or (:sortField = 'status' and t.status is null) then 1 else 0 end
      """, countQuery = "select count(t) from Ticket t " + FILTERS + VISIBILITY)
  Page<Long> findVisibleIds(Long actor, boolean related, String sortField,
      boolean allStatuses, List<String> statuses, String pattern,
      boolean allCategories, List<Long> categories, boolean allForms, List<Long> forms,
      boolean allDepartments, Set<Long> departments, OffsetDateTime submittedFrom, OffsetDateTime submittedTo,
      OffsetDateTime completedFrom, OffsetDateTime completedTo, boolean overdue, OffsetDateTime now, Pageable pageable);

  @Query("""
      select t.id as id,t.ticketCode as ticketCode,t.formId as formId,t.submitterId as submitterId,
             t.status as status,t.submittedAt as submittedAt
      from Ticket t
      where (:allTickets = true or t.submitterId = :actor)
        and (:allStatuses = true or t.status in :statuses)
        and (:pattern = '' or lower(coalesce(t.ticketCode,'')) like cast(:pattern as String)
             or cast(t.id as String) like cast(:pattern as String))
      order by t.createdAt desc, t.id desc
      """)
  List<Map<String, Object>> findTicketsForExport(long actor, boolean allTickets, boolean allStatuses,
      List<String> statuses, String pattern);

  @Query("""
      select t.id as id, t.ticketCode as ticketCode,t.status as status,t.priority as priority,
             t.submittedAt as submittedAt,t.createdAt as createdAt,t.updatedAt as updatedAt,t.completedAt as completedAt,
             s.assigneeUserId as assigneeUserId,s.assignedByRule as assignedByRule,
             s.delegatedFromUserId as delegatedFromUserId,s.startedAt as startedAt,
             submitter.department.id as submitterDepartmentId
      from Ticket t join t.steps s join User submitter on submitter.id=t.submitterId
      """ + FILTERS + """
        and s.status='PENDING' and s.stepOrder=(select min(step.stepOrder) from TicketStep step
            where step.ticketId=t.id and step.status='PENDING')
      """)
  List<Map<String, Object>> findAssignmentCandidates(boolean allStatuses, List<String> statuses, String pattern,
      boolean allCategories, List<Long> categories, boolean allForms, List<Long> forms,
      boolean allDepartments, Set<Long> departments, OffsetDateTime submittedFrom, OffsetDateTime submittedTo,
      OffsetDateTime completedFrom, OffsetDateTime completedTo, boolean overdue, OffsetDateTime now);
}

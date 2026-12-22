package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.TicketStep;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface TicketQueueContractRepository extends JpaRepository<TicketStep, Long> {

  @Query("""
      select new map(t.id as id,t.ticketCode as ticketCode,t.currentVersion as version,t.formId as
      formId,f.name as formName,t.submitterId as submitterId,u.fullName as creatorName,u.avatarUrl
      as creatorAvatar,t.submittedAt as submittedAt,t.updatedAt as updatedAt,s.startedAt as
      startedAt,s.dueDate as dueDate,t.priority as priority,t.data as data,ws.name as
      stepName,ws.assignmentValue as assignmentValue,ws.handlingDepartment.id as
      departmentId,d.name as departmentName) from Ticket t, TicketStep s, WorkflowStep ws,
      FormTemplate f, User u left join ws.handlingDepartment d where s.ticketId=t.id and
      ws.id=s.workflowStepId and t.formId=f.id and u.id=t.submitterId and t.status='PENDING' and
      s.status='PENDING' and s.assigneeUserId is null and ws.assignmentStrategy='QUEUE' and
      ws.assignmentType='ROLE' order by case when s.dueDate is null then 1 else 0 end,s.dueDate,
      case t.priority when 'URGENT' then 0 when 'HIGH' then 1 when 'NORMAL' then 2 else 3 end,
      t.submittedAt,t.id
      """)
  List<Map<String, Object>> findQueueTickets();

  @Query("""
      select new map(ws.id as stepId,ws.assignmentValue as assignmentValue,ws.handlingDepartment.id
      as departmentId,d.name as departmentName) from WorkflowStep ws left join
      ws.handlingDepartment d where ws.assignmentStrategy='QUEUE' and ws.assignmentType='ROLE'
      """)
  List<Map<String, Object>> findQueueDepartments();

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("""
      select s from TicketStep s where s.ticketId=?1 and s.status='PENDING' order by s.stepOrder
      limit 1
      """)
  TicketStep lockClaimableStep(long ticketId);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @Query("""
      select s from TicketStep s where s.ticketId=?1 and s.assigneeUserId=?2 and s.status='PENDING'
      order by s.stepOrder limit 1
      """)
  TicketStep lockReleasableStep(long ticketId, long actor);

  @Query("select u.status='ACTIVE' from User u where u.id=?1")
  Boolean isUserActive(long actor);

  @Query("select ur.role.id from UserRole ur where ur.user.id=?1")
  List<Long> findDirectRoles(long user);

  @Query("""
      select pr.role.id from PositionRole pr, User u where pr.position.id=u.position.id and u.id=?1
      """)
  List<Long> findPositionRoles(long user);

}

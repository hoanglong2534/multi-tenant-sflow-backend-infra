package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.Delegation;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

public interface DelegationContractRepository extends JpaRepository<Delegation, Long> {

  @Query("""
      select new map(d.id as id,d.delegateId as toUserId,u.fullName as toFullName,d.startDate as
      fromDate,d.endDate as toDate,d.reason as reason,d.status as status,d.delegatorId as
      delegatorId) from Delegation d, User u where u.id=d.delegateId and d.delegatorId=?1 order by
      d.startDate desc,d.id desc
      """)
  List<Map<String, Object>> findDelegations(long actor);

  @Query("""
      select count(s) from TicketStep s, Ticket t where t.id=s.ticketId and
      s.delegatedFromUserId=?1 and s.assigneeUserId=?2 and t.submittedAt>=?3 and t.submittedAt<?4
      """)
  long countDelegatedSteps(Long ownerId, Long fromId, OffsetDateTime fromInclusive, OffsetDateTime toExclusive);

  @Query("""
      select count(rp) from RolePermission rp where rp.id.permissionCode='DELEGATION_MANAGE' and
      (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=?1) or rp.role.id in
      (select pr.role.id from PositionRole pr, User u where u.position.id=pr.position.id and
      u.id=?1))
      """)
  Long countDelegationOverview(long actor);

  @Query("""
      select count(s) from TicketStep s where s.delegatedFromUserId=?1 and s.assigneeUserId=?2 and
      s.startedAt>=?3 and s.startedAt<=?4
      """)
  long countDelegatedActions(long ownerId, long delegateId, OffsetDateTime fromDate, OffsetDateTime toDate);

  @Modifying
  @Transactional
  @Query("""
      update TicketStep s set s.assigneeUserId=s.delegatedFromUserId,
      s.delegatedFromUserId=null,s.startedAt=coalesce(s.startedAt,?1) where
      s.delegatedFromUserId=?2 and s.assigneeUserId=?3 and s.status in ('PENDING','WAITING')
      """)
  int restoreDelegatedSteps(OffsetDateTime timestamp, long owner, long delegate);

  @Query("select count(s) from TicketStep s where s.delegatedFromUserId=?1 and s.assigneeUserId=?2")
  Long countStepsForDelegation(Object delegatorId, Object toUserId);

  @Query("""
      select new map(d.id as id,d.delegatorId as delegatorId,d.delegateId as toUserId,u.fullName as
      toFullName,d.startDate as fromDate,d.endDate as toDate,d.reason as reason,d.status as status)
      from Delegation d, User u where u.id=d.delegateId and d.id=?1 and d.delegatorId=?2 limit 1
      """)
  Map<String, Object> findDelegation(long id, long actor);

  @Query("""
      select count(rp)>0 from RolePermission rp where rp.id.permissionCode='TICKET_APPROVE' and
      (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=?1) or rp.role.id in
      (select pr.role.id from PositionRole pr, User u where u.position.id=pr.position.id and
      u.id=?1)) and exists(select 1 from User x where x.id=?1 and x.status='ACTIVE')
      """)
  Boolean isEligibleDelegate(long target);

  @Query("""
      select new map(d.id as id,d.delegatorId as fromId,owner.fullName as fromName,owner.avatarUrl
      as fromAvatar,d.delegateId as toId,delegate.fullName as toName,delegate.avatarUrl as
      toAvatar,delegate.status as toStatus,d.startDate as fromDate,d.endDate as toDate,d.reason as
      reason,d.createdAt as createdAt,d.status as status) from Delegation d, User owner, User
      delegate where owner.id=d.delegatorId and delegate.id=d.delegateId and d.delegatorId=?1 order
      by d.startDate desc,d.id desc
      """)
  List<Map<String, Object>> findGiven(long actor);

  @Query("""
      select new map(d.id as id,d.delegatorId as fromId,owner.fullName as fromName,owner.avatarUrl
      as fromAvatar,d.delegateId as toId,delegate.fullName as toName,delegate.avatarUrl as
      toAvatar,delegate.status as toStatus,d.startDate as fromDate,d.endDate as toDate,d.reason as
      reason,d.createdAt as createdAt,d.status as status) from Delegation d, User owner, User
      delegate where owner.id=d.delegatorId and delegate.id=d.delegateId and d.delegateId=?1 and
      d.status='ACTIVE' and d.endDate>=?2 order by d.startDate,d.id
      """)
  List<Map<String, Object>> findReceived(long actor, LocalDate today);

  @Query("""
      select new map(u.id as id,u.username as username,u.fullName as fullName,u.email as
      email,u.avatarUrl as avatarUrl,d.name as departmentName,p.name as positionName,(select
      count(s) from TicketStep s where s.assigneeUserId=u.id and s.status='PENDING') as
      openStepCount) from User u left join u.department d left join u.position p where
      u.status='ACTIVE' and u.id<>?1 and exists(select 1 from RolePermission rp where
      rp.id.permissionCode='TICKET_APPROVE' and (rp.role.id in (select ur.role.id from UserRole ur
      where ur.user.id=u.id) or rp.role.id in (select pr.role.id from PositionRole pr where
      pr.position.id=u.position.id))) and (?2 is null or lower(u.fullName) like cast(?2 as String) or
      lower(u.username) like cast(?2 as String)) order by u.fullName,u.id limit 50
      """)
  List<Map<String, Object>> findCandidates(long actor, String pattern);

  @Query("""
      select count(d) from Delegation d where d.delegatorId=?1 and d.status='ACTIVE' and
      d.startDate<=?3 and d.endDate>=?2 and (?4 is null or d.id<>?4)
      """)
  Long countOverlaps(long actor, LocalDate from, LocalDate to, Long exceptId);

  @Query("""
      select d.delegateId from Delegation d where d.delegatorId=?1 and d.status='ACTIVE' and
      d.startDate<=?3 and d.endDate>=?2 and (?4 is null or d.id<>?4)
      """)
  List<Long> findActiveDelegates(long actor, LocalDate from, LocalDate to, Long exceptId);
}

package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.Delegation;
import com.doan.sflow.domain.entity.Notification;
import com.doan.sflow.domain.entity.TicketStep;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.ticket.repository.TicketJpaSupport;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DelegationService {

  private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

  private static final String APPROVER_HQL =
      "exists(select 1 from RolePermission rp where rp.id.permissionCode='TICKET_APPROVE'"
          + " and (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=u.id)"
          + " or rp.role.id in (select pr.role.id from PositionRole pr where pr.position.id=u.position.id)))";

  private final TicketJpaSupport jpa;

  public DelegationService(TicketJpaSupport jpa) {
    this.jpa = jpa;
  }

  public List<Map<String, Object>> list(long actor, String state) {
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED").contains(state)) {
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    List<Map<String, Object>> rows =
        jpa.rows(
            "select new map(d.id as id,d.delegateId as toUserId,u.fullName as toFullName,"
                + "d.startDate as fromDate,d.endDate as toDate,d.reason as reason,"
                + "d.status as status,d.delegatorId as delegatorId)"
                + " from Delegation d, User u where u.id=d.delegateId and d.delegatorId=?1"
                + " order by d.startDate desc,d.id desc",
            actor);
    LocalDate today = currentDate();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      String computed = stateOf(Objects.toString(row.get("status"), ""),
          (LocalDate) row.get("fromDate"), (LocalDate) row.get("toDate"), today, false);
      row.put("state", computed);
      row.remove("status");
      row.remove("delegatorId");
      if (state != null && !state.equals(computed)) continue;
      Long fromId = ((Number) row.get("toUserId")).longValue();
      Long ownerId = actor;
      LocalDate from = (LocalDate) row.get("fromDate");
      LocalDate to = (LocalDate) row.get("toDate");
      row.put(
          "delegatedStepCount",
          jpa.count(
              "select count(s) from TicketStep s, Ticket t where t.id=s.ticketId"
                  + " and s.delegatedFromUserId=?1 and s.assigneeUserId=?2"
                  + " and t.submittedAt>=?3 and t.submittedAt<?4",
              ownerId,
              fromId,
              vnStart(from),
              vnStart(to.plusDays(1))));
      result.add(row);
    }
    return result;
  }

  public Map<String, Object> overview(long actor, String state) {
    Long allowed =
        jpa.scalar(
            "select count(rp) from RolePermission rp where rp.id.permissionCode='DELEGATION_MANAGE'"
                + " and (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=?1)"
                + " or rp.role.id in (select pr.role.id from PositionRole pr, User u"
                + " where u.position.id=pr.position.id and u.id=?2))",
            Long.class,
            actor,
            actor);
    if (allowed == null || allowed == 0)
      throw error("MSG-30", "Thiếu quyền DELEGATION_MANAGE", HttpStatus.FORBIDDEN);
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED", "CANCELLED").contains(state))
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    return Map.of(
        "given",
        overviewRows(actor, state, true),
        "received",
        overviewRows(actor, state, false));
  }

  private List<Map<String, Object>> overviewRows(long actor, String state, boolean given) {
    String hql =
        "select new map(d.id as id,d.delegatorId as fromId,owner.fullName as fromName,"
            + "owner.avatarUrl as fromAvatar,d.delegateId as toId,delegate.fullName as toName,"
            + "delegate.avatarUrl as toAvatar,delegate.status as toStatus,"
            + "d.startDate as fromDate,d.endDate as toDate,d.reason as reason,"
            + "d.createdAt as createdAt,d.status as status)"
            + " from Delegation d, User owner, User delegate where owner.id=d.delegatorId"
            + " and delegate.id=d.delegateId and "
            + (given ? "d.delegatorId=?1" : "d.delegateId=?1 and d.status='ACTIVE' and d.endDate>=?2")
            + (given ? "" : "")
            + " order by d.startDate "
            + (given ? "desc" : "asc")
            + ",d.id "
            + (given ? "desc" : "asc");
    List<Map<String, Object>> rows =
        given ? jpa.rows(hql, actor) : jpa.rows(hql, actor, currentDate());
    LocalDate today = currentDate();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      String computed =
          stateOf(Objects.toString(row.get("status"), ""),
              (LocalDate) row.get("fromDate"), (LocalDate) row.get("toDate"), today, true);
      row.put("state", computed);
      row.remove("status");
      if (state != null && !state.equals(computed)) continue;
      long ownerId = ((Number) row.get("fromId")).longValue();
      long delegateId = ((Number) row.get("toId")).longValue();
      row.put(
          "delegatedStepCount",
          jpa.count(
              "select count(s) from TicketStep s where s.delegatedFromUserId=?1"
                  + " and s.assigneeUserId=?2 and s.startedAt>=?3 and s.startedAt<=?4",
              ownerId,
              delegateId,
              vnStart((LocalDate) row.get("fromDate")),
              vnStart(((LocalDate) row.get("toDate")).plusDays(1))));
      result.add(toOverviewRow(row));
    }
    return result;
  }

  private String stateOf(
      String status, LocalDate from, LocalDate to, LocalDate today, boolean overview) {
    if (overview && "CANCELLED".equals(status)) return "CANCELLED";
    if (!overview && !"ACTIVE".equals(status)) return "ENDED";
    if (from.isAfter(today)) return "UPCOMING";
    if (to.isBefore(today)) return "ENDED";
    return "ACTIVE";
  }

  private Map<String, Object> toOverviewRow(Map<String, Object> source) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", source.get("id"));
    row.put("fromUser", person(source.get("fromId"), source.get("fromName"), source.get("fromAvatar")));
    row.put("toUser", person(source.get("toId"), source.get("toName"), source.get("toAvatar")));
    row.put("toUserLocked", !"ACTIVE".equals(source.get("toStatus")));
    row.put("fromDate", source.get("fromDate"));
    row.put("toDate", source.get("toDate"));
    row.put("reason", source.get("reason"));
    row.put("state", source.get("state"));
    row.put("delegatedStepCount", source.get("delegatedStepCount"));
    row.put("createdAt", source.get("createdAt"));
    return row;
  }

  private Map<String, Object> person(Object id, Object name, Object avatar) {
    Map<String, Object> person = new LinkedHashMap<>();
    person.put("id", id);
    person.put("fullName", name);
    person.put("avatarUrl", avatar);
    return person;
  }

  public List<Map<String, Object>> candidates(long actor, String query) {
    String like = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String hql =
        "select new map(u.id as id,u.username as username,u.fullName as fullName,u.email as email,"
            + "u.avatarUrl as avatarUrl,d.name as departmentName,p.name as positionName,"
            + "(select count(s) from TicketStep s where s.assigneeUserId=u.id and s.status='PENDING')"
            + " as openStepCount) from User u left join u.department d left join u.position p"
            + " where u.status='ACTIVE' and u.id<>" + a.p(actor) + " and " + APPROVER_HQL;
    if (like != null) {
      hql += " and (lower(u.fullName) like " + a.p(like) + " or lower(u.username) like " + a.p(like) + ")";
    }
    hql += " order by u.fullName,u.id";
    return jpa.rowsLimited(hql, 50, a.values());
  }

  @Transactional
  public Map<String, Object> create(long actor, Map<String, Object> input) {
    long target = number(input.get("toUserId"), "toUserId");
    LocalDate from = parseDate(input.get("fromDate"));
    LocalDate to = parseDate(input.get("toDate"));
    validate(actor, target, from, to, null);
    String reason = Objects.toString(input.get("reason"), null);
    Delegation entity =
        Delegation.builder()
            .delegatorId(actor)
            .delegateId(target)
            .startDate(from)
            .endDate(to)
            .status("ACTIVE")
            .reason(reason)
            .createdAt(OffsetDateTime.now())
            .build();
    jpa.saveAndFlush(entity);
    jpa.saveAndFlush(
        Notification.builder()
            .userId(target)
            .type("DELEGATION_RECEIVED")
            .title("Bạn được ủy quyền xử lý công việc")
            .body(reason == null ? "Bạn vừa nhận một ủy quyền mới." : reason)
            .referenceType("DELEGATION")
            .referenceId(entity.getId())
            .isRead(false)
            .createdAt(OffsetDateTime.now())
            .build());
    return get(entity.getId(), actor);
  }

  @Transactional
  public Map<String, Object> update(long id, long actor, Map<String, Object> input) {
    Map<String, Object> old = get(id, actor);
    LocalDate from =
        input.containsKey("fromDate")
            ? parseDate(input.get("fromDate"))
            : toDate(old.get("fromDate"));
    LocalDate to =
        input.containsKey("toDate") ? parseDate(input.get("toDate")) : toDate(old.get("toDate"));
    long target = ((Number) old.get("toUserId")).longValue();
    validate(actor, target, from, to, id);
    Delegation entity = jpa.find(Delegation.class, id);
    // SQL cũ có where ... and status='ACTIVE': ủy quyền đã hủy/kết thúc không bị mutate.
    if ("ACTIVE".equals(entity.getStatus())) {
      entity.setStartDate(from);
      entity.setEndDate(to);
      entity.setReason(Objects.toString(input.getOrDefault("reason", old.get("reason")), null));
    }
    return get(id, actor);
  }

  @Transactional
  public Map<String, Object> cancel(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"ACTIVE".equals(row.get("state")))
      throw error("MSG-34", "Chỉ có thể hủy ủy quyền đang hiệu lực", HttpStatus.CONFLICT);
    Delegation entity = jpa.find(Delegation.class, id);
    entity.setStatus("CANCELLED");
    long owner = ((Number) row.get("delegatorId")).longValue();
    long delegate = ((Number) row.get("toUserId")).longValue();
    jpa.execute(
        "update TicketStep s set s.assigneeUserId=s.delegatedFromUserId,"
            + " s.delegatedFromUserId=null,s.startedAt=coalesce(s.startedAt,?1)"
            + " where s.delegatedFromUserId=?2 and s.assigneeUserId=?3"
            + " and s.status in ('PENDING','WAITING')",
        OffsetDateTime.now(),
        owner,
        delegate);
    return get(id, actor);
  }

  @Transactional
  public void delete(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"UPCOMING".equals(row.get("state")))
      throw error("MSG-34", "Chỉ xóa được ủy quyền sắp tới", HttpStatus.CONFLICT);
    Long used =
        jpa.scalar(
            "select count(s) from TicketStep s where s.delegatedFromUserId=?1 and s.assigneeUserId=?2",
            Long.class,
            row.get("delegatorId"),
            row.get("toUserId"));
    if (used != null && used > 0)
      throw error("MSG-34", "Ủy quyền đã phát sinh bước xử lý", HttpStatus.CONFLICT);
    jpa.delete(jpa.find(Delegation.class, id));
  }

  private Map<String, Object> get(long id, long actor) {
    Map<String, Object> row =
        jpa.firstRow(
            "select new map(d.id as id,d.delegatorId as delegatorId,d.delegateId as toUserId,"
                + "u.fullName as toFullName,d.startDate as fromDate,d.endDate as toDate,"
                + "d.reason as reason,d.status as status)"
                + " from Delegation d, User u where u.id=d.delegateId and d.id=?1"
                + " and d.delegatorId=?2",
            id,
            actor);
    if (row == null) throw error("MSG-32", "Không tìm thấy ủy quyền", HttpStatus.NOT_FOUND);
    String status = Objects.toString(row.get("status"), "");
    LocalDate from = (LocalDate) row.get("fromDate");
    LocalDate to = (LocalDate) row.get("toDate");
    row.put("state", stateOf(status, from, to, currentDate(), false));
    return row;
  }

  private void validate(long actor, long target, LocalDate from, LocalDate to, Long exceptId) {
    if (target == actor)
      throw error("MSG-106", "Không thể tự ủy quyền cho chính mình", HttpStatus.BAD_REQUEST);
    if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 364)
      throw error(
          "MSG-107", "Khoảng ngày ủy quyền không hợp lệ (tối đa 365 ngày)", HttpStatus.BAD_REQUEST);
    if (exceptId == null && from.isBefore(currentDate()))
      throw error("MSG-107", "Ngày bắt đầu không được ở quá khứ", HttpStatus.BAD_REQUEST);
    Boolean active =
        jpa.scalar(
            "select count(rp)>0 from RolePermission rp"
                + " where rp.id.permissionCode='TICKET_APPROVE'"
                + " and (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=?1)"
                + " or rp.role.id in (select pr.role.id from PositionRole pr, User u"
                + " where u.position.id=pr.position.id and u.id=?1))"
                + " and exists(select 1 from User x where x.id=?1 and x.status='ACTIVE')",
            Boolean.class,
            target);
    if (!Boolean.TRUE.equals(active))
      throw error(
          "MSG-58",
          "Người được uỷ quyền phải đang hoạt động và có quyền xử lý bước",
          HttpStatus.BAD_REQUEST);
    String overlapHql =
        "select count(d) from Delegation d where d.delegatorId=?1 and d.status='ACTIVE'"
            + " and d.startDate<=?2 and d.endDate>=?3";
    Object[] overlapArgs = new Object[] {actor, to, from};
    if (exceptId != null) {
      overlapHql += " and d.id<>" + getNextParam(overlapArgs.length, overlapArgs);
      overlapArgs = append(overlapArgs, exceptId);
    }
    Long overlap = jpa.scalar(overlapHql, Long.class, overlapArgs);
    if (overlap != null && overlap > 0)
      throw error(
          "MSG-108", "Khoảng ngày chồng lấn với một ủy quyền khác", HttpStatus.UNPROCESSABLE_ENTITY);
    if (hasCycle(actor, target, from, to, exceptId))
      throw error("MSG-109", "Ủy quyền tạo thành vòng lặp", HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private boolean hasCycle(long actor, long target, LocalDate from, LocalDate to, Long exceptId) {
    // CTE cũ đi từ người nhận (target) theo chiều ủy quyền và tìm người uỷ quyền (actor):
    // actor -> target chỉ tạo vòng khi target đã có đường đi ngược lại tới actor.
    ArrayDeque<List<Long>> paths = new ArrayDeque<>();
    paths.addLast(List.of(target));
    while (!paths.isEmpty()) {
      List<Long> path = paths.removeFirst();
      if (path.size() >= 64) continue;
      long current = path.getLast();
      TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
      String hql =
          "select d.delegateId from Delegation d where d.delegatorId=" + a.p(current)
              + " and d.status='ACTIVE' and d.startDate<=" + a.p(to)
              + " and d.endDate>=" + a.p(from);
      if (exceptId != null) hql += " and d.id<>" + a.p(exceptId);
      for (Long id : jpa.list(hql, Long.class, a.values())) {
        if (id == null || path.contains(id)) continue;
        if (id.longValue() == actor) return true;
        List<Long> extended = new ArrayList<>(path);
        extended.add(id);
        paths.addLast(extended);
      }
    }
    return false;
  }

  private static String getNextParam(int index, Object[] args) {
    return "?" + (index + 1);
  }

  private static Object[] append(Object[] values, Object... tail) {
    Object[] result = java.util.Arrays.copyOf(values, values.length + tail.length);
    System.arraycopy(tail, 0, result, values.length, tail.length);
    return result;
  }

  /** SQL cũ dùng current_date của CSDL tenant, không dùng ngày của JVM. */
  private LocalDate currentDate() {
    return jpa.currentDate();
  }

  private static OffsetDateTime vnStart(LocalDate date) {
    return date.atStartOfDay().atOffset(VN_OFFSET);
  }

  private long number(Object value, String field) {
    if (value instanceof Number n) return n.longValue();
    throw error("MSG-58", field + " phải là số", HttpStatus.BAD_REQUEST);
  }

  private LocalDate parseDate(Object value) {
    if (value == null) throw error("MSG-107", "Thiếu ngày ủy quyền", HttpStatus.BAD_REQUEST);
    try {
      return LocalDate.parse(value.toString());
    } catch (RuntimeException ex) {
      throw error("MSG-107", "Ngày phải theo định dạng yyyy-MM-dd", HttpStatus.BAD_REQUEST);
    }
  }

  private LocalDate toDate(Object value) {
    if (value instanceof java.sql.Date date) return date.toLocalDate();
    if (value instanceof LocalDate date) return date;
    return LocalDate.parse(value.toString());
  }

  private BusinessException error(String code, String message, HttpStatus status) {
    return new BusinessException(code, message, status);
  }
}

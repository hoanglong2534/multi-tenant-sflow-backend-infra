package com.doan.sflow.ticket.service;

import com.doan.sflow.exception.BusinessException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DelegationService {
  /** BE-75: người nhận uỷ quyền phải có quyền xử lý bước, kể cả quyền kế thừa từ chức danh. */
  private static final String APPROVER_SQL =
      "exists(select 1 from role_permissions rp where rp.permission_code='TICKET_APPROVE'"
          + " and (rp.role_id in (select role_id from user_roles where user_id=u.id)"
          + " or rp.role_id in (select pr.role_id from position_roles pr where"
          + " pr.position_id=u.position_id)))";

  private final JdbcTemplate jdbc;

  public DelegationService(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public List<Map<String, Object>> list(long actor, String state) {
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED").contains(state)) {
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    String stateSql =
        "case when d.status<>'ACTIVE' then 'ENDED' when d.start_date>current_date then 'UPCOMING'"
            + " when d.end_date<current_date then 'ENDED' else 'ACTIVE' end";
    return jdbc.queryForList(
        "select d.id,d.delegate_id as \"toUserId\",u.full_name as \"toFullName\",d.start_date as"
            + " \"fromDate\",d.end_date as \"toDate\",d.reason,"
            + stateSql
            + " as state,(select count(*) from ticket_steps s join tickets t on t.id=s.ticket_id"
            + " where s.delegated_from_user_id=d.delegator_id and s.assignee_user_id=d.delegate_id"
            + " and t.submitted_at>=d.start_date::timestamptz and"
            + " t.submitted_at<(d.end_date+1)::timestamptz) as \"delegatedStepCount\" from"
            + " delegations d join users u on u.id=d.delegate_id where d.delegator_id=? and"
            + " (?::text is null or "
            + stateSql
            + "=?) order by d.start_date desc,d.id desc",
        actor,
        state,
        state);
  }

  public Map<String, Object> overview(long actor, String state) {
    Integer allowed = jdbc.queryForObject(
        "select count(*) from role_permissions rp where rp.permission_code='DELEGATION_MANAGE'"
            + " and (rp.role_id in (select role_id from user_roles where user_id=?)"
            + " or rp.role_id in (select pr.role_id from position_roles pr where"
            + " pr.position_id=(select position_id from users where id=?)))",
        Integer.class, actor, actor);
    if (allowed == null || allowed == 0)
      throw error("MSG-30", "Thiếu quyền DELEGATION_MANAGE", HttpStatus.FORBIDDEN);
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED", "CANCELLED").contains(state))
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    String expression = "case when d.status='CANCELLED' then 'CANCELLED' when d.start_date>current_date then 'UPCOMING' when d.end_date<current_date then 'ENDED' else 'ACTIVE' end";
    List<Map<String, Object>> given = jdbc.queryForList(
        "select d.id,d.delegator_id as \"fromId\",owner.full_name as \"fromName\",owner.avatar_url as \"fromAvatar\",d.delegate_id as \"toId\",delegate.full_name as \"toName\",delegate.avatar_url as \"toAvatar\",delegate.status as \"toStatus\",d.start_date as \"fromDate\",d.end_date as \"toDate\",d.reason,d.created_at as \"createdAt\","
            + expression + " as state,(select count(*) from ticket_steps s where s.delegated_from_user_id=d.delegator_id and s.assignee_user_id=d.delegate_id and s.started_at between d.start_date::timestamptz and (d.end_date+1)::timestamptz) as \"delegatedStepCount\" from delegations d join users owner on owner.id=d.delegator_id join users delegate on delegate.id=d.delegate_id where d.delegator_id=? and (?::text is null or " + expression + "=?) order by d.start_date desc,d.id desc",
        actor, state, state).stream().map(this::toOverviewRow).toList();
    List<Map<String, Object>> received = jdbc.queryForList(
        "select d.id,d.delegator_id as \"fromId\",owner.full_name as \"fromName\",owner.avatar_url as \"fromAvatar\",d.delegate_id as \"toId\",delegate.full_name as \"toName\",delegate.avatar_url as \"toAvatar\",delegate.status as \"toStatus\",d.start_date as \"fromDate\",d.end_date as \"toDate\",d.reason,d.created_at as \"createdAt\","
            + expression + " as state,(select count(*) from ticket_steps s where s.delegated_from_user_id=d.delegator_id and s.assignee_user_id=d.delegate_id and s.started_at between d.start_date::timestamptz and (d.end_date+1)::timestamptz) as \"delegatedStepCount\" from delegations d join users owner on owner.id=d.delegator_id join users delegate on delegate.id=d.delegate_id where d.delegate_id=? and d.status='ACTIVE' and d.end_date>=current_date and (?::text is null or " + expression + "=?) order by d.start_date,d.id",
        actor, state, state).stream().map(this::toOverviewRow).toList();
    return Map.of("given", given, "received", received);
  }

  private Map<String, Object> toOverviewRow(Map<String, Object> source) {
    Map<String, Object> row = new java.util.LinkedHashMap<>();
    row.put("id", source.get("id"));
    row.put("fromUser", person(source.get("fromId"), source.get("fromName"), source.get("fromAvatar")));
    row.put("toUser", person(source.get("toId"), source.get("toName"), source.get("toAvatar")));
    row.put("toUserLocked", !"ACTIVE".equals(source.get("toStatus")));
    row.put("fromDate", source.get("fromDate")); row.put("toDate", source.get("toDate"));
    row.put("reason", source.get("reason")); row.put("state", source.get("state"));
    row.put("delegatedStepCount", source.get("delegatedStepCount")); row.put("createdAt", source.get("createdAt"));
    return row;
  }

  private Map<String, Object> person(Object id, Object name, Object avatar) {
    Map<String, Object> person = new java.util.LinkedHashMap<>();
    person.put("id", id); person.put("fullName", name); person.put("avatarUrl", avatar);
    return person;
  }

  public List<Map<String, Object>> candidates(long actor, String query) {
    String like = query == null || query.isBlank() ? null : "%" + query.trim() + "%";
    return jdbc.queryForList(
        "select u.id,u.username,u.full_name as \"fullName\",u.email,"
            + "u.avatar_url as \"avatarUrl\",d.name as \"departmentName\","
            + "p.name as \"positionName\",(select count(*) from ticket_steps s "
            + "where s.assignee_user_id=u.id and s.status='PENDING') as \"openStepCount\" "
            + "from users u left join departments d on d.id=u.department_id "
            + "left join positions p on p.id=u.position_id where u.status='ACTIVE' and"
            + " u.id<>? and " + APPROVER_SQL + " and (?::text is null or lower(u.full_name) like lower(?) or"
            + " lower(u.username) like lower(?)) order by u.full_name,u.id limit 50",
        actor,
        like,
        like,
        like);
  }

  @Transactional
  public Map<String, Object> create(long actor, Map<String, Object> input) {
    long target = number(input.get("toUserId"), "toUserId");
    LocalDate from = parseDate(input.get("fromDate"));
    LocalDate to = parseDate(input.get("toDate"));
    validate(actor, target, from, to, null);
    String reason = Objects.toString(input.get("reason"), null);
    jdbc.update(
        "insert into delegations(delegator_id,delegate_id,start_date,end_date,status,reason)"
            + " values(?,?,?,?,'ACTIVE',?)",
        actor,
        target,
        from,
        to,
        reason);
    Long id =
        jdbc.queryForObject(
            "select currval(pg_get_serial_sequence('delegations','id'))", Long.class);
    jdbc.update(
        "insert into notifications(user_id,type,title,body,reference_type,reference_id)"
            + " values(?,'DELEGATION_RECEIVED','Bạn được ủy quyền xử lý công việc',coalesce(?,'Bạn"
            + " vừa nhận một ủy quyền mới.'),'DELEGATION',?)",
        target,
        reason,
        id);
    return get(id, actor);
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
    jdbc.update(
        "update delegations set start_date=?,end_date=?,reason=? where id=? and delegator_id=? and"
            + " status='ACTIVE'",
        from,
        to,
        input.getOrDefault("reason", old.get("reason")),
        id,
        actor);
    return get(id, actor);
  }

  @Transactional
  public Map<String, Object> cancel(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"ACTIVE".equals(row.get("state")))
      throw error("MSG-34", "Chỉ có thể hủy ủy quyền đang hiệu lực", HttpStatus.CONFLICT);
    jdbc.update(
        "update delegations set status='CANCELLED' where id=? and delegator_id=?", id, actor);
    // BE-75: trả lại các bước đang treo cho chính người uỷ quyền, không để đơn kẹt ở người nhận.
    jdbc.update(
        "update ticket_steps set assignee_user_id=delegated_from_user_id,"
            + " delegated_from_user_id=null,started_at=coalesce(started_at,now())"
            + " where delegated_from_user_id=? and assignee_user_id=? and status in ('PENDING','WAITING')",
        row.get("delegatorId"),
        row.get("toUserId"));
    return get(id, actor);
  }

  @Transactional
  public void delete(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"UPCOMING".equals(row.get("state")))
      throw error("MSG-34", "Chỉ xóa được ủy quyền sắp tới", HttpStatus.CONFLICT);
    Integer used =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where delegated_from_user_id=? and"
                + " assignee_user_id=?",
            Integer.class,
            row.get("delegatorId"),
            row.get("toUserId"));
    if (used != null && used > 0)
      throw error("MSG-34", "Ủy quyền đã phát sinh bước xử lý", HttpStatus.CONFLICT);
    jdbc.update("delete from delegations where id=? and delegator_id=?", id, actor);
  }

  private Map<String, Object> get(long id, long actor) {
    String stateSql =
        "case when d.status<>'ACTIVE' then 'ENDED' when d.start_date>current_date then 'UPCOMING'"
            + " when d.end_date<current_date then 'ENDED' else 'ACTIVE' end";
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select d.id,d.delegator_id as \"delegatorId\",d.delegate_id as"
                + " \"toUserId\",u.full_name as \"toFullName\",d.start_date as"
                + " \"fromDate\",d.end_date as \"toDate\",d.reason,d.status,"
                + stateSql
                + " as state from delegations d join users u on u.id=d.delegate_id where d.id=? and"
                + " d.delegator_id=?",
            id,
            actor);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy ủy quyền", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  private void validate(long actor, long target, LocalDate from, LocalDate to, Long exceptId) {
    if (target == actor)
      throw error("MSG-106", "Không thể tự ủy quyền cho chính mình", HttpStatus.BAD_REQUEST);
    if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 364)
      throw error(
          "MSG-107", "Khoảng ngày ủy quyền không hợp lệ (tối đa 365 ngày)", HttpStatus.BAD_REQUEST);
    if (exceptId == null && from.isBefore(LocalDate.now()))
      throw error("MSG-107", "Ngày bắt đầu không được ở quá khứ", HttpStatus.BAD_REQUEST);
    Boolean active =
        jdbc.queryForObject(
            "select exists(select 1 from users u where u.id=? and u.status='ACTIVE' and "
                + APPROVER_SQL + ")",
            Boolean.class,
            target);
    if (!Boolean.TRUE.equals(active))
      throw error(
          "MSG-58",
          "Người được uỷ quyền phải đang hoạt động và có quyền xử lý bước",
          HttpStatus.BAD_REQUEST);
    Boolean overlap =
        jdbc.queryForObject(
            "select exists(select 1 from delegations where delegator_id=? and status='ACTIVE' and"
                + " (?::bigint is null or id<>?) and start_date<=? and end_date>=?)",
            Boolean.class,
            actor,
            exceptId,
            exceptId,
            to,
            from);
    if (Boolean.TRUE.equals(overlap))
      throw error(
          "MSG-108",
          "Khoảng ngày chồng lấn với một ủy quyền khác",
          HttpStatus.UNPROCESSABLE_ENTITY);
    Boolean cycle =
        jdbc.queryForObject(
            "with recursive chain(user_id,path) as (select"
                + " delegate_id,array[delegator_id,delegate_id]::bigint[] from delegations where"
                + " delegator_id=? and status='ACTIVE' and start_date<=? and end_date>=? and"
                + " (?::bigint is null or id<>?) union all select"
                + " d.delegate_id,c.path||d.delegate_id from chain c join delegations d on"
                + " d.delegator_id=c.user_id where d.status='ACTIVE' and d.start_date<=? and"
                + " d.end_date>=? and not d.delegate_id=any(c.path) and cardinality(c.path)<64 and"
                + " (?::bigint is null or d.id<>?)) select exists(select 1 from chain where"
                + " user_id=?)",
            Boolean.class,
            target,
            to,
            from,
            exceptId,
            exceptId,
            to,
            from,
            exceptId,
            exceptId,
            actor);
    if (Boolean.TRUE.equals(cycle))
      throw error("MSG-109", "Ủy quyền tạo thành vòng lặp", HttpStatus.UNPROCESSABLE_ENTITY);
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

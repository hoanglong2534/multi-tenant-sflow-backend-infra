package com.doan.sflow.ticket.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
public class TicketApplicationService {
  private static final Logger log = LoggerFactory.getLogger(TicketApplicationService.class);
  private final JdbcTemplate jdbc;
  /**
   * Master database (tenant registry, packages, subscriptions). The routing {@link #jdbc} points
   * at the tenant database whenever TenantContext is bound, so package lookups must never use it.
   */
  private final JdbcTemplate masterJdbc;

  private final ObjectMapper mapper;

  public TicketApplicationService(JdbcTemplate jdbc,
      @org.springframework.beans.factory.annotation.Qualifier("tenantPool") javax.sql.DataSource tenantPool,
      ObjectMapper mapper,
      org.springframework.beans.factory.ObjectProvider<com.doan.sflow.ticket.service.RagStorageClient> ragStorageClient) {
    this.jdbc = jdbc;
    this.masterJdbc = new JdbcTemplate(tenantPool);
    this.mapper = mapper;
    this.ragStorageClient = ragStorageClient.getIfAvailable();
  }

  private final com.doan.sflow.ticket.service.RagStorageClient ragStorageClient;

  @Transactional
  public Map<String, Object> create(long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    long formId = number(req.get("formId"));
    int version =
        req.get("formVersionId") instanceof Number n
            ? n.intValue()
            : currentPublishedVersion(formId);
    if (version < 1) throw error("MSG-32", "Mẫu đơn chưa được xuất bản", HttpStatus.NOT_FOUND);
    String data = json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", Map.of()));
    String priority = priority(req.get("priority"));
    jdbc.update(
        "insert into tickets(form_id,form_version_id,submitter_id,status,data,priority)"
            + " values(?,?,?,'DRAFT',?::jsonb,?)",
        formId,
        version,
        actor,
        data,
        priority);
    Long id =
        jdbc.queryForObject("select currval(pg_get_serial_sequence('tickets','id'))", Long.class);
    return detail(Objects.requireNonNull(id), actor, true);
  }

  public Map<String, Object> internalTicketAttachmentStorage() {
    Long totalBytes = jdbc.queryForObject(
        "select coalesce(sum(file_size),0) from ticket_attachments", Long.class);
    return Map.of("totalBytes", totalBytes == null ? 0L : totalBytes);
  }

  /** Tổng dung lượng tệp tri thức do rag-service lưu (hợp đồng §6.2.3); trả 0 khi rag-service chưa triển khai. */
  public long internalKnowledgeFileStorage() {
    Map<String, Object> response = ragStorageClient == null ? null : ragStorageClient.fetchKnowledgeStorageBytes();
    if (response == null) return 0L;
    Object totalBytes = response.get("totalBytes");
    return totalBytes instanceof Number number ? number.longValue() : 0L;
  }

  @Transactional
  public Map<String, Object> update(long id, long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> t = owned(id, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(t.get("status")))
      throw error(
          "MSG-34",
          "Chỉ có thể sửa bản nháp, đơn đang hiệu chỉnh hoặc đã thu hồi",
          HttpStatus.CONFLICT);
    Object expectedVersion = req.get("version");
    if (expectedVersion instanceof Number n
        && n.intValue() != ((Number) t.get("current_version")).intValue())
      throw error("MSG-34", "Đơn đã được cập nhật ở nơi khác; hãy tải lại trước khi lưu", HttpStatus.CONFLICT);
    jdbc.update(
        "update tickets set data=?::jsonb,priority=?,current_version=current_version+1,updated_at=now() where id=?",
        json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", t.get("data"))),
        priority(req.getOrDefault("priority", t.get("priority"))),
        id);
    return detail(id, actor, true);
  }

  @Transactional
  public void delete(long id, long actor) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> t = owned(id, actor);
    if (!"DRAFT".equals(t.get("status")))
      throw error("MSG-34", "Chỉ xóa được đơn nháp", HttpStatus.CONFLICT);
    jdbc.update("delete from tickets where id=?", id);
  }

  @Transactional
  public Map<String, Object> submit(long id, long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> ticket = owned(id, actor);
    if (!Set.of("DRAFT", "RECALLED").contains(ticket.get("status")))
      throw error(
          "MSG-34",
          "Dùng luồng gửi lại riêng cho đơn đang yêu cầu hiệu chỉnh",
          HttpStatus.CONFLICT);
    Object expectedVersion = req.get("version");
    if (expectedVersion instanceof Number n
        && n.intValue() != ((Number) ticket.get("current_version")).intValue())
      throw error("MSG-34", "Đơn đã được cập nhật ở nơi khác; hãy tải lại trước khi gửi", HttpStatus.CONFLICT);
    Object values = req.containsKey("values") ? req.get("values") : ticket.get("data");
    validateTicketValues(id, ((Number) ticket.get("form_id")).longValue(), values);
    jdbc.update("update tickets set data=?::jsonb where id=?", json(values), id);
    ticket.put("data", values);
    long formId = ((Number) ticket.get("form_id")).longValue();
    Long workflowId = firstWorkflow(formId);
    if (workflowId == null)
      throw error(
          "MSG-82", "Mẫu đơn chưa gán quy trình đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select id,name,step_type,assignment_type,assignment_value,assignment_strategy,step_order,sla_hours,fallback_user_id"
                + " from workflow_steps where workflow_id=? order by step_order",
            workflowId);
    if (steps.isEmpty())
      throw error("MSG-82", "Quy trình chưa có bước", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("delete from ticket_steps where ticket_id=?", id);
    boolean first = true;
    for (Map<String, Object> step : steps) {
      String strategy = Objects.toString(step.get("assignment_strategy"), "");
      Long assignee = resolveAssignee(step, actor, id, strategy);
      Long delegate = assignee == null ? null : activeDelegate(assignee);
      String status = first ? "PENDING" : "WAITING";
      jdbc.update(
          "insert into"
              + " ticket_steps(ticket_id,workflow_step_id,assignee_user_id,delegated_from_user_id,status,step_order,step_name,step_type,due_date,assigned_by_rule,created_from,started_at)"
              + " values(?,?,?,?,?,?,?,?,CASE WHEN ? IS NULL OR ? THEN NULL ELSE now()+(? * interval '1 hour') END,?,'RULE',CASE WHEN ? THEN now() ELSE NULL END)",
          id,
          step.get("id"),
          delegate == null ? assignee : delegate,
          delegate,
          status,
          step.get("step_order"),
          step.get("name"),
          step.get("step_type"),
          step.get("sla_hours"),
          !"PENDING".equals(status) || assignee == null,
          step.get("sla_hours"),
          strategy,
          first);
      if (first && assignee != null)
        notifyUser(delegate == null ? assignee : delegate, "TICKET_ASSIGNED", "có bước mới chờ bạn xử lý", id);
      first = false;
    }
    String code = ticket.get("ticket_code") == null ? nextTicketCode(formId) : ticket.get("ticket_code").toString();
    jdbc.update(
        "update tickets set"
            + " status='PENDING',ticket_code=?,submitted_at=now(),submission_round=submission_round+1,current_version=current_version+1,updated_at=now()"
            + ",completed_at=null where id=?",
        code,
        id);
    String submitAction = "RECALLED".equals(ticket.get("status")) ? "RESUBMIT" : "SUBMIT";
    logEvent(id, null, null, submitAction, actor, null, null, "PENDING", null, null, null);
    return detail(id, actor, true);
  }

  /** BE-66: mã đơn theo từng mã mẫu đơn và tháng, đánh số qua bảng `code_sequences`. */
  private String nextTicketCode(long formId) {
    Map<String, Object> form =
        jdbc.queryForMap("select form_code from form_templates where id=?", formId);
    String formCode = Objects.toString(form.get("form_code")).trim();
    String month = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
    String key = formCode + "-" + month;
    jdbc.update("insert into code_sequences(seq_key,last_number) values(?,0) on conflict(seq_key) do nothing", key);
    Integer last =
        jdbc.queryForObject("select last_number from code_sequences where seq_key=? for update", Integer.class, key);
    int next = (last == null ? 0 : last) + 1;
    if (next > 9999)
      throw error("MSG-116", "Mẫu đơn đã dùng hết 9.999 số thứ tự trong tháng", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("update code_sequences set last_number=?,updated_at=now() where seq_key=?", next, key);
    return formCode + "-" + month + "-" + String.format("%04d", next);
  }

  private void logEvent(long ticketId, Long stepId, String stepCode, String action, Long actor,
      Long onBehalfOf, Long target, String toStatus, String comment, String fromStatus, String stepName) {
    jdbc.update(
        "insert into ticket_approval_logs(id,ticket_id,step_id,step_code,action,actor_id,actor_name,target_id,from_status,to_status,comment,created_at)"
            + " values(?,?,?,?,?,?,(select full_name from users where id=?),?,?,?,?,now())",
        java.util.UUID.randomUUID(),
        ticketId,
        stepId,
        stepCode,
        action,
        actor,
        actor,
        target,
        fromStatus == null ? "PENDING" : fromStatus,
        toStatus,
        comment);
  }

  private void validateTicketValues(long ticketId, long formId, Object rawValues) {
    if (!(rawValues instanceof Map<?, ?> values))
      throw error("MSG-58", "Giá trị các trường phải là một đối tượng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> fields = jdbc.queryForList(
        "select field_key,field_type,required,validation_rules,options from form_fields where form_id=? order by sort_order,id", formId);
    Set<String> knownKeys = new HashSet<>();
    List<String> invalid = new ArrayList<>();
    for (Map<String, Object> field : fields) {
      String key = Objects.toString(field.get("field_key"));
      knownKeys.add(key);
      Object value = values.get(key);
      Object rawOptions = decodeJson(field.get("options"));
      List<?> options = rawOptions instanceof List<?> list ? list : List.of();
      Object rawRules = decodeJson(field.get("validation_rules"));
      Map<?, ?> rules = rawRules instanceof Map<?, ?> map ? map : Map.of();
      boolean blank = value == null || value instanceof String s && s.isBlank() || value instanceof List<?> list && list.isEmpty();
      if ("FILE".equals(field.get("field_type"))) {
        Integer files = jdbc.queryForObject("select count(*) from ticket_attachments where ticket_id=? and field_key=?", Integer.class, ticketId, key);
        if (Boolean.TRUE.equals(field.get("required")) && (files == null || files == 0)) invalid.add(key);
        continue;
      }
      if (blank) {
        if (Boolean.TRUE.equals(field.get("required"))) invalid.add(key);
        continue;
      }
      boolean valid = switch (Objects.toString(field.get("field_type"))) {
        case "TEXT", "TEXTAREA" -> value instanceof String;
        case "NUMBER" -> value instanceof Number;
        case "DATE", "SELECT" -> value instanceof String;
        case "CHECKBOX" -> value instanceof Boolean || value instanceof List<?>;
        default -> false;
      };
      if (valid && "NUMBER".equals(field.get("field_type")) && value instanceof Number n) {
        valid = (!rules.containsKey("minValue") || rules.get("minValue") == null || n.doubleValue() >= ((Number) rules.get("minValue")).doubleValue())
            && (!rules.containsKey("maxValue") || rules.get("maxValue") == null || n.doubleValue() <= ((Number) rules.get("maxValue")).doubleValue());
      }
      if (valid && ("TEXT".equals(field.get("field_type")) || "TEXTAREA".equals(field.get("field_type"))) && value instanceof String s) {
        valid = (!rules.containsKey("minLength") || rules.get("minLength") == null || s.length() >= ((Number) rules.get("minLength")).intValue())
            && (!rules.containsKey("maxLength") || rules.get("maxLength") == null || s.length() <= ((Number) rules.get("maxLength")).intValue());
        if (valid && rules.get("customPattern") instanceof String pattern && !pattern.isBlank()) {
          try { valid = java.util.regex.Pattern.compile(pattern).matcher(s).matches(); }
          catch (java.util.regex.PatternSyntaxException ex) { valid = false; }
        }
      }
      if (valid && "DATE".equals(field.get("field_type")) && value instanceof String date) {
        try { java.time.LocalDate.parse(date); }
        catch (Exception ex) { valid = false; }
      }
      if (valid && "SELECT".equals(field.get("field_type"))) valid = options.contains(value);
      if (valid && "CHECKBOX".equals(field.get("field_type")) && value instanceof List<?> chosen)
        valid = options.containsAll(chosen) && chosen.stream().allMatch(String.class::isInstance);
      if (!valid) invalid.add(key);
    }
    for (Object key : values.keySet()) if (!(key instanceof String s) || !knownKeys.contains(s)) invalid.add(Objects.toString(key));
    if (!invalid.isEmpty())
      throw error("MSG-58", "Giá trị trường không hợp lệ: " + String.join(", ", invalid), HttpStatus.BAD_REQUEST);
  }

  private Long activeDelegate(long delegator) {
    List<Long> rows =
        jdbc.query(
            "select delegate_id from delegations where delegator_id=? and status='ACTIVE' and"
                + " current_date between start_date and end_date order by id desc limit 1",
            (rs, n) -> rs.getLong(1),
            delegator);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public Map<String, Object> list(int page, int size, String status, String q, String sort, Map<String,String> filters, long actor) {
    if (!hasPermission(actor, "TICKET_VIEW_ALL"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_ALL", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, null);
  }

  public Map<String, Object> mine(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (!hasPermission(actor, "TICKET_VIEW_OWN"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_OWN", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, actor);
  }

  public Map<String, Object> related(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    String like = q == null ? null : "%" + q + "%";
    String where =
        " where (t.submitter_id=? or exists(select 1 from ticket_steps s where s.ticket_id=t.id and"
            + " s.assignee_user_id=?)) and (?::text is null or t.status = any(string_to_array(?, ','))) and (?::text is null or"
            + " lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as text) like ? or t.data::text ilike ?)" + listFiltersWhere(filters);
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select t.id,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.status,t.submitted_at as \"submittedAt\" from tickets t"
                + where
                + orderClause(sort, "createdAt,desc", "t") + " limit ? offset ?",
            append(append(new Object[] {actor, actor, status, status, q, like, like, like}, listFilterArgs(filters)), size, page * size));
    data = frontendTicketRows(data);
    Long total =
        jdbc.queryForObject(
            "select count(distinct t.id) from tickets t" + where,
            Long.class,
            append(new Object[] {actor, actor, status, status, q, like, like, like}, listFilterArgs(filters)));
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(normalizeSort(sort, "createdAt,desc"))
            .build());
  }

  public Map<String, Object> export(long actor, String status, String q) {
    if (!hasPermission(actor, "REPORT_EXPORT"))
      throw error("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL");
    if (!all && !hasPermission(actor, "TICKET_VIEW_OWN"))
      throw error("MSG-30", "Thiếu quyền xem đơn", HttpStatus.FORBIDDEN);
    String like = q == null ? null : "%" + q + "%";
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select id,ticket_code as \"ticketCode\",form_id as \"formId\",submitter_id as"
                + " \"submitterId\",status,submitted_at as \"submittedAt\" from tickets where (? or"
                + " submitter_id=?) and (?::text is null or status = any(string_to_array(?, ','))) and (?::text is null or"
                + " lower(coalesce(ticket_code,'')) like lower(?) or cast(id as text) like ?) order"
                + " by created_at desc,id desc",
            all,
            actor,
            status,
            status,
            q,
            like,
            like);
    return Map.of("items", rows, "count", rows.size());
  }

  public Map<String, Object> assigned(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    String like = q == null ? null : "%" + q + "%";
    boolean awaiting = "true".equalsIgnoreCase(filters.get("awaitingMyAssignment"));
    String assignment = awaiting
        ? "s.assignee_user_id is null and s.assigned_by_rule='MANUAL' and ?=(with recursive chain(id,parent_id,manager_user_id,depth) as (select d.id,d.parent_id,d.manager_user_id,0 from departments d join users creator on creator.department_id=d.id where creator.id=t.submitter_id union all select p.id,p.parent_id,p.manager_user_id,c.depth+1 from departments p join chain c on p.id=c.parent_id) select manager_user_id from chain where manager_user_id is not null order by depth limit 1)"
        : "s.assignee_user_id=?";
    String delegationFilter = filters.get("delegationId") == null ? "" : " and exists(select 1 from delegations dg where dg.id=? and dg.delegate_id=? and dg.delegator_id=s.delegated_from_user_id and s.started_at::date between dg.start_date and dg.end_date)";
    String where = " where s.status='PENDING' and s.step_order=(select min(cs.step_order) from ticket_steps cs where cs.ticket_id=t.id and cs.status='PENDING') and " + assignment
        + " and (?::text is null or t.status = any(string_to_array(?, ',')))"
        + " and (?::text is null or lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as text) like ? or t.data::text ilike ?)" + delegationFilter + listFiltersWhere(filters);
    List<Object> args = new ArrayList<>();
    args.add(awaiting ? actor : actor);
    args.add(status); args.add(status); args.add(q); args.add(like); args.add(like); args.add(like);
    if (filters.get("delegationId") != null) { validateSingleLong(filters.get("delegationId"), "delegationId"); args.add(Long.valueOf(filters.get("delegationId"))); args.add(actor); }
    args.addAll(Arrays.asList(listFilterArgs(filters)));
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select distinct t.id,t.created_at,t.updated_at,t.completed_at,t.priority,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.submitter_id as \"submitterId\",t.status,t.submitted_at as"
                + " \"submittedAt\" from tickets t join ticket_steps s on s.ticket_id=t.id"
                + where
                + orderClause(sort, "submittedAt,desc", "t") + " limit ? offset ?",
            append(args.toArray(), size, page * size));
    rows = frontendTicketRows(rows);
    Long total =
        jdbc.queryForObject(
            "select count(distinct t.id) from tickets t join ticket_steps s on s.ticket_id=t.id"
                + where,
            Long.class,
            args.toArray());
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(normalizeSort(sort, "submittedAt,desc"))
            .build());
  }

  public Map<String, Object> department(long actor, int page, int size, String status, String q,
      String departmentIds, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    validateReportDepartments(actor, departmentIds, false);
    if (!hasPermission(actor, "TICKET_VIEW_DEPT"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    String like = q == null ? null : "%" + q + "%";
    String prefix =
        "with recursive managed(id) as (select id from departments where manager_user_id=? union"
            + " all select d.id from departments d join managed m on d.parent_id=m.id) ";
    String where =
        " where u.department_id in (select id from scope) and (?::text is null or t.status = any(string_to_array(?, ','))) and"
            + " (?::text is null or lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as"
            + " text) like ?)";
    Object[] args = {actor, departmentIds, departmentIds, status, status, q, like, like};
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            prefix + ", selected(id) as (select id from managed where (?::text is null or id=any(string_to_array(?, ',')::bigint[]))), scope(id) as (select id from selected union all select d.id from departments d join scope s on d.parent_id=s.id) "
                + "select t.id,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.submitter_id as \"submitterId\",u.full_name as"
                + " \"submitterName\",t.status,t.submitted_at as \"submittedAt\" from tickets t"
                + " join users u on u.id=t.submitter_id"
                + where
                + orderClause(sort, "submittedAt,desc", "t") + " limit ? offset ?",
            append(args, size, page * size));
    rows = frontendTicketRows(rows);
    Long total =
        jdbc.queryForObject(
            prefix + ", selected(id) as (select id from managed where (?::text is null or id=any(string_to_array(?, ',')::bigint[]))), scope(id) as (select id from selected union all select d.id from departments d join scope s on d.parent_id=s.id) select count(*) from tickets t join users u on u.id=t.submitter_id" + where,
            Long.class,
            args);
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(normalizeSort(sort, "submittedAt,desc"))
            .build());
  }

  private Object[] append(Object[] values, Object... tail) {
    Object[] result = Arrays.copyOf(values, values.length + tail.length);
    System.arraycopy(tail, 0, result, values.length, tail.length);
    return result;
  }

  public Map<String, Object> queue(long actor, int page, int size, Long formId) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!hasPermission(actor, "TICKET_PROCESS"))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    String where =
        " where s.status='PENDING' and s.assignee_user_id is null and"
            + " ws.assignment_strategy='QUEUE' and (?::bigint is null or t.form_id=?) and"
            + " ws.assignment_type='ROLE' and exists(select 1 from users u where u.id=?"
            + " and u.status='ACTIVE' and coalesce(nullif(ws.assignment_value->>'roleId','')::bigint,"
            + "nullif(ws.assignment_value #>> '{}','')::bigint) in (select ur.role_id from user_roles ur"
            + " where ur.user_id=u.id union select pr.role_id from position_roles pr where"
            + " pr.position_id=u.position_id))";
    Object[] args = {formId, formId, actor};
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select t.id,t.ticket_code as \"ticketCode\",t.form_id as \"formId\",s.id as"
                + " \"stepId\",ws.name as \"stepName\",t.submitted_at as \"submittedAt\" from"
                + " tickets t join ticket_steps s on s.ticket_id=t.id join workflow_steps ws on"
                + " ws.id=s.workflow_step_id"
                + where
                + " order by t.submitted_at nulls last,t.id limit ? offset ?",
            append(args, size, page * size));
    Long total =
        jdbc.queryForObject(
            "select count(*) from tickets t join ticket_steps s on s.ticket_id=t.id join"
                + " workflow_steps ws on ws.id=s.workflow_step_id"
                + where,
            Long.class,
            args);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("submittedAt,asc")
            .build());
  }

  @Transactional
  public Map<String, Object> claim(long ticketId, long actor) {
    if (!hasPermission(actor, "TICKET_PROCESS"))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select"
                + " s.id,s.assignee_user_id,ws.assignment_strategy,ws.assignment_type,ws.assignment_value"
                + " from ticket_steps s join workflow_steps ws on ws.id=s.workflow_step_id where"
                + " s.ticket_id=? and s.status='PENDING' order by s.step_order limit 1 for update"
                + " of s",
            ticketId);
    if (rows.isEmpty())
      throw error("MSG-32", "Không tìm thấy việc trong hàng đợi", HttpStatus.NOT_FOUND);
    Map<String, Object> step = rows.getFirst();
    if (step.get("assignee_user_id") != null
        || !"QUEUE".equals(step.get("assignment_strategy"))
        || !eligibleQueueCandidate(step, actor))
      throw error(
          "MSG-97", "Việc đã được nhận hoặc bạn không thuộc nhóm ứng viên", HttpStatus.CONFLICT);
    jdbc.update(
        "update ticket_steps set assignee_user_id=?,started_at=now() where id=? and"
            + " assignee_user_id is null",
        actor,
        step.get("id"));
    notifyUser(actor, "TICKET_ASSIGNED", "bạn đã nhận việc từ hàng đợi", ticketId);
    return detail(ticketId, actor, false);
  }

  @Transactional
  public Map<String, Object> release(long ticketId, long actor) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select s.id,s.action_at,ws.assignment_strategy from ticket_steps s join workflow_steps"
                + " ws on ws.id=s.workflow_step_id where s.ticket_id=? and s.assignee_user_id=? and"
                + " s.status='PENDING' order by s.step_order limit 1 for update of s",
            ticketId,
            actor);
    if (rows.isEmpty())
      throw error("MSG-30", "Bạn không giữ việc đang chờ này", HttpStatus.FORBIDDEN);
    Map<String, Object> step = rows.getFirst();
    if (!"QUEUE".equals(step.get("assignment_strategy")))
      throw error("MSG-34", "Chỉ có thể trả bước hàng đợi về nhóm", HttpStatus.CONFLICT);
    if (step.get("action_at") != null)
      throw error("MSG-96", "Không thể trả việc sau khi đã xử lý", HttpStatus.CONFLICT);
    jdbc.update(
        "update ticket_steps set assignee_user_id=null,started_at=null where id=?", step.get("id"));
    return detail(ticketId, actor, false);
  }

  private boolean eligibleQueueCandidate(Map<String, Object> step, long actor) {
    if (!"ROLE".equals(step.get("assignment_type"))) return false;
    Object raw = step.get("assignment_value");
    Object role = null;
    try {
      Object decoded = raw instanceof String s ? mapper.readValue(s, Object.class) : raw;
      if (decoded instanceof Map<?, ?> m) role = m.get("roleId");
      else role = decoded;
    } catch (Exception ignored) {
    }
    if (!(role instanceof Number n)) return false;
    Integer count =
        jdbc.queryForObject(
            "select count(*) from users u where u.id=? and u.status='ACTIVE' and ? in ("
                + "select ur.role_id from user_roles ur where ur.user_id=u.id union "
                + "select pr.role_id from position_roles pr where pr.position_id=u.position_id)",
            Integer.class,
            actor,
            n.longValue());
    return count != null && count > 0;
  }

  @Transactional
  public Map<String, Object> attach(
      long ticketId, long actor, String fieldKey, MultipartFile file) {
    Map<String, Object> ticket = owned(ticketId, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(ticket.get("status")))
      throw error("MSG-34", "Không thể đính kèm tệp ở trạng thái hiện tại", HttpStatus.CONFLICT);
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    if (file == null || file.isEmpty())
      throw error("MSG-84", "Tệp tải lên bị trống", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> fields =
        jdbc.queryForList(
            "select field_type,validation_rules from form_fields where form_id=? and field_key=?",
            ticket.get("form_id"),
            fieldKey);
    if (fields.isEmpty() || !"FILE".equals(fields.getFirst().get("field_type")))
      throw error(
          "MSG-84", "fieldKey không trỏ tới trường FILE của mẫu đơn", HttpStatus.BAD_REQUEST);
    String original = Objects.toString(file.getOriginalFilename(), "");
    String name = Paths.get(original.replace('\\', '/')).getFileName().toString();
    int dot = name.lastIndexOf('.');
    String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    Set<String> allowed = Set.of("pdf", "png", "jpg", "jpeg", "txt", "csv", "docx", "xlsx");
    if (!allowed.contains(extension) || !validFileSignature(extension, file))
      throw error(
          "MSG-84", "Định dạng hoặc nội dung tệp không được chấp nhận", HttpStatus.BAD_REQUEST);
    long maxBytes = 10L * 1024 * 1024;
    Object rules = fields.getFirst().get("validation_rules");
    Object decoded = rules instanceof String s ? mapper.readValue(s, Object.class) : rules;
    if (decoded instanceof Map<?, ?> m) {
      Object max = m.get("maxSizeMb");
      if (max instanceof Number n && n.longValue() > 0)
        maxBytes = Math.min(n.longValue() * 1024 * 1024, 100L * 1024 * 1024);
      Object exts = m.get("allowedExtensions");
      if (exts instanceof List<?> list) {
        Set<String> configured = new HashSet<>();
        list.forEach(
            x -> configured.add(x.toString().replaceFirst("^\\.", "").toLowerCase(Locale.ROOT)));
        if (!configured.isEmpty() && !configured.contains(extension))
          throw error("MSG-84", "Đuôi tệp không nằm trong cấu hình trường", HttpStatus.BAD_REQUEST);
      }
    }
    if (file.getSize() > maxBytes)
      throw error(
          "MSG-84",
          "Tệp vượt dung lượng tối đa " + (maxBytes / 1024 / 1024) + " MiB",
          HttpStatus.BAD_REQUEST);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    if (tenant == null) throw error("MSG-16", "Thiếu ngữ cảnh tenant", HttpStatus.UNAUTHORIZED);
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path folder = base.resolve(tenant).normalize();
    if (!folder.startsWith(base))
      throw error("MSG-58", "Đường dẫn lưu tệp không hợp lệ", HttpStatus.BAD_REQUEST);
    String stored = UUID.randomUUID() + "." + extension;
    Path target = folder.resolve(stored);
    try {
      Files.createDirectories(folder);
      Files.write(target, file.getBytes(), StandardOpenOption.CREATE_NEW);
      Long id =
          jdbc.queryForObject(
              "insert into ticket_attachments(ticket_id,file_name,file_path,uploaded_by,file_size,field_key)"
                  + " values(?,?,?,?,?,?) returning id",
              Long.class,
              ticketId,
              name,
              tenant + "/" + stored,
              actor,
              file.getSize(),
              fieldKey);
      return Map.of(
          "id",
          Objects.requireNonNull(id),
          "fileName",
          name,
          "fileSize",
          file.getSize(),
          "fieldKey",
          fieldKey);
    } catch (IOException ex) {
      throw error("MSG-58", "Không thể lưu tệp đính kèm", HttpStatus.INTERNAL_SERVER_ERROR);
    } catch (RuntimeException ex) {
      try {
        Files.deleteIfExists(target);
      } catch (IOException ignored) {
      }
      throw ex;
    }
  }

  public byte[] attachment(long ticketId, long attachmentId, long actor) {
    get(ticketId, actor);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select file_path from ticket_attachments where id=? and ticket_id=?",
            attachmentId,
            ticketId);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(row.get("file_path"), "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      return Files.readAllBytes(file);
    } catch (IOException ex) {
      throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    }
  }

  @Transactional
  public void deleteAttachment(long ticketId, long attachmentId, long actor) {
    Map<String, Object> t = owned(ticketId, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(t.get("status")))
      throw error("MSG-34", "Không thể gỡ tệp ở trạng thái hiện tại", HttpStatus.CONFLICT);
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select file_path from ticket_attachments where id=? and ticket_id=?",
            attachmentId,
            ticketId);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(row.get("file_path"), "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      Files.deleteIfExists(file);
    } catch (IOException ex) {
      throw error("MSG-58", "Không thể gỡ tệp", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    jdbc.update(
        "delete from ticket_attachments where id=? and ticket_id=?", attachmentId, ticketId);
  }

  private boolean validFileSignature(String extension, MultipartFile file) {
    try {
      byte[] b = file.getBytes();
      if (extension.equals("pdf"))
        return b.length >= 5
            && new String(b, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-");
      if (extension.equals("png"))
        return b.length >= 8 && (b[0] & 255) == 137 && b[1] == 80 && b[2] == 78 && b[3] == 71;
      if (extension.equals("jpg") || extension.equals("jpeg"))
        return b.length >= 3 && (b[0] & 255) == 255 && (b[1] & 255) == 216 && (b[2] & 255) == 255;
      if (extension.equals("docx") || extension.equals("xlsx"))
        return b.length >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
      if (extension.equals("txt") || extension.equals("csv")) {
        for (byte x : b) if (x == 0) return false;
        return true;
      }
      return false;
    } catch (IOException e) {
      return false;
    }
  }

  public List<Map<String, Object>> forwardCandidates(
      long ticketId, long actor, String mode, String q) {
    if (!hasPermission(actor, "TICKET_FORWARD"))
      throw error("MSG-30", "Thiếu quyền TICKET_FORWARD", HttpStatus.FORBIDDEN);
    assertCurrentAssignee(ticketId, actor);
    if (!Set.of("ANY", "ESCALATE").contains(mode))
      throw error("MSG-58", "mode chỉ nhận ANY hoặc ESCALATE", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q + "%";
    String superior = "exists(select 1 from managers m where m.id=u.id)";
    String hierarchy =
        "ESCALATE".equals(mode)
            ? superior
            : "(" + superior + " or (caller.rank_level is not null and p.rank_level is not null and"
                + " p.rank_level<=caller.rank_level))";
    return jdbc.queryForList(
        "with recursive managers(id) as (select manager_id from users where id=? and manager_id is"
            + " not null union select u.manager_id from users u join managers m on u.id=m.id where"
            + " u.manager_id is not null), caller as (select p.rank_level from users u left join"
            + " positions p on p.id=u.position_id where u.id=?) select u.id as \"id\",u.full_name as"
            + " \"fullName\",u.avatar_url as \"avatarUrl\",d.name as \"departmentName\",p.name as"
            + " \"positionName\",(select count(*) from ticket_steps s where s.assignee_user_id=u.id"
            + " and s.status='PENDING') as \"openStepCount\" from users u left join positions p on"
            + " p.id=u.position_id left join departments d on d.id=u.department_id cross join caller"
            + " where u.status='ACTIVE' and u.id<>? and "
            + hierarchy
            + " and (?::text is null or lower(u.full_name) like lower(?) or lower(u.username) like"
            + " lower(?)) and not exists(select 1 from ticket_steps s where s.ticket_id=? and"
            + " s.assignee_user_id=u.id and s.action_at is not null) order by p.rank_level nulls"
            + " last,u.full_name limit 100",
        actor,
        actor,
        actor,
        q,
        like,
        like,
        ticketId);
  }

  @Transactional
  public Map<String, Object> forward(long ticketId, long actor, Map<String, Object> request) {
    if (!hasPermission(actor, "TICKET_FORWARD"))
      throw error("MSG-30", "Thiếu quyền TICKET_FORWARD", HttpStatus.FORBIDDEN);
    Map<String, Object> ticket =
        one("select id,status,current_version from tickets where id=? for update", ticketId);
    if (!"PENDING".equals(ticket.get("status")))
      throw error("MSG-34", "Đơn không còn chờ xử lý", HttpStatus.CONFLICT);
    if (request.get("version") instanceof Number v
        && v.intValue() != ((Number) ticket.get("current_version")).intValue())
      throw error("MSG-96", "Đơn đã được cập nhật bởi người khác", HttpStatus.CONFLICT);
    long target = num(request.get("toUserId"), "toUserId");
    String mode = Objects.toString(request.get("mode"), "ANY"),
        reason = Objects.toString(request.get("reason"), "").trim();
    if (reason.length() < 5 || reason.length() > 2000)
      throw error("MSG-58", "Lý do phải dài từ 5 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
    if (!forwardCandidates(ticketId, actor, mode, null).stream()
        .anyMatch(c -> ((Number) c.get("id")).longValue() == target))
      throw error(
          "MSG-99", "Người nhận không đủ điều kiện chuyển tiếp", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> current =
        jdbc.queryForList(
            "select id,step_order from ticket_steps where ticket_id=? and status='PENDING' order by"
                + " step_order limit 1 for update",
            ticketId);
    if (current.isEmpty())
      throw error("MSG-96", "Bước hiện tại đã được xử lý", HttpStatus.CONFLICT);
    long step = ((Number) current.getFirst().get("id")).longValue();
    int order = ((Number) current.getFirst().get("step_order")).intValue();
    Integer count =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=?", Integer.class, ticketId);
    if (count != null && count >= 7)
      throw error("MSG-90", "Quy trình đã đạt giới hạn 7 bước", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update(
        "update ticket_steps set step_order=step_order+1 where ticket_id=? and step_order>?",
        ticketId,
        order);
    jdbc.update(
        "update ticket_steps set status='FORWARDED',comment=?,action_at=now(),completed_at=now()"
            + " where id=?",
        reason,
        step);
    List<Map<String, Object>> currentStep =
        jdbc.queryForList("select step_name,step_type from ticket_steps where id=?", step);
    String forwardName =
        currentStep.isEmpty() ? "Chuyển tiếp" : Objects.toString(currentStep.getFirst().get("step_name"), "Chuyển tiếp");
    jdbc.update(
        "insert into"
            + " ticket_steps(ticket_id,workflow_step_id,assignee_user_id,status,comment,step_order,started_at,step_name,step_type,assigned_by_rule,created_from)"
            + " values(?,null,?,'PENDING',?,?,now(),?,?,'MANUAL','MANUAL_FORWARD')",
        ticketId,
        target,
        reason,
        order + 1,
        forwardName,
        currentStep.isEmpty() ? "APPROVAL" : currentStep.getFirst().get("step_type"));
    jdbc.update(
        "update tickets set current_version=current_version+1,updated_at=now() where id=?",
        ticketId);
    logEvent(ticketId, step, forwardName, "FORWARD", actor, null, target, "PENDING", reason, "PENDING", forwardName);
    notifyUser(target, "TICKET_ASSIGNED", "bước chuyển tiếp được giao cho bạn", ticketId);
    Map<String, Object> result = detail(ticketId, actor, false);
    auditTicket(actor, "TICKET_FORWARD", ticketId, Map.of("toUserId", target, "reason", reason));
    return result;
  }

  private void assertCurrentAssignee(long ticketId, long actor) {
    List<Long> assignees =
        jdbc.query(
            "select assignee_user_id from ticket_steps where ticket_id=? and status='PENDING' order"
                + " by step_order limit 1",
            (rs, n) -> {
              long id = rs.getLong(1);
              return rs.wasNull() ? null : id;
            },
            ticketId);
    if (assignees.isEmpty())
      throw error("MSG-32", "Không tìm thấy bước hiện tại", HttpStatus.NOT_FOUND);
    if (assignees.getFirst() == null || assignees.getFirst() != actor)
      throw error("MSG-30", "Bạn không phải người đang giữ bước", HttpStatus.FORBIDDEN);
  }

  public List<Map<String, Object>> reassignCandidates(long ticketId, long actor, String q) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select s.assignee_user_id from ticket_steps s where s.ticket_id=? and"
                + " s.status='PENDING' order by s.step_order limit 1",
            ticketId);
    if (rows.isEmpty())
      throw error("MSG-32", "Không tìm thấy bước đang xử lý", HttpStatus.NOT_FOUND);
    Object holder = rows.getFirst().get("assignee_user_id");
    if (!(holder instanceof Number))
      throw error("MSG-34", "Bước chưa được giao cho người xử lý", HttpStatus.CONFLICT);
    String like = q == null ? null : "%" + q + "%";
    boolean admin = isSystemRoleHolder(actor);
    String scope = admin ? "true" : "u.department_id in(select id from managed)";
    return jdbc.queryForList(
        "with recursive managed(id) as (select id from departments where manager_user_id=? union"
            + " all select d.id from departments d join managed m on d.parent_id=m.id) select u.id"
            + " as \"id\",u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\",d.name as"
            + " \"departmentName\",p.name as \"positionName\",(select count(*) from ticket_steps"
            + " open_s where open_s.assignee_user_id=u.id and open_s.status='PENDING') as"
            + " \"openStepCount\" from users u left join positions p on p.id=u.position_id"
            + " left join departments d on d.id=u.department_id where"
            + " u.status='ACTIVE' and u.id<>? and " + scope
            + " and exists(select 1 from role_permissions rp where"
            + " rp.permission_code='TICKET_APPROVE' and (rp.role_id in (select role_id from"
            + " user_roles ur where ur.user_id=u.id) or rp.role_id in (select pr.role_id from"
            + " position_roles pr where pr.position_id=u.position_id)))"
            + " and (?::text is null or lower(u.full_name) like lower(?) or lower(u.username) like"
            + " lower(?)) order by \"openStepCount\",u.full_name limit 100",
        actor,
        ((Number) holder).longValue(),
        q,
        like,
        like);
  }

  @Transactional
  public Map<String, Object> reassign(long ticketId, long actor, Map<String, Object> request) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    long to = num(request.get("toUserId"), "toUserId");
    List<Map<String, Object>> current =
        jdbc.queryForList(
            "select s.id,s.assignee_user_id,t.status from ticket_steps s join tickets t on"
                + " t.id=s.ticket_id where s.ticket_id=? and s.status='PENDING' order by"
                + " s.step_order limit 1 for update of s",
            ticketId);
    if (current.isEmpty() || !"PENDING".equals(current.getFirst().get("status")))
      throw error("MSG-34", "Đơn không có bước đang chờ phân công", HttpStatus.CONFLICT);
    List<Map<String, Object>> candidates = reassignCandidates(ticketId, actor, null);
    if (candidates.stream().noneMatch(c -> ((Number) c.get("id")).longValue() == to))
      throw error(
          "MSG-100", "Người nhận không đủ điều kiện ghi đè", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update(
        "update ticket_steps set assignee_user_id=?,started_at=now() where id=?",
        to,
        current.getFirst().get("id"));
    jdbc.update(
        "update tickets set current_version=current_version+1,updated_at=now() where id=?",
        ticketId);
    if (current.getFirst().get("assignee_user_id") instanceof Number old)
      notifyUser(
          old.longValue(), "REQUEST_DECIDED", "bước xử lý đã được chuyển cho người khác", ticketId);
    String reason = Objects.toString(request.get("reason"), "Ghi đè người xử lý");
    logEvent(ticketId, ((Number) current.getFirst().get("id")).longValue(), null, "REASSIGN", actor, null, to, "PENDING", reason, "PENDING", null);
    notifyUser(to, "TICKET_ASSIGNED", "bước xử lý được giao cho bạn", ticketId);
    Map<String, Object> result = detail(ticketId, actor, false);
    auditTicket(actor, "TICKET_REASSIGN", ticketId, Map.of("toUserId", to, "reason", reason));
    return result;
  }

  private long num(Object value, String field) {
    if (value instanceof Number n) return n.longValue();
    throw error("MSG-58", field + " bắt buộc là số", HttpStatus.BAD_REQUEST);
  }

  public Map<String, Object> reportDashboard(long actor) {
    return reportDashboard(actor, null);
  }

  public Map<String, Object> reportDashboard(long actor, Long selectedDepartmentId) {
    boolean canViewOwn = hasPermission(actor, "TICKET_VIEW_OWN");
    String currentStep = "join lateral (select x.* from ticket_steps x where x.ticket_id=t.id and x.status='PENDING' order by x.step_order,x.id limit 1) ts on true";
    Long pending = jdbc.queryForObject("select count(*) from tickets t " + currentStep + " where t.status='PENDING' and ts.assignee_user_id=?", Long.class, actor);
    Long overdueCount = jdbc.queryForObject("select count(*) from tickets t " + currentStep + " where t.status='PENDING' and ts.assignee_user_id=? and ts.due_date<now()", Long.class, actor);
    List<Map<String, Object>> mineItems = jdbc.queryForList(
        "select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\",coalesce(f.name,'') as \"formName\",coalesce(u.full_name,'') as \"creatorName\",coalesce(ts.step_name,ws.name,'') as \"stepName\",ts.due_date as \"dueDate\",case when ts.due_date<now() then 'OVERDUE' when ts.due_date<now()+interval '24 hours' then 'NEAR' else null end as deadline from tickets t " + currentStep + " left join form_templates f on f.id=t.form_id left join users u on u.id=t.submitter_id left join workflow_steps ws on ws.id=ts.workflow_step_id where t.status='PENDING' and ts.assignee_user_id=? order by (ts.due_date<now()) desc,ts.due_date asc nulls last,t.created_at limit 5", actor);
    Map<String, Object> mine = new LinkedHashMap<>();
    mine.put("pendingCount", pending == null ? 0 : pending);
    mine.put("overdueCount", overdueCount == null ? 0 : overdueCount);
    mine.put("items", mineItems);

    Map<String, Object> dashboard = new LinkedHashMap<>();
    dashboard.put("mine", mine);
    if (canViewOwn) {
      Long running = jdbc.queryForObject(
          "select count(*) from tickets where submitter_id=? and status in ('PENDING','REVISION_REQUESTED')",
          Long.class, actor);
      Long revisions = jdbc.queryForObject(
          "select count(*) from tickets where submitter_id=? and status='REVISION_REQUESTED'",
          Long.class, actor);
      Long submitted = jdbc.queryForObject(
          "select count(*) from tickets where submitter_id=? and status<>'DRAFT'", Long.class, actor);
      List<Map<String, Object>> recent = jdbc.queryForList(
          "select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\","
              + "coalesce(f.name,'') as \"formName\",t.status,coalesce(t.submitted_at,t.created_at) as \"submittedAt\","
              + "greatest(0,3-coalesce(t.revision_count,0)) as \"revisionsLeft\","
              + "(select ws.name from ticket_steps ts left join workflow_steps ws on ws.id=ts.workflow_step_id "
              + "where ts.ticket_id=t.id and ts.status='PENDING' order by ts.step_order limit 1) as \"stepName\" "
              + "from tickets t left join form_templates f on f.id=t.form_id "
              + "where t.submitter_id=? and t.status<>'DRAFT' order by coalesce(t.submitted_at,t.created_at) desc limit 5",
          actor);
      Map<String, Object> myTickets = new LinkedHashMap<>();
      myTickets.put("runningCount", running == null ? 0 : running);
      myTickets.put("revisionCount", revisions == null ? 0 : revisions);
      myTickets.put("submittedTotal", submitted == null ? 0 : submitted);
      myTickets.put("items", recent);
      dashboard.put("myTickets", myTickets);
    }
    if (hasPermission(actor, "TICKET_VIEW_DEPT")) {
      Map<String,Object> block = dashboardDepartment(actor, selectedDepartmentId);
      if (block != null) dashboard.put("department", block);
    } else if (selectedDepartmentId != null) throw error("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    if (hasPermission(actor, "TICKET_VIEW_ALL")) dashboard.put("tenant", dashboardTenant());
    if (hasRole(actor, "TENANT_ADMIN")) {
      dashboard.put("configWarnings", dashboardConfigWarnings(actor));
    }
    if (hasPermission(actor, "REPORT_VIEW") && reportModuleEnabled()) dashboard.put("reportLinks", true);
    return dashboard;
  }

  private Map<String,Object> dashboardDepartment(long actor, Long selected) {
    List<Map<String,Object>> managed = jdbc.queryForList("select id,name from departments where manager_user_id=? order by sort_order,id", actor);
    if (managed.isEmpty()) {
      if (selected != null) throw error("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
      return null;
    }
    long selectedId = selected == null ? ((Number) managed.getFirst().get("id")).longValue() : selected;
    Boolean allowed = jdbc.queryForObject("with recursive managed(id) as (select id from departments where manager_user_id=? union all select d.id from departments d join managed m on d.parent_id=m.id) select exists(select 1 from managed where id=?)", Boolean.class, actor, selectedId);
    if (!Boolean.TRUE.equals(allowed)) throw error("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
    List<Map<String,Object>> departments = new ArrayList<>();
    for (Map<String,Object> root : managed) {
      long id = ((Number)root.get("id")).longValue();
      Long members = jdbc.queryForObject("with recursive tree(id) as (select ?::bigint union all select d.id from departments d join tree t on d.parent_id=t.id) select count(*) from users u where u.department_id in(select id from tree) and u.status not in ('ANONYMIZED','INACTIVE')", Long.class, id);
      departments.add(Map.of("id", id, "name", root.get("name"), "memberCount", members == null ? 0 : members));
    }
    String tree = "with recursive tree(id) as (select ?::bigint union all select d.id from departments d join tree x on d.parent_id=x.id) ";
    Long running = jdbc.queryForObject(tree + "select count(*) from tickets t join users u on u.id=t.submitter_id where u.department_id in(select id from tree) and t.status in ('PENDING','REVISION_REQUESTED')", Long.class, selectedId);
    Long overdue = jdbc.queryForObject(tree + "select count(distinct t.id) from tickets t join users u on u.id=t.submitter_id join lateral(select s.due_date from ticket_steps s where s.ticket_id=t.id and s.status='PENDING' order by s.step_order,s.id limit 1) s on true where u.department_id in(select id from tree) and t.status='PENDING' and s.due_date<now()", Long.class, selectedId);
    Long completed = jdbc.queryForObject(tree + "select count(*) from tickets t join users u on u.id=t.submitter_id where u.department_id in(select id from tree) and t.completed_at>=date_trunc('month',current_date) and t.completed_at<date_trunc('month',current_date)+interval '1 month'", Long.class, selectedId);
    List<Map<String,Object>> overdueTickets = jdbc.queryForList(tree + "select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\",a.full_name as \"assigneeName\",s.due_date as \"dueDate\" from tickets t join users u on u.id=t.submitter_id join lateral(select x.* from ticket_steps x where x.ticket_id=t.id and x.status='PENDING' order by x.step_order,x.id limit 1) s on true left join users a on a.id=s.assignee_user_id where u.department_id in(select id from tree) and t.status='PENDING' and s.due_date<now() order by s.due_date asc limit 5", selectedId);
    Map<String,Object> result = new LinkedHashMap<>(); result.put("departments", departments); result.put("selectedId", selectedId); result.put("runningCount", running == null ? 0 : running); result.put("overdueCount", overdue == null ? 0 : overdue); result.put("completedThisMonth", completed == null ? 0 : completed); result.put("overdueTickets", overdueTickets); return result;
  }

  private Map<String,Object> dashboardTenant() {
    Map<String,Object> quota = ticketQuota();
    Map<String,Object> result = new LinkedHashMap<>();
    Long users = jdbc.queryForObject("select count(*) from users where status not in ('ANONYMIZED','INACTIVE')", Long.class);
    // Package limits live in the master registry; the user count comes from the tenant database.
    Object userLimit = masterJdbc.queryForObject("select coalesce((select p.max_users from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1),(select p.max_users from public.service_packages p where p.id=t.package_id)) from public.tenants t where t.code=?", Object.class, com.doan.sflow.tenancy.TenantContext.current());
    Map<String,Object> userMetric = new LinkedHashMap<>(); userMetric.put("used", users == null ? 0 : users); userMetric.put("limit", userLimit); result.put("users", userMetric);
    result.put("departmentCount", jdbc.queryForObject("select count(*) from departments", Long.class));
    Map<String,Object> ticketMetric = new LinkedHashMap<>(); ticketMetric.put("used", quota.get("used")); ticketMetric.put("limit", quota.get("limit")); result.put("ticketsThisMonth", ticketMetric);
    result.put("publishedForms", jdbc.queryForObject("select count(*) from form_templates where status='PUBLISHED'", Long.class));
    return result;
  }

  private Map<String,Object> dashboardConfigWarnings(long actor) {
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("unresolvedTickets", jdbc.queryForList("select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\",coalesce(s.step_name,w.name,'') as \"stepName\" from ticket_steps s join tickets t on t.id=s.ticket_id left join workflow_steps w on w.id=s.workflow_step_id where t.status='PENDING' and s.status='PENDING' and s.assignee_user_id=? and s.created_from='ADMIN_FALLBACK' order by t.created_at limit 100", actor));
    result.put("workflowsMissingRule", jdbc.queryForList("select distinct w.id as \"workflowId\",w.name as \"workflowName\" from workflows w join workflow_steps s on s.workflow_id=w.id where w.status='PUBLISHED' and s.step_type='APPROVAL' and s.assignment_type in ('ROLE','DEPARTMENT_HEAD','DIRECT_MANAGER','SUBMITTER_DEPT_HEAD') and s.assignment_strategy is null order by w.name"));
    Map<String,Object> quota = ticketQuota(); Object limit = quota.get("limit"); long used = ((Number)quota.get("used")).longValue();
    List<Map<String,Object>> exceeded = limit instanceof Number n && used > n.longValue() ? List.of(Map.of("key","maxTicketsPerMonth","used",used,"limit",n.longValue())) : List.of();
    result.put("quotaExceeded", exceeded);
    result.put("setup", List.of(
        Map.of("key","levels","done",count("select count(*) from org_levels") > 1),
        Map.of("key","departments","done",count("select count(*) from departments") > 1),
        Map.of("key","positions","done",count("select count(*) from positions") > 0),
        Map.of("key","forms","done",count("select count(*) from form_templates where status='PUBLISHED'") > 0),
        Map.of("key","workflows","done",count("select count(*) from workflows where status='PUBLISHED'") > 0),
        Map.of("key","users","done",count("select count(*) from users where status not in ('ANONYMIZED','INACTIVE')") > 1)));
    return result;
  }

  private long count(String sql) { Long value = jdbc.queryForObject(sql, Long.class); return value == null ? 0 : value; }

  private boolean reportModuleEnabled() {
    Boolean enabled = masterJdbc.queryForObject("select coalesce((select (p.features_json::jsonb->>'report')::boolean from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1),(select coalesce((p.features_json::jsonb->>'report')::boolean,false) from public.service_packages p where p.id=t.package_id),false) from public.tenants t where t.code=?", Boolean.class, com.doan.sflow.tenancy.TenantContext.current());
    return Boolean.TRUE.equals(enabled);
  }

  public Map<String, Object> reportTickets(long actor, Map<String, String> filters) {
    return reportTickets(actor, filters, true);
  }

  private Map<String, Object> reportTickets(
      long actor, Map<String, String> filters, boolean requireView) {
    requireReportScope(actor, requireView);
    if (!reportModuleEnabled()) throw error("MSG-30", "Gói dịch vụ chưa bật mô-đun báo cáo", HttpStatus.FORBIDDEN);
    validateReportDates(filters);
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL");
    String departmentIds = filters.get("departmentId");
    validateReportDepartments(actor, departmentIds, all);
    String cte = reportCte(actor, departmentIds, all);
    String from = filters.get("from"), to = filters.get("to");
    String where = reportTicketWhere(actor, filters, all);
    Object[] args = reportTicketArgs(actor, filters, departmentIds, all);
    String base = " from tickets t join users u on u.id=t.submitter_id left join departments d on d.id=u.department_id left join form_templates f on f.id=t.form_id left join form_categories c on c.id=f.category_id";
    Map<String, Object> byStatus = new LinkedHashMap<>();
    for (String s : List.of("PENDING", "REVISION_REQUESTED", "APPROVED", "REJECTED", "CANCELLED", "RECALLED")) byStatus.put(s, 0L);
    for (Map<String,Object> row : jdbc.queryForList(cte + " select t.status,count(*) as count" + base + where + " group by t.status", args)) {
      if (byStatus.containsKey(row.get("status"))) byStatus.put((String) row.get("status"), row.get("count"));
    }
    List<Map<String, Object>> byDepartment = jdbc.queryForList(cte + " select d.id,d.name,count(*) as count" + base + where + " group by d.id,d.name order by count desc,d.name", args);
    List<Map<String, Object>> byCategory = jdbc.queryForList(cte + " select c.id,c.name,count(*) as count" + base + where + " group by c.id,c.name order by count desc,c.name", args);
    List<Map<String, Object>> formRows = jdbc.queryForList(cte + " select f.form_code as \"formCode\",f.name as \"formName\",f.id as \"formId\",c.name as \"categoryName\",count(*) as total,count(*) filter(where t.status='APPROVED') as approved,count(*) filter(where t.status in ('PENDING','REVISION_REQUESTED')) as running,count(*) filter(where t.status='REJECTED') as rejected,round(100.0*count(*) filter(where t.status='REJECTED')/nullif(count(*) filter(where t.status in ('APPROVED','REJECTED')),0),1) as \"rejectRate\",round((avg(extract(epoch from (t.completed_at-t.submitted_at))/3600) filter(where t.completed_at is not null))::numeric,1) as \"avgHours\"" + base + where + " group by f.form_code,f.name,f.id,c.name order by total desc,f.name", args);
    Long total = jdbc.queryForObject(cte + " select count(*)" + base + where, Long.class, args);
    List<Map<String,Object>> categories = jdbc.queryForList("select id,name from form_categories order by sort_order,name");
    List<Map<String,Object>> forms = jdbc.queryForList("select form_code as \"formCode\",name as \"formName\",id as \"formId\",category_id as \"categoryId\" from form_templates where status='PUBLISHED' order by name");
    return Map.of("scope", all ? "ALL" : "DEPARTMENT", "total", total == null ? 0 : total,
        "byStatus", byStatus, "byDepartment", byDepartment, "byCategory", byCategory,
        "byForm", formRows, "options", Map.of("categories", categories, "forms", forms));
  }

  private void validateReportDates(Map<String, String> filters) {
    try {
      java.time.LocalDate from = java.time.LocalDate.parse(filters.get("from"));
      java.time.LocalDate to = java.time.LocalDate.parse(filters.get("to"));
      if (to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 366)
        throw new IllegalArgumentException();
    } catch (Exception ex) {
      throw error("MSG-58", "Khoảng ngày báo cáo không hợp lệ (tối đa 12 tháng)", HttpStatus.BAD_REQUEST);
    }
  }

  private void validateReportDepartments(long actor, String ids, boolean all) {
    if (ids == null || ids.isBlank()) return;
    List<Long> parsed;
    try { parsed = Arrays.stream(ids.split(",")).map(String::trim).filter(s -> !s.isEmpty()).map(Long::valueOf).distinct().toList(); }
    catch (Exception ex) { throw error("MSG-58", "departmentId không hợp lệ", HttpStatus.BAD_REQUEST); }
    if (parsed.isEmpty()) return;
    String sql = "with recursive managed(id) as (select id from departments where manager_user_id=? union all select d.id from departments d join managed m on d.parent_id=m.id) select count(distinct d.id) from departments d where d.id=any(string_to_array(?, ',')::bigint[]) and (? or d.id in (select id from managed))";
    Long found = jdbc.queryForObject(sql, Long.class, actor, parsed.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")), all);
    if (found == null || found != parsed.size()) throw error("MSG-30", "Không được xem một hoặc nhiều đơn vị đã chọn", HttpStatus.FORBIDDEN);
  }

  private void validateSingleLong(String value, String field) {
    try { Long.parseLong(value); }
    catch (Exception ex) { throw error("MSG-58", field + " không hợp lệ", HttpStatus.BAD_REQUEST); }
  }

  private String reportCte(long actor, String departmentIds, boolean all) {
    return "with recursive managed(id) as (select id from departments where manager_user_id=?"
        + " union all select d.id from departments d join managed m on d.parent_id=m.id), selected(id) as (select id from departments where (?::text is null or id=any(string_to_array(?, ',')::bigint[])) and ("
        + all + " or id in (select id from managed))), dept_scope(id) as (select id from selected union all select d.id from departments d join dept_scope s on d.parent_id=s.id) ";
  }

  private String reportTicketWhere(long actor, Map<String, String> f, boolean all) {
    String scope = all ? "true" : "u.department_id in (select id from managed)";
    return " where " + scope + " and t.status<>'DRAFT' and (?::text is null or u.department_id in (select id from dept_scope))"
        + " and (?::text is null or t.status=any(string_to_array(?, ',')))"
        + " and (?::date is null or t.submitted_at::date>=?::date) and (?::date is null or t.submitted_at::date<=?::date)"
        + " and (?::text is null or f.category_id=any(string_to_array(?, ',')::bigint[]))"
        + " and (?::text is null or f.form_code=any(string_to_array(?, ',')))";
  }

  private Object[] reportTicketArgs(long actor, Map<String, String> f, String departmentIds, boolean all) {
    return new Object[] {actor, departmentIds, departmentIds, departmentIds, f.get("status"), f.get("status"),
        f.get("from"), f.get("from"), f.get("to"), f.get("to"), f.get("categoryId"),
        f.get("categoryId"), f.get("formCode"), f.get("formCode")};
  }

  private void requireReportScope(long actor, boolean requireView) {
    if (requireView && !hasPermission(actor, "REPORT_VIEW"))
      throw error("MSG-30", "Thiếu quyền REPORT_VIEW", HttpStatus.FORBIDDEN);
    if (!hasPermission(actor, "REPORT_EXPORT") && !requireView)
      throw error("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    if (!hasPermission(actor, "TICKET_VIEW_ALL") && !hasPermission(actor, "TICKET_VIEW_DEPT"))
      throw error("MSG-30", "Cần quyền xem toàn bộ đơn hoặc đơn vị", HttpStatus.FORBIDDEN);
  }

  public byte[] exportTicketReport(long actor, Map<String, String> filters) {
    Map<String, Object> report = reportTickets(actor, filters, false);
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL"); String departmentIds = filters.get("departmentId");
    validateReportDepartments(actor, departmentIds, all);
    String cte = reportCte(actor, departmentIds, all), where = reportTicketWhere(actor, filters, all);
    Object[] args = reportTicketArgs(actor, filters, departmentIds, all);
    String base = " from tickets t join users u on u.id=t.submitter_id left join departments d on d.id=u.department_id left join form_templates f on f.id=t.form_id left join form_categories c on c.id=f.category_id";
    List<Map<String, Object>> rows = jdbc.queryForList(cte + " select t.id,t.ticket_code as \"ticketCode\",t.status,t.form_id as \"formId\",f.name as \"formName\",u.full_name as \"submitterName\",d.name as \"departmentName\",t.submitted_at as \"submittedAt\"" + base + where + " order by t.submitted_at desc nulls last,t.id desc", args);
    Map<String, Long> statusCounts = (Map<String, Long>) report.get("byStatus");
    List<Map<String,Object>> statusRows = statusCounts.entrySet().stream().map(e -> Map.<String,Object>of("status",e.getKey(),"count",e.getValue())).toList();
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put("Tổng hợp", List.of(List.of("scope", "total"), List.of(report.get("scope"), report.get("total"))));
    sheets.put("Theo trạng thái", table(statusRows, "status:Trạng thái", "count:Số lượng"));
    sheets.put("Theo đơn vị", table((List<Map<String,Object>>) report.get("byDepartment"), "id:Mã", "name:Đơn vị", "count:Số lượng"));
    sheets.put("Theo lĩnh vực", table((List<Map<String,Object>>) report.get("byCategory"), "id:Mã", "name:Lĩnh vực", "count:Số lượng"));
    sheets.put("Theo mẫu đơn", table((List<Map<String,Object>>) report.get("byForm"), "formCode:Mã mẫu đơn", "formName:Tên mẫu đơn", "categoryName:Lĩnh vực", "total:Tổng", "approved:Duyệt", "running:Đang chạy", "rejected:Trả lại", "rejectRate:Tỉ lệ trả lại", "avgHours:Giờ xử lý TB"));
    sheets.put(
        "Đơn",
        table(
            rows,
            "id:Mã",
            "ticketCode:Mã đơn",
            "status:Trạng thái",
            "formId:Mã mẫu đơn",
            "formName:Tên mẫu đơn",
            "submitterName:Người gửi",
            "departmentName:Đơn vị",
            "submittedAt:Ngày gửi"));
    return XlsxWorkbookWriter.write(sheets);
  }

  @SuppressWarnings("unchecked")
  private List<List<?>> table(Map<String, Object> report, String key, String... columns) {
    return table((List<Map<String, Object>>) report.get(key), columns);
  }

  private List<List<?>> table(List<Map<String, Object>> rows, String... columns) {
    List<List<?>> result = new ArrayList<>();
    result.add(Arrays.asList(columns));
    for (Map<String, Object> row : rows) {
      List<Object> values = new ArrayList<>();
      for (String col : columns) values.add(row.get(col));
      result.add(values);
    }
    return result;
  }

  private Map<String, Object> lockOne(String sql, Object... args) {
    List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy đề nghị", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  public List<Map<String, Object>> formCatalog(long actor, String query, Long categoryId) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    String like = query == null || query.isBlank() ? null : "%" + query.trim() + "%";
    List<Map<String, Object>> forms = jdbc.queryForList(
        "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.description,f.category_id as \"categoryId\",fc.name as \"categoryName\",f.current_version as version,(select count(*) from form_fields ff where ff.form_id=f.id) as \"fieldCount\",greatest(1,ceil((select coalesce(sum(case ff.field_type when 'TEXT' then 0.3 when 'TEXTAREA' then 1.0 when 'NUMBER' then 0.2 when 'DATE' then 0.3 when 'SELECT' then 0.2 when 'CHECKBOX' then 0.2 when 'FILE' then 1.0 else 0 end),0) from form_fields ff where ff.form_id=f.id)))::integer as \"estimatedMinutes\",(select count(*) from tickets t where t.form_id=f.id and t.submitter_id=? and t.status<>'DRAFT') as \"myTicketCount\" from form_templates f left join form_categories fc on fc.id=f.category_id where f.status='PUBLISHED' and exists(select 1 from workflows w where w.form_id=f.id and w.status='PUBLISHED') and (?::text is null or f.name ilike ? or f.description ilike ?) and (?::bigint is null or f.category_id=?) order by f.name,f.id",
        actor, like, like, like, categoryId, categoryId);
    Map<Object, Map<String, Object>> groups = new LinkedHashMap<>();
    for (Map<String, Object> form : forms) {
      Object id = form.remove("categoryId"), name = form.remove("categoryName");
      Map<String, Object> category = null;
      if (id != null) { category = new LinkedHashMap<>(); category.put("id", id); category.put("categoryName", name); category.put("icon", null); }
      final Map<String, Object> categoryValue = category;
      String key = Objects.toString(id, "uncategorized");
      Map<String, Object> group = groups.computeIfAbsent(key, ignored -> {
        Map<String, Object> value = new LinkedHashMap<>(); value.put("category", categoryValue); value.put("forms", new ArrayList<Map<String, Object>>()); return value;
      });
      ((List<Map<String, Object>>) group.get("forms")).add(form);
    }
    return new ArrayList<>(groups.values());
  }

  public Map<String, Object> ticketQuota() {
    String tenantCode = com.doan.sflow.tenancy.TenantContext.current();
    // Package/limit come from the master registry; the used count comes from the tenant database.
    Map<String, Object> plan = masterJdbc.queryForMap(
        "select coalesce((select p.package_name from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1),(select p.package_name from public.service_packages p where p.id=t.package_id)) as \"packageName\",coalesce((select p.max_tickets_per_month from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1),(select p.max_tickets_per_month from public.service_packages p where p.id=t.package_id)) as \"limit\" from public.tenants t where t.code=?",
        tenantCode);
    Map<String, Object> used = jdbc.queryForMap(
        "select (select count(*) from tickets x where x.status<>'DRAFT' and x.submitted_at>=date_trunc('month',current_date)) as used,to_char(current_date,'YYYY-MM') as month");
    Map<String, Object> quota = new LinkedHashMap<>(plan);
    quota.put("used", used.get("used"));
    quota.put("month", used.get("month"));
    return quota;
  }

  public Map<String, Object> formCatalogDetail(long formId, long actor) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> forms =
        jdbc.queryForList(
            "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.description,"
                + "f.current_version as version,f.category_id as \"categoryId\","
                + "fc.name as \"categoryName\" from form_templates f left join form_categories fc "
                + "on fc.id=f.category_id where"
                + " f.id=? and f.status='PUBLISHED' and exists(select 1 from workflows w where"
                + " w.form_id=f.id and w.status='PUBLISHED')",
            formId);
    if (forms.isEmpty()) throw error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> form = forms.getFirst();
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put(
        "category",
        categoryId == null
            ? null
            : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("fields", frontendFormFields(formId));
    form.put("requester", jdbc.queryForMap(
        "select u.id,u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\",d.name as \"departmentName\",p.name as \"positionName\" from users u left join departments d on d.id=u.department_id left join positions p on p.id=u.position_id where u.id=?",
        actor));
    return form;
  }

  private List<Map<String, Object>> frontendFormFields(long formId) {
    List<Map<String, Object>> fields = jdbc.queryForList(
        "select id,field_key,field_type,label,required,validation_rules,options from form_fields where form_id=? order by sort_order,id", formId);
    for (Map<String, Object> field : fields) {
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("id", field.get("id"));
      result.put("fieldKey", field.get("field_key"));
      result.put("fieldLabel", field.get("label"));
      result.put("fieldType", field.get("field_type"));
      result.put("placeholder", null);
      result.put("helpText", null);
      result.put("defaultValue", null);
      Object options = decodeJson(field.get("options"));
      result.put("options", options instanceof List<?> values ? values : null);
      Map<String, Object> validation = new LinkedHashMap<>();
      validation.put("isRequired", Boolean.TRUE.equals(field.get("required")));
      for (String key : List.of("minLength", "maxLength", "minValue", "maxValue", "customPattern", "allowedExtensions", "maxSizeMb", "errorMessage")) validation.put(key, null);
      Object rules = decodeJson(field.get("validation_rules"));
      if (rules instanceof Map<?, ?> values) values.forEach((key, value) -> { if (key != null && validation.containsKey(key.toString()) && !"isRequired".equals(key.toString())) validation.put(key.toString(), value); });
      result.put("validation", validation);
      field.clear();
      field.putAll(result);
    }
    return fields;
  }

  public List<Map<String, Object>> pathPreview(long actor, Map<String, Object> req) {
    long form = number(req.get("formId"));
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    Long workflow = firstWorkflow(form);
    if (workflow == null)
      throw error(
          "MSG-82", "Mẫu đơn chưa gán quy trình đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select id,name,step_type,assignment_type,assignment_value,step_order from"
                + " workflow_steps where workflow_id=? order by step_order",
            workflow);
    List<Map<String, Object>> preview = new ArrayList<>();
    for (Map<String, Object> step : steps) {
      Long user = resolveUser(step, actor);
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("stepId", step.get("id"));
      item.put("name", step.get("name"));
      item.put("stepType", step.get("step_type"));
      item.put("stepOrder", step.get("step_order"));
      item.put("assigneeUserId", user);
      item.put("resolvable", !"APPROVAL".equals(step.get("step_type")) || user != null);
      preview.add(item);
    }
    return preview;
  }

  @Transactional
  public Map<String, Object> recall(long id, long actor) {
    Map<String, Object> t = owned(id, actor);
    if (!"PENDING".equals(t.get("status")))
      throw error("MSG-34", "Chỉ thu hồi được đơn đang xử lý", HttpStatus.CONFLICT);
    Integer acted =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=? and action_at is not null",
            Integer.class,
            id);
    if (acted != null && acted > 0)
      throw error(
          "MSG-101",
          "Đơn đã có bước được xử lý; hãy gửi đề nghị huỷ",
          HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("delete from ticket_steps where ticket_id=?", id);
    jdbc.update("update tickets set status='RECALLED',completed_at=now(),updated_at=now() where id=?", id);
    logEvent(id, null, null, "RECALL", actor, null, null, "RECALLED", null, "PENDING", null);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> cancelRevision(long id, long actor) {
    Map<String, Object> t = owned(id, actor);
    if (!"REVISION_REQUESTED".equals(t.get("status")))
      throw error("MSG-104", "Đơn không còn ở trạng thái yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    jdbc.update(
        "update ticket_steps set status='SKIPPED' where ticket_id=? and status='PENDING'", id);
    jdbc.update("update tickets set status='CANCELLED',updated_at=now() where id=?", id);
    notifyUser(
        ((Number) t.get("submitter_id")).longValue(),
        "TICKET_CANCELLED",
        "yêu cầu hiệu chỉnh trước đó",
        id);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> resubmit(long id, long actor, Map<String, Object> req) {
    Map<String, Object> t = owned(id, actor);
    if (!"REVISION_REQUESTED".equals(t.get("status")))
      throw error("MSG-104", "Đơn không còn ở trạng thái yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    Object expectedVersion = req.get("version");
    if (expectedVersion instanceof Number n
        && n.intValue() != ((Number) t.get("current_version")).intValue())
      throw error("MSG-34", "Đơn đã được cập nhật ở nơi khác; hãy tải lại trước khi gửi lại", HttpStatus.CONFLICT);
    List<Map<String, Object>> current =
        jdbc.queryForList(
            "select id,assignee_user_id from ticket_steps where ticket_id=? and status='PENDING'"
                + " order by step_order limit 1 for update",
            id);
    if (current.isEmpty())
      throw error("MSG-104", "Không tìm thấy bước yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    jdbc.update(
        "update tickets set"
            + " data=?::jsonb,status='PENDING',submission_round=submission_round+1,current_version=current_version+1,updated_at=now()"
            + " where id=?",
        json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", t.get("data"))),
        id);
    Long assignee =
        current.getFirst().get("assignee_user_id") instanceof Number n ? n.longValue() : null;
    Long step = ((Number) current.getFirst().get("id")).longValue();
    jdbc.update(
        "update ticket_steps set action_at=null,comment=null,started_at=coalesce(started_at,now())"
            + " where id=?",
        step);
    if (assignee != null)
      notifyUser(assignee, "TICKET_ASSIGNED", "đã được gửi lại sau hiệu chỉnh", id);
    logEvent(id, step, null, "RESUBMIT", actor, null, assignee, "PENDING", null, "REVISION_REQUESTED", null);
    return detail(id, actor, true);
  }

  public Map<String, Object> notifications(
      long actor, int page, int size, List<String> types, Boolean read) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    List<String> allowed =
        List.of(
            "TICKET_ASSIGNED",
            "TICKET_APPROVED",
            "TICKET_REJECTED",
            "TICKET_REVISION",
            "TICKET_OVERDUE",
            "DELEGATION_RECEIVED",
            "ACCOUNT_CREATED",
            "INVOICE_CREATED",
            "REQUEST_DECIDED",
            "CONFIG_WARNING",
            "TICKET_CANCELLED");
    if (types != null && types.stream().anyMatch(type -> !allowed.contains(type)))
      throw error("MSG-58", "Loại thông báo không hợp lệ", HttpStatus.BAD_REQUEST);
    String typeClause =
        types == null || types.isEmpty()
            ? ""
            : " and n.type in (" + String.join(",", Collections.nCopies(types.size(), "?")) + ")";
    String where =
        " from notifications n left join tickets t on n.reference_type='TICKET' and"
            + " t.id=n.reference_id where n.user_id=? and (?::boolean is null or n.is_read=?)"
            + typeClause;
    List<Object> args = new ArrayList<>();
    args.add(actor);
    args.add(read);
    args.add(read);
    if (types != null) args.addAll(types);
    List<Object> pageArgs = new ArrayList<>(args);
    pageArgs.add(size);
    pageArgs.add(page * size);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select n.id,n.type,n.title,n.body as content,case when n.reference_type='TICKET' then"
                + " case when n.type='TICKET_REVISION' then '/tickets/'||n.reference_id::text||'/revise'"
                + " else '/tickets/'||n.reference_id::text end else null end as"
                + " link,n.is_read as \"isRead\",n.created_at as \"createdAt\""
                + where
                + " order by n.created_at desc,n.id desc limit ? offset ?",
            pageArgs.toArray());
    Long total = jdbc.queryForObject("select count(*)" + where, Long.class, args.toArray());
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .build());
  }

  public long unreadCount(long actor) {
    Long n =
        jdbc.queryForObject(
            "select count(*) from notifications where user_id=? and is_read=false",
            Long.class,
            actor);
    return n == null ? 0 : n;
  }

  @Transactional
  public Map<String, Object> markNotificationRead(long id, long actor) {
    jdbc.update("update notifications set is_read=true where id=? and user_id=?", id, actor);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select n.id,n.type,n.title,n.body as content,case when n.reference_type='TICKET' then"
                + " '/tickets/'||n.reference_id::text else null end as"
                + " link,n.is_read as \"isRead\",n.created_at as \"createdAt\" from notifications n"
                + " left join tickets t on n.reference_type='TICKET' and t.id=n.reference_id where"
                + " n.id=? and n.user_id=?",
            id,
            actor);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy thông báo", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  @Transactional
  public int markAllNotificationsRead(long actor) {
    return jdbc.update(
        "update notifications set is_read=true where user_id=? and is_read=false", actor);
  }

  public Map<String, Object> detail(long id, long actor, boolean enforceOwner) {
    Map<String, Object> row =
        one(
            "select"
                + " id,ticket_code,form_id,form_version_id,submitter_id,status,data,priority,submitted_at,completed_at,created_at,updated_at,current_version,revision_count,submission_round"
                + " from tickets where id=?",
            id);
    if (enforceOwner && ((Number) row.get("submitter_id")).longValue() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> t = new LinkedHashMap<>();
    t.put("id", row.get("id"));
    t.put("ticketCode", row.get("ticket_code"));
    t.put("formId", row.get("form_id"));
    t.put("formVersionId", row.get("form_version_id"));
    t.put("submitterId", row.get("submitter_id"));
    t.put("status", row.get("status"));
    t.put("version", row.get("current_version"));
    t.put("revisionCount", row.get("revision_count"));
    t.put("submissionRound", row.get("submission_round"));
    t.put("createdAt", row.get("created_at"));
    t.put("updatedAt", row.get("updated_at"));
    t.put("submittedAt", row.get("submitted_at"));
    t.put("completedAt", row.get("completed_at"));
    t.put("steps", frontendSteps(id));
    t.put("attachments", frontendAttachments(id));
    addFrontendDetail(t, row, actor);
    return t;
  }

  List<Map<String, Object>> frontendSteps(long ticketId) {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select s.id,s.workflow_step_id,s.assignee_user_id,s.delegated_from_user_id,s.status,s.comment,s.action_at,s.started_at,s.completed_at,s.due_date,s.step_name,s.step_type,s.assigned_by_rule,s.created_from,s.step_order,u.full_name assignee_name,u.avatar_url assignee_avatar,d.full_name delegated_name,d.avatar_url delegated_avatar from ticket_steps s left join users u on u.id=s.assignee_user_id left join users d on d.id=s.delegated_from_user_id where s.ticket_id=? order by s.step_order,s.id",
        ticketId);
    List<Map<String, Object>> result = new ArrayList<>();
    Integer firstPending = rows.stream().filter(r -> "PENDING".equals(r.get("status")))
        .map(r -> ((Number) r.get("step_order")).intValue()).findFirst().orElse(null);
    for (Map<String, Object> row : rows) {
      Map<String, Object> step = new LinkedHashMap<>();
      step.put("id", row.get("id"));
      step.put("stepNo", row.get("step_order"));
      step.put("stepName", row.get("step_name"));
      step.put("stepType", "INFO".equals(row.get("step_type")) ? "TASK" : row.get("step_type"));
      String status = Objects.toString(row.get("status"), "WAITING");
      step.put("status", switch (status) { case "COMPLETED" -> "DONE"; case "PENDING" -> Objects.equals(firstPending, ((Number) row.get("step_order")).intValue()) ? "IN_PROGRESS" : "WAITING"; case "FORWARDED" -> "FORWARDED"; case "WAITING" -> "WAITING"; default -> "SKIPPED"; });
      step.put("assignee", person(row.get("assignee_user_id"), row.get("assignee_name"), row.get("assignee_avatar")));
      step.put("delegatedFrom", person(row.get("delegated_from_user_id"), row.get("delegated_name"), row.get("delegated_avatar")));
      Object rule = row.get("assigned_by_rule");
      step.put("assignedByRule", rule instanceof String value && Set.of("ROUND_ROBIN", "LOAD_BALANCING", "QUEUE", "MANUAL").contains(value) ? value : null);
      Object from = row.get("created_from");
      step.put("createdFrom", from instanceof String value && Set.of("RULE", "MANUAL_FORWARD", "DELEGATION").contains(value) ? value : "RULE");
      step.put("startedAt", row.get("started_at"));
      step.put("completedAt", row.get("completed_at"));
      step.put("dueDate", row.get("due_date"));
      result.add(step);
    }
    return result;
  }

  private List<Map<String, Object>> frontendAttachments(long ticketId) {
    return jdbc.queryForList(
        "select a.id,a.file_name as \"fileName\",a.file_size as \"fileSize\",a.field_key as \"fieldKey\",a.uploaded_at as \"uploadedAt\",a.uploaded_by as \"userId\",u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\" from ticket_attachments a left join users u on u.id=a.uploaded_by where a.ticket_id=? order by a.id",
        ticketId).stream().map(row -> {
          Map<String, Object> attachment = new LinkedHashMap<>(row);
          attachment.put("uploadedBy", person(row.remove("userId"), row.remove("fullName"), row.remove("avatarUrl")));
          return attachment;
        }).toList();
  }

  private void addFrontendDetail(Map<String, Object> t, Map<String, Object> row, long actor) {
    long formId = ((Number) row.get("form_id")).longValue();
    long userId = ((Number) row.get("submitter_id")).longValue();
    Map<String, Object> form = new LinkedHashMap<>(jdbc.queryForMap(
        "select f.id,f.form_code as \"formCode\",f.name as \"formName\",t.form_version_id as version,"
            + "f.category_id as \"categoryId\",fc.name as \"categoryName\" from form_templates f"
            + " cross join tickets t left join form_categories fc on fc.id=f.category_id"
            + " where f.id=? and t.id=?",
        formId, row.get("id")));
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put("category", categoryId == null ? null : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("archiveReason", null);
    t.put("form", form);
    t.put("creator", jdbc.queryForMap(
        "select u.id,u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\",d.name as \"departmentName\",p.name as \"positionName\" from users u left join departments d on d.id=u.department_id left join positions p on p.id=u.position_id where u.id=?",
        userId));
    t.put("priority", priority(row.get("priority")));
    t.put("values", decodeJson(row.get("data")));
    Object previous = jdbc.query(
        "select submitted_values from ticket_submission_history where ticket_id=? and submission_round=?",
        rs -> rs.next() ? decodeJson(rs.getObject(1)) : null, row.get("id"), Math.max(0, ((Number) row.get("submission_round")).intValue() - 1));
    t.put("previousValues", previous);
    t.put("fields", frontendFormFields(formId));
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) t.get("steps");
    Map<String, Object> current = steps.stream().filter(s -> "IN_PROGRESS".equals(s.get("status"))).findFirst().orElse(null);
    t.put("currentStepId", current == null ? null : current.get("id"));
    t.put("allowedActions", allowedActions(t, current, actor));
  }

  private Object person(Object id, Object name, Object avatar) {
    if (id == null) return null;
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", id); result.put("fullName", name); result.put("avatarUrl", avatar);
    return result;
  }

  private Object decodeJson(Object raw) {
    if (raw == null) return Map.of();
    try { return raw instanceof String s ? mapper.readValue(s, Object.class) : mapper.readValue(raw.toString(), Object.class); }
    catch (Exception ignored) { return Map.of(); }
  }

  private String priority(Object raw) {
    String value = Objects.toString(raw, "NORMAL").toUpperCase(Locale.ROOT);
    if (!Set.of("LOW", "NORMAL", "HIGH", "URGENT").contains(value))
      throw error("MSG-58", "priority không hợp lệ", HttpStatus.BAD_REQUEST);
    return value;
  }

  private List<String> allowedActions(Map<String, Object> t, Map<String, Object> current, long actor) {
    List<String> actions = new ArrayList<>();
    String status = Objects.toString(t.get("status"), "");
    if ("PENDING".equals(status) && current != null) {
      Object assignee = current.get("assignee");
      if (assignee instanceof Map<?, ?> assigneeMap
          && assigneeMap.get("id") instanceof Number assignedTo
          && assignedTo.longValue() == actor) {
        if (hasPermission(actor, "TICKET_APPROVE"))
          actions.addAll(List.of("APPROVE", "REJECT", "REQUEST_REVISION"));
        else if (hasPermission(actor, "TICKET_PROCESS")) actions.add("APPROVE");
        if (hasPermission(actor, "TICKET_FORWARD")) actions.add("FORWARD");
        if (hasPermission(actor, "TICKET_REASSIGN")) actions.add("REASSIGN");
      }
    }
    if ("DRAFT".equals(status) || "REVISION_REQUESTED".equals(status)) actions.add("RESUBMIT");
    if (("PENDING".equals(status) && ((Number) t.get("submitterId")).longValue() == actor) || "DRAFT".equals(status)) actions.add("ADD_ATTACHMENT");
    return actions.stream().distinct().toList();
  }

  public Map<String, Object> get(long id, long actor) {
    Map<String, Object> t = detail(id, actor, false);
    boolean owner = ((Number) t.get("submitterId")).longValue() == actor;
    Integer assigned =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=? and assignee_user_id=?",
            Integer.class,
            id,
            actor);
    boolean visible =
        owner && hasPermission(actor, "TICKET_VIEW_OWN")
            || assigned != null
                && assigned > 0
                && (hasPermission(actor, "TICKET_APPROVE")
                    || hasPermission(actor, "TICKET_PROCESS"))
            || hasPermission(actor, "TICKET_VIEW_ALL");
    if (!visible && hasPermission(actor, "TICKET_VIEW_DEPT")) {
      Object dept =
          jdbc.query(
              "select department_id from users where id=(select submitter_id from tickets where"
                  + " id=?)",
              rs -> rs.next() ? rs.getObject(1) : null,
              id);
      Boolean managed =
          jdbc.queryForObject(
              "with recursive managed(id) as (select id from departments where manager_user_id=?"
                  + " union all select d.id from departments d join managed m on d.parent_id=m.id)"
                  + " select exists(select 1 from managed where id=?)",
              Boolean.class,
              actor,
              dept);
      visible = Boolean.TRUE.equals(managed);
    }
    if (!visible) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return t;
  }

  @Transactional
  public Map<String, Object> action(long id, long actor, String action, String comment) {
    Map<String, Object> t =
        one("select id,status,submitter_id,revision_count from tickets where id=? for update", id);
    if (!"PENDING".equals(t.get("status")))
      throw error("MSG-34", "Đơn không ở trạng thái chờ xử lý", HttpStatus.CONFLICT);
    List<Map<String, Object>> current =
        jdbc.queryForList(
            "select s.id,s.assignee_user_id,s.step_order,s.step_name,s.workflow_step_id,w.step_type"
                + " from ticket_steps s left join workflow_steps w on w.id=s.workflow_step_id where"
                + " s.ticket_id=? and s.status='PENDING' order by s.step_order,s.id limit 1 for update of s",
            id);
    if (current.isEmpty()) throw error("MSG-34", "Không còn bước đang chờ", HttpStatus.CONFLICT);
    Object assigned = current.getFirst().get("assignee_user_id");
    if (!(assigned instanceof Number n) || n.longValue() != actor)
      throw error(
          "MSG-30",
          "Bạn không được giao bước này; hãy nhận việc trong hàng đợi trước",
          HttpStatus.FORBIDDEN);
    String requiredPermission =
        "TASK".equals(current.getFirst().get("step_type")) ? "TICKET_PROCESS" : "TICKET_APPROVE";
    if (!hasPermission(actor, requiredPermission))
      throw error("MSG-30", "Thiếu quyền " + requiredPermission, HttpStatus.FORBIDDEN);
    long stepId = ((Number) current.getFirst().get("id")).longValue();
    String stepName = Objects.toString(current.getFirst().get("step_name"), "Bước xử lý");
    String ticketStatus;
    boolean revision = "REVISION_REQUESTED".equals(action);
    int revisions = ((Number) t.get("revision_count")).intValue();
    Long nextAssignee = null;
    if (revision && revisions >= 3) {
      ticketStatus = "REJECTED";
      jdbc.update(
          "update ticket_steps set status='COMPLETED',comment=?,action_at=now(),completed_at=now()"
              + " where id=?",
          comment,
          stepId);
      jdbc.update(
          "update ticket_steps set status='SKIPPED' where ticket_id=? and status in ('PENDING','WAITING') and id<>?",
          id,
          stepId);
    } else if (revision) {
      jdbc.update(
          "insert into ticket_submission_history(ticket_id,submission_round,submitted_values) select id,submission_round,data from tickets where id=? on conflict(ticket_id,submission_round) do nothing",
          id);
      ticketStatus = "REVISION_REQUESTED";
      jdbc.update("update ticket_steps set comment=?,action_at=now() where id=?", comment, stepId);
    } else if ("REJECTED".equals(action)) {
      ticketStatus = "REJECTED";
      jdbc.update(
          "update ticket_steps set status='COMPLETED',comment=?,action_at=now(),completed_at=now()"
              + " where id=?",
          comment,
          stepId);
      jdbc.update(
          "update ticket_steps set status='SKIPPED' where ticket_id=? and status in ('PENDING','WAITING') and id<>?",
          id,
          stepId);
    } else {
      jdbc.update(
          "update ticket_steps set status='COMPLETED',comment=?,action_at=now(),completed_at=now()"
              + " where id=?",
          comment,
          stepId);
      List<Map<String, Object>> next =
          jdbc.queryForList(
              "select id,workflow_step_id,assignee_user_id,step_order from ticket_steps"
                  + " where ticket_id=? and status in ('WAITING','PENDING') order by step_order,id limit 1",
              id);
      if (next.isEmpty()) {
        ticketStatus = "APPROVED";
      } else {
        ticketStatus = "PENDING";
        Map<String, Object> following = next.getFirst();
        long followingId = ((Number) following.get("id")).longValue();
        if (following.get("assignee_user_id") == null && following.get("workflow_step_id") != null) {
          List<Map<String, Object>> defs =
              jdbc.queryForList(
                  "select assignment_type,assignment_value,assignment_strategy,fallback_user_id from workflow_steps where id=?",
                  following.get("workflow_step_id"));
          if (!defs.isEmpty()) {
            long submitter = ((Number) t.get("submitter_id")).longValue();
            Long followingAssignee =
                resolveAssignee(
                    defs.getFirst(), submitter, id, Objects.toString(defs.getFirst().get("assignment_strategy"), ""));
            if (followingAssignee != null) {
              Long delegate = activeDelegate(followingAssignee);
              jdbc.update(
                  "update ticket_steps set assignee_user_id=?,delegated_from_user_id=? where id=?",
                  delegate == null ? followingAssignee : delegate,
                  delegate,
                  followingId);
            }
          }
        }
        jdbc.update("update ticket_steps set status='PENDING',started_at=now() where id=?", followingId);
        List<Long> holders =
            jdbc.queryForList(
                "select assignee_user_id from ticket_steps where id=?", Long.class, followingId);
        if (!holders.isEmpty()) nextAssignee = holders.getFirst();
      }
    }
    if (revision && revisions < 3)
      jdbc.update(
          "update tickets set status=?,completed_at=null,revision_count=revision_count+1,updated_at=now() where id=?",
          ticketStatus,
          id);
    else
      jdbc.update(
          "update tickets set status=?,completed_at=case when ? in ('APPROVED','REJECTED','CANCELLED') then now() else null end,updated_at=now() where id=?",
          ticketStatus,
          ticketStatus,
          id);
    String logAction =
        "APPROVE".equals(action) ? "APPROVE" : "REJECTED".equals(action) ? "REJECT" : "REQUEST_REVISION";
    logEvent(id, stepId, stepName, logAction, actor, null, nextAssignee, ticketStatus, comment, "PENDING", stepName);
    long submitter = ((Number) t.get("submitter_id")).longValue();
    if (!"PENDING".equals(ticketStatus)) {
      String notificationType =
          "REVISION_REQUESTED".equals(ticketStatus) ? "TICKET_REVISION" : "TICKET_" + ticketStatus;
      notifyUser(submitter, notificationType, null, id);
    } else if (nextAssignee != null) {
      notifyUser(nextAssignee, "TICKET_ASSIGNED", "có bước tiếp theo chờ bạn xử lý", id);
    }
    return detail(id, actor, false);
  }

  public List<Map<String, Object>> timeline(long id, long actor) {
    Map<String, Object> ticket = detail(id, actor, false);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select l.action,l.actor_id,u.full_name as actor_name,u.avatar_url as actor_avatar,"
                + " l.step_id,l.step_code,l.comment,l.created_at,s.delegated_from_user_id,"
                + " d.full_name as delegate_name,d.avatar_url as delegate_avatar,"
                + " l.target_id,target.full_name as target_name,target.avatar_url as target_avatar"
                + " from ticket_approval_logs l left join users u on u.id=l.actor_id"
                + " left join ticket_steps s on s.id=l.step_id"
                + " left join users d on d.id=s.delegated_from_user_id"
                + " left join users target on target.id=l.target_id"
                + " where l.ticket_id=? order by l.created_at,l.id",
            id);
    int round = ((Number) ticket.get("submissionRound")).intValue();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", result.size() + 1);
      item.put("action", Objects.toString(row.get("action"), "APPROVE"));
      item.put("actor", person(row.get("actor_id"), row.get("actor_name"), row.get("actor_avatar")));
      item.put("onBehalfOf", person(row.get("delegated_from_user_id"), row.get("delegate_name"), row.get("delegate_avatar")));
      item.put("target", person(row.get("target_id"), row.get("target_name"), row.get("target_avatar")));
      item.put("comment", row.get("comment"));
      item.put("actionDate", row.get("created_at"));
      item.put("ticketStepId", row.get("step_id"));
      item.put("stepName", row.get("step_code"));
      item.put("submissionRound", round);
      result.add(item);
    }
    if (!result.isEmpty()) return result;
    // Dữ liệu cũ: dựng dòng thời gian từ nhật ký bước của ticket_steps.
    Map<String, Object> submit =
        jdbc.queryForMap("select submitted_at,submitter_id from tickets where id=?", id);
    if (submit.get("submitted_at") != null) {
      Map<String, Object> createdBy =
          jdbc.queryForMap(
              "select id,full_name,avatar_url from users where id=?", submit.get("submitter_id"));
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", 1);
      item.put("action", "SUBMIT");
      item.put("actor", person(createdBy.get("id"), createdBy.get("full_name"), createdBy.get("avatar_url")));
      item.put("onBehalfOf", null);
      item.put("target", null);
      item.put("comment", null);
      item.put("actionDate", submit.get("submitted_at"));
      item.put("ticketStepId", null);
      item.put("stepName", null);
      item.put("submissionRound", round);
      result.add(item);
    }
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select s.id,s.step_name,s.comment,s.action_at,s.status,s.assignee_user_id,s.delegated_from_user_id,"
                + "u.full_name as actor_name,u.avatar_url as actor_avatar,"
                + "d.full_name as delegate_name,d.avatar_url as delegate_avatar"
                + " from ticket_steps s left join users u on u.id=s.assignee_user_id"
                + " left join users d on d.id=s.delegated_from_user_id"
                + " where s.ticket_id=? and s.action_at is not null order by s.step_order,s.id",
            id);
    String ticketStatus = Objects.toString(ticket.get("status"), "");
    for (Map<String, Object> step : steps) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", result.size() + 1);
      item.put(
          "action",
          "REJECTED".equals(ticketStatus)
              ? "REJECT"
              : "REVISION_REQUESTED".equals(ticketStatus) ? "REQUEST_REVISION" : "APPROVE");
      item.put("actor", person(step.get("assignee_user_id"), step.get("actor_name"), step.get("actor_avatar")));
      item.put("onBehalfOf", person(step.get("delegated_from_user_id"), step.get("delegate_name"), step.get("delegate_avatar")));
      item.put("target", null);
      item.put("comment", step.get("comment"));
      item.put("actionDate", step.get("action_at"));
      item.put("ticketStepId", step.get("id"));
      item.put("stepName", step.get("step_name"));
      item.put("submissionRound", round);
      result.add(item);
    }
    return result;
  }

  private Map<String, Object> owned(long id, long actor) {
    Map<String, Object> t =
        one(
            "select id,ticket_code,form_id,form_version_id,submitter_id,status,data,current_version,priority from tickets where id=?",
            id);
    if (((Number) t.get("submitter_id")).longValue() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return t;
  }

  private Long firstWorkflow(long form) {
    // BE-73: form_templates.workflow_id là liên kết authoritative.
    List<Long> r =
        jdbc.query(
            "select w.id from workflows w join form_templates f on f.workflow_id=w.id"
                + " where f.id=? and w.status='PUBLISHED' order by w.id limit 1",
            (rs, n) -> rs.getLong(1),
            form);
    return r.isEmpty() ? null : r.getFirst();
  }

  private int currentPublishedVersion(long form) {
    List<Integer> r =
        jdbc.query(
            "select current_version from form_templates where id=? and status='PUBLISHED'",
            (rs, n) -> rs.getInt(1),
            form);
    return r.isEmpty() ? 0 : r.getFirst();
  }

  /**
   * BE-74: giải nhóm ứng viên rồi loại người gửi, người bị khoá và người đã xử lý đơn. Với bước
   * chưa tới lượt ta vẫn lưu nhóm đã chọn nhưng trạng thái `WAITING`, nên không tự hoàn tất.
   */
  private Long resolveAssignee(Map<String, Object> step, long submitter, long ticketId, String strategy) {
    if (Set.of("QUEUE", "MANUAL").contains(strategy)) return null;
    List<Long> candidates = candidateUsers(step, submitter);
    if (candidates.isEmpty()) {
      Object fallback = step.get("fallback_user_id");
      return fallback instanceof Number n ? n.longValue() : null;
    }
    List<Long> eligible = new ArrayList<>();
    for (Long candidate : candidates) {
      if (candidate == null || candidate == submitter) continue;
      Boolean ok =
          jdbc.queryForObject(
              "select u.status='ACTIVE' and (u.locked_until is null or u.locked_until<now())"
                  + " and not exists(select 1 from ticket_steps s where s.ticket_id=? and"
                  + " s.assignee_user_id=u.id and s.action_at is not null)",
              Boolean.class,
              ticketId,
              candidate);
      if (Boolean.TRUE.equals(ok)) eligible.add(candidate);
    }
    if (eligible.isEmpty()) {
      Object fallback = step.get("fallback_user_id");
      return fallback instanceof Number n && n.longValue() != submitter ? n.longValue() : null;
    }
    if ("ROUND_ROBIN".equals(strategy)) {
      Object cursor = step.get("id");
      Long last = null;
      if (cursor instanceof Number stepId) {
        List<Long> values =
            jdbc.queryForList(
                "select last_assigned_user_id from workflow_steps where id=? for update",
                Long.class,
                stepId.longValue());
        if (!values.isEmpty()) last = values.getFirst();
        int index = last == null ? 0 : Math.max(0, eligible.indexOf(last) + 1);
        Long chosen = eligible.get(index % eligible.size());
        jdbc.update("update workflow_steps set last_assigned_user_id=? where id=?", chosen, stepId.longValue());
        return chosen;
      }
    }
    if ("LOAD_BALANCING".equals(strategy)) {
      Long chosen = null;
      int fewest = Integer.MAX_VALUE;
      for (Long candidate : eligible) {
        Integer open =
            jdbc.queryForObject(
                "select count(*) from ticket_steps where assignee_user_id=? and status='PENDING'",
                Integer.class,
                candidate);
        if (open != null && open < fewest) {
          fewest = open;
          chosen = candidate;
        }
      }
      return chosen == null ? eligible.getFirst() : chosen;
    }
    return eligible.getFirst();
  }

  private List<Long> candidateUsers(Map<String, Object> s, long submitter) {
    Object raw = s.get("assignment_value");
    Object value = raw;
    try {
      if (raw != null && !(raw instanceof Map<?, ?>))
        value = mapper.readValue(raw.toString(), Object.class);
    } catch (Exception ignored) {
    }
    Map<?, ?> data = value instanceof Map<?, ?> m ? m : Map.of();
    String type = Objects.toString(s.get("assignment_type"), "");
    String sql;
    Object arg;
    switch (type) {
      case "USER" -> {
        Object id = data.get("userId");
        if (id == null && value instanceof Number n) id = n;
        return id instanceof Number n ? List.of(n.longValue()) : List.of();
      }
      case "ROLE" -> {
        sql = "select u.id from users u where u.id in (select ur.user_id from user_roles ur where ur.role_id=?"
            + " union select holder.id from users holder join position_roles pr on pr.position_id=holder.position_id where pr.role_id=?)";
        arg = data.get("roleId");
        return arg instanceof Number n ? jdbc.query(sql, (rs, i) -> rs.getLong(1), n.longValue(), n.longValue()) : List.of();
      }
      case "DEPARTMENT_POOL" -> {
        sql = "select id from users where department_id=?";
        arg = data.get("departmentId");
        return arg instanceof Number n ? jdbc.query(sql, (rs, i) -> rs.getLong(1), n.longValue()) : List.of();
      }
      case "RANK_THRESHOLD" -> {
        sql = "select u.id from users u join positions p on p.id=u.position_id where p.rank_level<=?";
        arg = data.get("rankLevel");
        return arg instanceof Number n ? jdbc.query(sql, (rs, i) -> rs.getLong(1), n.intValue()) : List.of();
      }
      case "DIRECT_MANAGER" -> {
        sql = "select manager_id from users where id=? and manager_id is not null";
        return jdbc.query(sql, (rs, i) -> rs.getLong(1), submitter);
      }
      case "DEPARTMENT_HEAD", "SUBMITTER_DEPT_HEAD" -> {
        sql = "select department_id from users where id=? and department_id is not null";
        List<Long> depts = jdbc.query(sql, (rs, i) -> rs.getLong(1), submitter);
        if (depts.isEmpty()) return List.of();
        long dept = depts.getFirst();
        for (int i = 0; i < 5 && dept > 0; i++) {
          List<Map<String, Object>> managers =
              jdbc.queryForList("select manager_user_id,parent_id from departments where id=?", dept);
          if (managers.isEmpty()) return List.of();
          Object manager = managers.getFirst().get("manager_user_id");
          if (manager instanceof Number n) return List.of(n.longValue());
          Object parent = managers.getFirst().get("parent_id");
          dept = parent instanceof Number n ? n.longValue() : 0;
        }
        return List.of();
      }
      default -> {
        return List.of();
      }
    }
  }

  private Long resolveUser(Map<String, Object> s, long submitter) {
    Object raw = s.get("assignment_value");
    Object value = raw;
    try {
      if (raw != null && !(raw instanceof Map<?, ?>))
        value = mapper.readValue(raw.toString(), Object.class);
    } catch (Exception ignored) {
    }
    Map<?, ?> data = value instanceof Map<?, ?> m ? m : Map.of();
    String type = Objects.toString(s.get("assignment_type"), "");
    if ("USER".equals(type)) {
      Object id = data.get("userId");
      if (id == null && value instanceof Number n) id = n;
      return id instanceof Number n ? n.longValue() : null;
    }
    if ("ROLE".equals(type)) {
      Object role = data.get("roleId");
      if (role instanceof Number n) {
        List<Long> users =
            jdbc.query(
                "select u.id from users u where u.status='ACTIVE' and u.id in (select ur.user_id"
                    + " from user_roles ur where ur.role_id=? union select holder.id from users holder"
                    + " join position_roles pr on pr.position_id=holder.position_id where"
                    + " pr.role_id=?) order by u.id",
                (rs, i) -> rs.getLong(1),
                n.longValue(),
                n.longValue());
        return users.isEmpty() ? null : users.getFirst();
      }
      return null;
    }
    if ("DEPARTMENT_POOL".equals(type)) {
      Object department = data.get("departmentId");
      if (!(department instanceof Number n)) return null;
      List<Long> users = jdbc.query(
          "select id from users where department_id=? and status='ACTIVE' order by id limit 1",
          (rs, i) -> rs.getLong(1), n.longValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("RANK_THRESHOLD".equals(type)) {
      Object rank = data.get("rankLevel");
      if (!(rank instanceof Number n)) return null;
      List<Long> users = jdbc.query(
          "select u.id from users u join positions p on p.id=u.position_id where p.rank_level<=? and u.status='ACTIVE' order by p.rank_level,u.id limit 1",
          (rs, i) -> rs.getLong(1), n.intValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("DIRECT_MANAGER".equals(type)) {
      List<Long> ids =
          jdbc.query(
              "select manager_id from users where id=? and manager_id is not null",
              (rs, i) -> rs.getLong(1),
              submitter);
      return ids.isEmpty() ? null : ids.getFirst();
    }
    if ("DEPARTMENT_HEAD".equals(type) || "SUBMITTER_DEPT_HEAD".equals(type)) {
      List<Long> depts =
          jdbc.query(
              "select department_id from users where id=? and department_id is not null",
              (rs, i) -> rs.getLong(1),
              submitter);
      if (depts.isEmpty()) return null;
      long dept = depts.getFirst();
      for (int i = 0; i < 5 && dept > 0; i++) {
        List<Map<String, Object>> m =
            jdbc.queryForList("select manager_user_id,parent_id from departments where id=?", dept);
        if (m.isEmpty()) return null;
        Object manager = m.getFirst().get("manager_user_id");
        if (manager instanceof Number n) return n.longValue();
        Object parent = m.getFirst().get("parent_id");
        dept = parent instanceof Number n ? n.longValue() : 0;
      }
      return null;
    }
    return null;
  }

  private Map<String, Object> pageQuery(int page, int size, String status, String q, String sort, Map<String,String> filters, Long actor) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    if (status != null) {
      for (String value : status.split(","))
        if (!Set.of("DRAFT", "PENDING", "REVISION_REQUESTED", "APPROVED", "REJECTED", "CANCELLED", "RECALLED").contains(value))
          throw error("MSG-58", "Trạng thái đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    String where =
        " where (?::bigint is null or t.submitter_id=?) and (?::text is null or t.status = any(string_to_array(?, ','))) and"
            + " (?::text is null or lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as"
            + " text) like ? or t.data::text ilike ?)" + listFiltersWhere(filters);
    String like = q == null ? null : "%" + q + "%";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select t.id,t.ticket_code as \"ticketCode\",t.form_id as \"formId\",t.form_version_id as"
                + " \"formVersionId\",t.submitter_id as \"submitterId\",t.status,t.submitted_at as"
                + " \"submittedAt\",t.created_at as \"createdAt\" from tickets t"
                + where
                + orderClause(sort, "createdAt,desc", "t") + " limit ? offset ?",
            append(append(new Object[] {actor, actor, status, status, q, like, like, like}, listFilterArgs(filters)), size, page * size));
    Long total =
        jdbc.queryForObject(
            "select count(*) from tickets t" + where,
            Long.class,
            append(new Object[] {actor, actor, status, status, q, like, like, like}, listFilterArgs(filters)));
    data = frontendTicketRows(data);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(normalizeSort(sort, "createdAt,desc"))
            .build());
  }

  private String normalizeSort(String raw, String fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String[] bits = raw.split(",", -1);
    if (bits.length != 2 || !Set.of("asc", "desc").contains(bits[1].toLowerCase(Locale.ROOT)))
      throw error("MSG-58", "Tham số sort không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!Set.of("id", "ticketCode", "status", "priority", "submittedAt", "createdAt", "updatedAt", "completedAt").contains(bits[0]))
      throw error("MSG-58", "Trường sort không được hỗ trợ", HttpStatus.BAD_REQUEST);
    return bits[0] + "," + bits[1].toLowerCase(Locale.ROOT);
  }

  private String orderClause(String raw, String fallback, String alias) {
    String[] bits = normalizeSort(raw, fallback).split(",");
    String column = switch (bits[0]) {
      case "id" -> alias + ".id";
      case "ticketCode" -> alias + ".ticket_code";
      case "status" -> alias + ".status";
      case "priority" -> alias + ".priority";
      case "submittedAt" -> alias + ".submitted_at";
      case "createdAt" -> alias + ".created_at";
      case "updatedAt" -> alias + ".updated_at";
      case "completedAt" -> alias + ".completed_at";
      default -> throw new IllegalStateException("validated sort missing mapping");
    };
    return " order by " + column + " " + bits[1] + " nulls last," + alias + ".id desc";
  }

  private String listFiltersWhere(Map<String,String> f) {
    return " and (?::text is null or exists(select 1 from form_templates ff where ff.id=t.form_id and ff.category_id=any(string_to_array(?, ',')::bigint[])))"
        + " and (?::text is null or t.form_id=any(string_to_array(?, ',')::bigint[]))"
        + " and (?::date is null or (t.submitted_at at time zone 'Asia/Ho_Chi_Minh')::date>=?::date)"
        + " and (?::date is null or (t.submitted_at at time zone 'Asia/Ho_Chi_Minh')::date<=?::date)"
        + " and (?::boolean is distinct from true or (t.status='PENDING' and exists(select 1 from ticket_steps ox where ox.ticket_id=t.id and ox.status='PENDING' and ox.due_date<now() and ox.step_order=(select min(os.step_order) from ticket_steps os where os.ticket_id=t.id and os.status='PENDING'))))"
        + " and (?::date is null or (t.completed_at at time zone 'Asia/Ho_Chi_Minh')::date>=?::date)"
        + " and (?::date is null or (t.completed_at at time zone 'Asia/Ho_Chi_Minh')::date<=?::date)"
        + " and (?::text is null or exists(with recursive scope(id) as (select unnest(string_to_array(?, ',')::bigint[]) union all select d.id from departments d join scope s on d.parent_id=s.id) select 1 from scope where id=(select u.department_id from users u where u.id=t.submitter_id)))";
  }

  private Object[] listFilterArgs(Map<String,String> f) {
    return new Object[] {f.get("categoryId"),f.get("categoryId"),f.get("formId"),f.get("formId"),
        f.get("submittedFrom"),f.get("submittedFrom"),f.get("submittedTo"),f.get("submittedTo"),
        f.get("overdueOnly"),f.get("completedFrom"),f.get("completedFrom"),f.get("completedTo"),f.get("completedTo"),
        f.get("departmentId"),f.get("departmentId")};
  }

  private void validateListFilters(Map<String,String> f) {
    try {
      for (String key : List.of("categoryId","formId","departmentId")) if (f.get(key)!=null) for (String item : f.get(key).split(",")) Long.parseLong(item.trim());
      if (f.get("delegationId")!=null) Long.parseLong(f.get("delegationId"));
      if (f.get("status")!=null) for (String status : f.get("status").split(",")) if (!Set.of("DRAFT","PENDING","REVISION_REQUESTED","APPROVED","REJECTED","CANCELLED","RECALLED").contains(status)) throw new IllegalArgumentException();
      for (String key : List.of("submittedFrom","submittedTo","completedFrom","completedTo")) if (f.get(key)!=null) java.time.LocalDate.parse(f.get(key));
      if (f.get("overdueOnly")!=null && !Set.of("true","false").contains(f.get("overdueOnly").toLowerCase(Locale.ROOT))) throw new IllegalArgumentException();
      if (f.get("awaitingMyAssignment")!=null && !Set.of("true","false").contains(f.get("awaitingMyAssignment").toLowerCase(Locale.ROOT))) throw new IllegalArgumentException();
    } catch (Exception ex) { throw error("MSG-58", "Bộ lọc đơn không hợp lệ", HttpStatus.BAD_REQUEST); }
  }

  private List<Map<String, Object>> frontendTicketRows(List<Map<String, Object>> rawRows) {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> raw : rawRows) {
      long id = ((Number) raw.get("id")).longValue();
      Map<String, Object> detail = detail(id, 0, false);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", id);
      row.put("ticketCode", detail.get("ticketCode"));
      Map<String, Object> form = (Map<String, Object>) detail.get("form");
      Map<String, Object> formRef = new LinkedHashMap<>();
      formRef.put("id", form.get("id")); formRef.put("formName", form.get("formName")); formRef.put("version", form.get("version"));
      row.put("form", formRef);
      row.put("creator", detail.get("creator"));
      row.put("submittedAt", detail.get("submittedAt"));
      row.put("updatedAt", detail.get("updatedAt"));
      row.put("completedAt", detail.get("completedAt"));
      row.put("status", detail.get("status"));
      List<Map<String, Object>> steps = (List<Map<String, Object>>) detail.get("steps");
      Map<String, Object> current = steps.stream().filter(s -> "IN_PROGRESS".equals(s.get("status"))).findFirst().orElse(null);
      if (current == null) row.put("currentStep", null);
      else {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("stepNo", current.get("stepNo")); summary.put("stepCount", steps.size());
        summary.put("stepName", current.get("stepName")); summary.put("assignedByRule", current.get("assignedByRule"));
        row.put("currentStep", summary);
      }
      row.put("assignee", current == null ? null : current.get("assignee"));
      Object dueDate = current == null ? null : current.get("dueDate");
      row.put("dueDate", dueDate);
      row.put("overdue", overdue(dueDate, current == null ? null : current.get("startedAt")));
      row.put("priority", detail.get("priority"));
      int revisions = ((Number) detail.get("revisionCount")).intValue();
      row.put("revisionsLeft", Math.max(0, 3 - revisions));
      List<Map<String, Object>> comments = jdbc.queryForList(
          "select comment from ticket_steps where ticket_id=? and comment is not null and btrim(comment)<>'' order by action_at desc nulls last,id desc limit 1", id);
      row.put("lastRevisionComment", "REVISION_REQUESTED".equals(detail.get("status")) && !comments.isEmpty() ? comments.getFirst().get("comment") : null);
      rows.add(row);
    }
    return rows;
  }

  private String overdue(Object dueValue, Object startedValue) {
    java.time.Instant due = instant(dueValue);
    if (due == null) return null;
    java.time.Instant now = java.time.Instant.now();
    if (due.isBefore(now)) return "OVERDUE";
    java.time.Instant started = instant(startedValue);
    if (started != null && now.isAfter(started.plusMillis(Math.max(1, java.time.Duration.between(started, due).toMillis() * 3 / 4)))) return "NEAR";
    return null;
  }

  private java.time.Instant instant(Object value) {
    if (value == null) return null;
    if (value instanceof java.time.OffsetDateTime d) return d.toInstant();
    if (value instanceof java.sql.Timestamp d) return d.toInstant();
    try { return java.time.OffsetDateTime.parse(value.toString()).toInstant(); }
    catch (Exception ignored) { return null; }
  }

  private void require(long actor, String permission) {
    if (!hasPermission(actor, permission))
      throw error("MSG-30", "Thiếu quyền " + permission, HttpStatus.FORBIDDEN);
  }

  private boolean hasPermission(long actor, String permission) {
    Integer n =
        jdbc.queryForObject(
            "select count(*) from role_permissions rp where rp.permission_code=? and rp.role_id in ("
                + "select role_id from user_roles where user_id=? union "
                + "select pr.role_id from position_roles pr join users u on u.position_id=pr.position_id"
                + " where u.id=?)",
            Integer.class,
            permission,
            actor,
            actor);
    return n != null && n > 0;
  }

  /** Quản trị doanh nghiệp theo vai trò — `TENANT_ADMIN` không còn là mã quyền (BE-64). */
  private boolean hasRole(long actor, String roleName) {
    Boolean allowed =
        jdbc.queryForObject(
            "select exists(select 1 from roles r where (r.role_code=? or r.name=?) and ("
                + "r.id in (select role_id from user_roles where user_id=?) or "
                + "r.id in (select pr.role_id from position_roles pr join users u on"
                + " u.position_id=pr.position_id where u.id=?)))",
            Boolean.class,
            roleName,
            roleName,
            actor,
            actor);
    return Boolean.TRUE.equals(allowed);
  }

  /** Quản trị doanh nghiệp giữ một vai trò hệ thống — được ghi đè ở mọi đơn vị (BE-75). */
  private boolean isSystemRoleHolder(long actor) {
    Boolean allowed =
        jdbc.queryForObject(
            "select exists(select 1 from roles r where r.is_system=true and ("
                + "r.id in (select role_id from user_roles where user_id=?) or "
                + "r.id in (select pr.role_id from position_roles pr join users u on"
                + " u.position_id=pr.position_id where u.id=?)))",
            Boolean.class,
            actor,
            actor);
    return Boolean.TRUE.equals(allowed);
  }

  /** BE-76: thông báo luôn nêu mã đơn và trạng thái bằng lời, không để mã thô như `REJECTED`. */
  private void notifyUser(long userId, String type, String title, long ticketId) {
    List<Map<String, Object>> rows =
        jdbc.queryForList("select ticket_code,status from tickets where id=?", ticketId);
    String code = rows.isEmpty() ? "#" + ticketId : Objects.toString(rows.getFirst().get("ticket_code"), "#" + ticketId);
    String status = rows.isEmpty() ? "" : Objects.toString(rows.getFirst().get("status"), "");
    String label =
        switch (status) {
          case "DRAFT" -> "đang là nháp";
          case "PENDING" -> "đang chờ xử lý";
          case "APPROVED" -> "đã được duyệt";
          case "REJECTED" -> "đã bị từ chối";
          case "REVISION_REQUESTED" -> "cần hiệu chỉnh";
          case "CANCELLED" -> "đã bị huỷ";
          case "RECALLED" -> "đã được thu hồi";
          default -> "đã thay đổi trạng thái";
        };
    String suffix = title == null || title.isBlank() ? "" : " — " + title;
    String message = "Đơn " + code + " " + label + suffix;
    jdbc.update(
        "insert into notifications(user_id,type,title,body,reference_type,reference_id)"
            + " values(?,?,?,?,'TICKET',?)",
        userId,
        type,
        message,
        message,
        ticketId);
  }

  private String json(Object value) {
    try {
      return mapper.writeValueAsString(value);
    } catch (Exception e) {
      throw error("MSG-58", "Dữ liệu đơn không phải JSON hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private long number(Object value) {
    if (value instanceof Number n) return n.longValue();
    throw error("MSG-58", "formId bắt buộc là số", HttpStatus.BAD_REQUEST);
  }

  private Map<String, Object> one(String sql, Object... args) {
    List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }

  /** Ghi các thao tác xử lý quan trọng vào nhật ký doanh nghiệp (BE-89). */
  private void auditTicket(long actor, String action, long ticketId, Object detail) {
    try {
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail)"
              + " values(?,?,'TICKET',?,?::jsonb)",
          actor,
          action,
          Long.toString(ticketId),
          mapper.writeValueAsString(detail));
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} ticket={}", action, ticketId, ex);
    }
  }
}

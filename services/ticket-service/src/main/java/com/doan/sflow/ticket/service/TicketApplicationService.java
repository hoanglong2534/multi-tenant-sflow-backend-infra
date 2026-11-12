package com.doan.sflow.ticket.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
public class TicketApplicationService {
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
            "select id,name,step_type,assignment_type,assignment_value,assignment_strategy,step_order,sla_hours"
                + " from workflow_steps where workflow_id=? order by step_order",
            workflowId);
    if (steps.isEmpty())
      throw error("MSG-82", "Quy trình chưa có bước", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Long> assignees = new ArrayList<>(), delegatedFrom = new ArrayList<>();
    for (Map<String, Object> step : steps) {
      String strategy = Objects.toString(step.get("assignment_strategy"), "");
      Long original =
          Set.of("QUEUE", "MANUAL").contains(strategy) ? null : resolveUser(step, actor);
      if ("APPROVAL".equals(step.get("step_type"))
          && original == null
          && !Set.of("QUEUE", "MANUAL").contains(strategy))
        throw error(
            "MSG-82", "Bước duyệt chưa giải được người xử lý", HttpStatus.UNPROCESSABLE_ENTITY);
      Long replacement = original == null ? null : activeDelegate(original);
      assignees.add(replacement == null ? original : replacement);
      delegatedFrom.add(replacement == null ? null : original);
    }
    jdbc.update("delete from ticket_steps where ticket_id=?", id);
    for (int i = 0; i < steps.size(); i++) {
      Map<String, Object> step = steps.get(i);
      String status = "INFO".equals(step.get("step_type")) ? "COMPLETED" : "PENDING";
      jdbc.update(
          "insert into"
              + " ticket_steps(ticket_id,workflow_step_id,assignee_user_id,delegated_from_user_id,status,step_order,step_name,step_type,due_date,assigned_by_rule,created_from)"
              + " values(?,?,?,?,?,?,?,?,CASE WHEN ? IS NULL OR ? THEN NULL ELSE now()+(? * interval '1 hour') END,?,'RULE')",
          id,
          step.get("id"),
          assignees.get(i),
          delegatedFrom.get(i),
          status,
          step.get("step_order"),
          step.get("name"),
          step.get("step_type"),
          step.get("sla_hours"),
          !"PENDING".equals(status) || assignees.get(i) == null,
          step.get("sla_hours"),
          step.get("assignment_strategy"));
      if ("PENDING".equals(status) && assignees.get(i) != null)
        notifyUser(assignees.get(i), "TICKET_ASSIGNED", "Có đơn mới chờ bạn xử lý", id);
    }
    Integer pending =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=? and status='PENDING'",
            Integer.class,
            id);
    String finalStatus = pending != null && pending > 0 ? "PENDING" : "APPROVED";
    String code =
        Objects.toString(
            ticket.get("ticket_code"),
            "TK-" + java.time.Year.now() + "-" + String.format("%06d", id));
    jdbc.update(
        "update tickets set"
            + " status=?,ticket_code=?,submitted_at=now(),submission_round=submission_round+1,current_version=current_version+1,updated_at=now()"
            + ",completed_at=CASE WHEN ? IN ('APPROVED','REJECTED','CANCELLED') THEN now() ELSE NULL END where id=?",
        finalStatus,
        code,
        finalStatus,
        id);
    return detail(id, actor, true);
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
            + " ws.assignment_type='ROLE' and exists(select 1 from user_roles ur join users u on"
            + " u.id=ur.user_id where ur.user_id=? and u.status='ACTIVE' and"
            + " ur.role_id=coalesce(nullif(ws.assignment_value->>'roleId','')::bigint,nullif(ws.assignment_value"
            + " #>> '{}','')::bigint))";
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
    notifyUser(actor, "TICKET_ASSIGNED", "Bạn đã nhận việc từ hàng đợi", ticketId);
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
            "select count(*) from user_roles ur join users u on u.id=ur.user_id where ur.user_id=?"
                + " and ur.role_id=? and u.status='ACTIVE'",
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
    Map<String, Object> row =
        one(
            "select file_path from ticket_attachments where id=? and ticket_id=?",
            attachmentId,
            ticketId);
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
    Map<String, Object> row =
        one(
            "select file_path from ticket_attachments where id=? and ticket_id=?",
            attachmentId,
            ticketId);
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
        mode.equals("ESCALATE")
            ? superior
            : "("
                + superior
                + " or (caller_rank is not null and candidate_rank is not null and"
                + " candidate_rank<=caller_rank))";
    return jdbc.queryForList(
        "with recursive managers(id) as (select manager_id from users where id=? and manager_id is"
            + " not null union select u.manager_id from users u join managers m on u.id=m.id where"
            + " u.manager_id is not null), ranks as (select p.rank_level as caller_rank from users"
            + " u left join positions p on p.id=u.position_id where u.id=?) select u.id as"
            + " \"userId\",u.full_name as \"fullName\",u.department_id as \"departmentId\",p.name"
            + " as \"positionName\",p.rank_level as \"rankLevel\",p.rank_level as candidate_rank,"
            + " (select caller_rank from ranks) as caller_rank from users u left join positions p"
            + " on p.id=u.position_id cross join ranks where u.status='ACTIVE' and u.id<>? and "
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
        .anyMatch(c -> ((Number) c.get("userId")).longValue() == target))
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
    jdbc.update(
        "insert into"
            + " ticket_steps(ticket_id,workflow_step_id,assignee_user_id,status,comment,step_order,started_at)"
            + " values(?,null,?,'PENDING',?,?,now())",
        ticketId,
        target,
        reason,
        order + 1);
    jdbc.update(
        "update tickets set current_version=current_version+1,updated_at=now() where id=?",
        ticketId);
    notifyUser(target, "TICKET_ASSIGNED", "Bạn được giao xử lý bước chuyển tiếp", ticketId);
    return detail(ticketId, actor, false);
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

  public List<Map<String, Object>> transferCandidates(long ticketId, long actor, String q) {
    assertCurrentAssignee(ticketId, actor);
    Long dept =
        jdbc.query(
            "select department_id from users where id=?",
            rs -> rs.next() ? (Long) rs.getObject(1) : null,
            actor);
    if (dept == null) return List.of();
    String like = q == null ? null : "%" + q + "%";
    return jdbc.queryForList(
        "select u.id as \"userId\",u.full_name as \"fullName\",u.department_id as"
            + " \"departmentId\",p.name as \"positionName\" from users u left join positions p on"
            + " p.id=u.position_id where u.status='ACTIVE' and u.id<>? and u.department_id=? and"
            + " (?::text is null or lower(u.full_name) like lower(?) or lower(u.username) like"
            + " lower(?)) order by u.full_name limit 100",
        actor,
        dept,
        q,
        like,
        like);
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
    return jdbc.queryForList(
        "with recursive managed(id) as (select id from departments where manager_user_id=? union"
            + " all select d.id from departments d join managed m on d.parent_id=m.id) select u.id"
            + " as \"userId\",u.full_name as \"fullName\",u.department_id as"
            + " \"departmentId\",p.name as \"positionName\",(select count(*) from ticket_steps"
            + " open_s where open_s.assignee_user_id=u.id and open_s.status='PENDING') as"
            + " \"openStepCount\" from users u left join positions p on p.id=u.position_id where"
            + " u.status='ACTIVE' and u.id<>? and u.department_id in(select id from managed) and"
            + " (?::text is null or lower(u.full_name) like lower(?) or lower(u.username) like"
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
    if (candidates.stream().noneMatch(c -> ((Number) c.get("userId")).longValue() == to))
      throw error(
          "MSG-100", "Người nhận ngoài đơn vị bạn phụ trách", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update(
        "update ticket_steps set assignee_user_id=?,started_at=now() where id=?",
        to,
        current.getFirst().get("id"));
    jdbc.update(
        "update tickets set current_version=current_version+1,updated_at=now() where id=?",
        ticketId);
    if (current.getFirst().get("assignee_user_id") instanceof Number old)
      notifyUser(
          old.longValue(), "REQUEST_DECIDED", "Bước xử lý đã được chuyển cho người khác", ticketId);
    notifyUser(to, "TICKET_ASSIGNED", "Bạn được giao xử lý một đơn", ticketId);
    return detail(ticketId, actor, false);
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
    if (hasPermission(actor, "TICKET_REASSIGN") || hasPermission(actor, "TICKET_CANCEL")) dashboard.put("requests", dashboardRequests(actor));
    if (hasPermission(actor, "TICKET_VIEW_DEPT")) {
      Map<String,Object> block = dashboardDepartment(actor, selectedDepartmentId);
      if (block != null) dashboard.put("department", block);
    } else if (selectedDepartmentId != null) throw error("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    if (hasPermission(actor, "TICKET_VIEW_ALL")) dashboard.put("tenant", dashboardTenant());
    if (hasPermission(actor, "TENANT_ADMIN")) {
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

  private Map<String,Object> dashboardRequests(long actor) {
    List<Map<String,Object>> items = new ArrayList<>();
    if (hasPermission(actor, "TICKET_REASSIGN")) for (Map<String,Object> row : transferRequests(actor, "PENDING")) {
      Map<String,Object> ticket = (Map<String,Object>) row.get("ticket"), requester = (Map<String,Object>) row.get("requester");
      items.add(Map.of("kind","TRANSFER","id",row.get("id"),"ticketId",ticket.get("id"),"ticketCode",Objects.toString(ticket.get("ticketCode"),""),"requesterName",Objects.toString(requester.get("fullName"),""),"createdAt",row.get("createdAt")));
    }
    if (hasPermission(actor, "TICKET_CANCEL")) for (Map<String,Object> row : cancelRequests(actor, "PENDING")) {
      Map<String,Object> ticket = (Map<String,Object>) row.get("ticket"), requester = (Map<String,Object>) row.get("requester");
      items.add(Map.of("kind","CANCEL","id",row.get("id"),"ticketId",ticket.get("id"),"ticketCode",Objects.toString(ticket.get("ticketCode"),""),"requesterName",Objects.toString(requester.get("fullName"),""),"createdAt",row.get("createdAt")));
    }
    items.sort(Comparator.comparing(x -> Objects.toString(x.get("createdAt"), "")));
    return Map.of("total", items.size(), "items", items.stream().limit(5).toList());
  }

  private Map<String,Object> dashboardTenant() {
    Map<String,Object> quota = ticketQuota();
    Map<String,Object> result = new LinkedHashMap<>();
    Long users = jdbc.queryForObject("select count(*) from users where status not in ('ANONYMIZED','INACTIVE')", Long.class);
    // Package limits live in the master registry; the user count comes from the tenant database.
    Object userLimit = masterJdbc.queryForObject("select coalesce((select p.max_users from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status='ACTIVE' order by s.start_date desc limit 1),(select p.max_users from public.service_packages p where p.id=t.package_id)) from public.tenants t where t.code=?", Object.class, com.doan.sflow.tenancy.TenantContext.current());
    Map<String,Object> userMetric = new LinkedHashMap<>(); userMetric.put("used", users == null ? 0 : users); userMetric.put("limit", userLimit); result.put("users", userMetric);
    result.put("departmentCount", jdbc.queryForObject("select count(*) from departments", Long.class));
    Map<String,Object> ticketMetric = new LinkedHashMap<>(); ticketMetric.put("used", quota.get("used")); ticketMetric.put("limit", quota.get("limit")); result.put("ticketsThisMonth", ticketMetric);
    result.put("publishedForms", jdbc.queryForObject("select count(*) from form_templates where status='PUBLISHED'", Long.class));
    return result;
  }

  private Map<String,Object> dashboardConfigWarnings(long actor) {
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("unresolvedTickets", jdbc.queryForList("select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\",coalesce(s.step_name,w.name,'') as \"stepName\" from ticket_steps s join tickets t on t.id=s.ticket_id left join workflow_steps w on w.id=s.workflow_step_id where t.status='PENDING' and s.status='PENDING' and s.assignee_user_id=? and s.created_from='ADMIN_FALLBACK' order by t.created_at limit 100", actor));
    result.put("workflowsMissingRule", jdbc.queryForList("select distinct w.id as \"workflowId\",w.name as \"workflowName\" from workflows w join workflow_steps s on s.workflow_id=w.id where w.status='ACTIVE' and s.step_type='APPROVAL' and s.assignment_type in ('ROLE','DEPARTMENT_HEAD','DIRECT_MANAGER','SUBMITTER_DEPT_HEAD') and s.assignment_strategy is null order by w.name"));
    Map<String,Object> quota = ticketQuota(); Object limit = quota.get("limit"); long used = ((Number)quota.get("used")).longValue();
    List<Map<String,Object>> exceeded = limit instanceof Number n && used > n.longValue() ? List.of(Map.of("key","maxTicketsPerMonth","used",used,"limit",n.longValue())) : List.of();
    result.put("quotaExceeded", exceeded);
    result.put("setup", List.of(
        Map.of("key","levels","done",count("select count(*) from org_levels") > 1),
        Map.of("key","departments","done",count("select count(*) from departments") > 1),
        Map.of("key","positions","done",count("select count(*) from positions") > 0),
        Map.of("key","forms","done",count("select count(*) from form_templates where status='PUBLISHED'") > 0),
        Map.of("key","workflows","done",count("select count(*) from workflows where status='ACTIVE'") > 0),
        Map.of("key","users","done",count("select count(*) from users where status not in ('ANONYMIZED','INACTIVE')") > 1)));
    return result;
  }

  private long count(String sql) { Long value = jdbc.queryForObject(sql, Long.class); return value == null ? 0 : value; }

  private boolean reportModuleEnabled() {
    Boolean enabled = masterJdbc.queryForObject("select coalesce((select (p.features_json::jsonb->>'report')::boolean from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status='ACTIVE' order by s.start_date desc limit 1),(select coalesce((p.features_json::jsonb->>'report')::boolean,false) from public.service_packages p where p.id=t.package_id),false) from public.tenants t where t.code=?", Boolean.class, com.doan.sflow.tenancy.TenantContext.current());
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

  public Map<String, Object> reportProcessingTime(long actor, Map<String, String> filters) {
    return reportProcessingTime(actor, filters, true);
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

  private Map<String, Object> reportProcessingTime(
      long actor, Map<String, String> filters, boolean requireView) {
    requireReportScope(actor, requireView);
    if (!reportModuleEnabled()) throw error("MSG-30", "Gói dịch vụ chưa bật mô-đun báo cáo", HttpStatus.FORBIDDEN);
    validateReportDates(filters);
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL");
    String departmentIds = filters.get("departmentId"), formCodes = filters.get("formCode");
    validateReportDepartments(actor, departmentIds, all);
    String cte = reportCte(actor, departmentIds, all);
    String ticketWhere = " where t.status<>'DRAFT' and " + (all ? "true" : "u.department_id in (select id from managed)")
        + " and (?::text is null or u.department_id in (select id from dept_scope))"
        + " and (?::text is null or f.form_code=any(string_to_array(?, ',')))";
    Object[] ticketArgs = {actor, departmentIds, departmentIds, departmentIds, formCodes, formCodes};
    String ticketFrom = " from tickets t join users u on u.id=t.submitter_id left join form_templates f on f.id=t.form_id";
    String dateRange = " and t.completed_at::date>=?::date and t.completed_at::date<=?::date";
    List<Object> summaryArgs = new ArrayList<>(Arrays.asList(ticketArgs)); summaryArgs.add(filters.get("from")); summaryArgs.add(filters.get("to"));
    Map<String,Object> summaryRow = jdbc.queryForMap(cte + " select count(*) as \"completedCount\",round(avg(extract(epoch from (t.completed_at-t.submitted_at))/3600)::numeric,1) as \"avgTicketHours\",round(100.0*count(*) filter(where t.status='REJECTED')/nullif(count(*),0),1) as \"rejectRate\",round(100.0*count(*) filter(where t.revision_count>0)/nullif(count(*),0),1) as \"revisionRate\"" + ticketFrom + ticketWhere + " and t.completed_at is not null" + dateRange, summaryArgs.toArray());
    List<Object> assigneeArgs = new ArrayList<>(Arrays.asList(ticketArgs)); assigneeArgs.add(filters.get("from")); assigneeArgs.add(filters.get("to"));
    List<Map<String,Object>> byAssignee = jdbc.queryForList(cte + " select a.id as \"userId\",a.full_name as \"fullName\",d.name as \"departmentName\",count(*) as \"stepCount\",round(avg(extract(epoch from (s.completed_at-s.started_at))/3600)::numeric,1) as \"avgHoldHours\",count(*) filter(where s.due_date is not null and s.completed_at>s.due_date) as \"overdueCount\",round(100.0*count(*) filter(where s.due_date is not null and s.completed_at>s.due_date)/nullif(count(*),0),1) as \"overdueRate\",coalesce(array_agg(distinct delegator.full_name) filter(where delegator.id is not null),'{}') as \"onBehalfOf\"" + ticketFrom + " join ticket_steps s on s.ticket_id=t.id join users a on a.id=s.assignee_user_id left join departments d on d.id=a.department_id left join users delegator on delegator.id=s.delegated_from_user_id" + ticketWhere + " and s.status='COMPLETED' and s.started_at is not null and s.completed_at::date>=?::date and s.completed_at::date<=?::date group by a.id,a.full_name,d.name order by \"overdueRate\" desc,\"stepCount\" desc", assigneeArgs.toArray());
    for (Map<String,Object> row : byAssignee) row.put("onBehalfOf", sqlArrayValues(row.get("onBehalfOf")));
    List<Object> distributionArgs = new ArrayList<>(Arrays.asList(ticketArgs)); distributionArgs.add(filters.get("from")); distributionArgs.add(filters.get("to"));
    List<Map<String,Object>> distribution = jdbc.queryForList(cte + " select b.bucket,count(t.id) as count from (values ('UNDER_1D',1),('D1_TO_3',2),('D3_TO_7',3),('OVER_7D',4)) b(bucket,ord) left join (select t.id,case when t.completed_at-t.submitted_at<interval '1 day' then 'UNDER_1D' when t.completed_at-t.submitted_at<interval '3 days' then 'D1_TO_3' when t.completed_at-t.submitted_at<interval '7 days' then 'D3_TO_7' else 'OVER_7D' end as bucket" + ticketFrom + ticketWhere + " and t.completed_at is not null" + dateRange + ") t on t.bucket=b.bucket group by b.bucket,b.ord order by b.ord", distributionArgs.toArray());
    List<Map<String,Object>> forms = jdbc.queryForList("select form_code as \"formCode\",name as \"formName\",id as \"formId\",category_id as \"categoryId\" from form_templates where status='PUBLISHED' order by name");
    return Map.of("summary", summaryRow, "byAssignee", byAssignee, "distribution", distribution,
        "options", Map.of("forms", forms));
  }

  private List<String> sqlArrayValues(Object value) {
    if (!(value instanceof java.sql.Array array)) return List.of();
    try { Object raw = array.getArray(); return raw instanceof Object[] values ? Arrays.stream(values).map(Objects::toString).toList() : List.of(); }
    catch (java.sql.SQLException ex) { return List.of(); }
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

  public byte[] exportProcessingReport(long actor, Map<String, String> filters) {
    Map<String, Object> report = reportProcessingTime(actor, filters, false);
    Map<String,Object> summary = (Map<String,Object>) report.get("summary");
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put("Tổng hợp", List.of(List.of("avgTicketHours", "completedCount", "rejectRate", "revisionRate"), Arrays.asList(summary.get("avgTicketHours"), summary.get("completedCount"), summary.get("rejectRate"), summary.get("revisionRate"))));
    sheets.put("Theo người xử lý", table((List<Map<String,Object>>) report.get("byAssignee"), "userId:Mã", "fullName:Họ và tên", "departmentName:Đơn vị", "stepCount:Số bước", "avgHoldHours:Giờ giữ TB", "overdueCount:Quá hạn", "overdueRate:Tỉ lệ quá hạn", "onBehalfOf:Thay mặt"));
    sheets.put("Phân bố", table((List<Map<String,Object>>) report.get("distribution"), "bucket:Khoảng", "count:Số lượng"));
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

  @Transactional
  public Map<String, Object> requestCancel(long ticketId, long actor, String reason) {
    Map<String, Object> t = owned(ticketId, actor);
    if (!"PENDING".equals(t.get("status")))
      throw error("MSG-34", "Chỉ đề nghị huỷ đơn đang xử lý", HttpStatus.CONFLICT);
    if (reason == null || reason.trim().length() < 5 || reason.length() > 2000)
      throw error("MSG-58", "Lý do phải dài từ 5 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
    Integer handled =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=? and action_at is not null",
            Integer.class,
            ticketId);
    if (handled == null || handled == 0)
      throw error(
          "MSG-114",
          "Đơn chưa được xử lý bước nào; hãy thu hồi đơn",
          HttpStatus.UNPROCESSABLE_ENTITY);
    Integer exists =
        jdbc.queryForObject(
            "select count(*) from cancel_requests where ticket_id=? and status='PENDING'",
            Integer.class,
            ticketId);
    if (exists != null && exists > 0)
      throw error("MSG-102", "Đã có đề nghị huỷ đang chờ", HttpStatus.UNPROCESSABLE_ENTITY);
    Long id =
        jdbc.queryForObject(
            "insert into cancel_requests(ticket_id,requester_id,reason) values(?,?,?) returning id",
            Long.class,
            ticketId,
            actor,
            reason.trim());
    List<Long> holders =
        jdbc.query(
            "select assignee_user_id from ticket_steps where ticket_id=? and status='PENDING' order"
                + " by step_order limit 1",
            (rs, n) -> {
              long x = rs.getLong(1);
              return rs.wasNull() ? null : x;
            },
            ticketId);
    if (!holders.isEmpty() && holders.getFirst() != null)
      notifyUser(
          holders.getFirst(), "CANCEL_REQUESTED", "Có đề nghị huỷ đơn cần quyết định", ticketId);
    return one(
        "select id,ticket_id as \"ticketId\",requester_id as"
            + " \"requesterId\",reason,status,created_at as \"createdAt\" from cancel_requests"
            + " where id=?",
        id);
  }

  public List<Map<String, Object>> cancelRequests(long actor, String status) {
    if (!hasPermission(actor, "TICKET_CANCEL"))
      throw error("MSG-30", "Thiếu quyền TICKET_CANCEL", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select cr.id,cr.ticket_id as \"ticketId\",t.ticket_code as \"ticketCode\",cr.requester_id"
            + " as \"requesterId\",u.full_name as"
            + " \"requesterName\",cr.reason,cr.status,cr.created_at as \"createdAt\",cr.decided_by"
            + " as \"decidedBy\",cr.decided_at as \"decidedAt\",cr.decision_note as \"decisionNote\" from cancel_requests cr join"
            + " tickets t on t.id=cr.ticket_id join users u on u.id=cr.requester_id where (?::text"
            + " is null or cr.status = any(string_to_array(?, ','))) and exists(select 1 from ticket_steps s where"
            + " s.ticket_id=t.id and s.assignee_user_id=? and s.status='PENDING' and s.step_order=(select min(cs.step_order) from ticket_steps cs where cs.ticket_id=t.id and cs.status='PENDING')) order by"
            + " cr.created_at",
        status,
        status,
        actor);
    return requestRows(rows, false, actor);
  }

  private List<Map<String, Object>> requestRows(List<Map<String, Object>> raw, boolean transfer, long actor) {
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> source : raw) {
      long ticketId = ((Number) source.get("ticketId")).longValue();
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", source.get("id"));
      row.put("ticket", jdbc.queryForMap("select t.id,t.ticket_code as \"ticketCode\",f.name as \"formName\" from tickets t join form_templates f on f.id=t.form_id where t.id=?", ticketId));
      row.put("requester", userPerson(((Number) source.get("requesterId")).longValue()));
      row.put("reason", Objects.toString(source.get("reason"), ""));
      row.put("createdAt", source.get("createdAt")); row.put("status", source.get("status"));
      Object decidedId = source.get("decidedBy");
      row.put("decidedBy", decidedId == null ? null : userPerson(((Number) decidedId).longValue()));
      row.put("decisionNote", source.get("decisionNote")); row.put("decidedAt", source.get("decidedAt"));
      if (transfer) {
        long stepId = ((Number) source.get("ticketStepId")).longValue();
        row.put("step", jdbc.queryForMap("select s.id,s.step_order as \"stepNo\",coalesce(s.step_name,w.name,'') as \"stepName\" from ticket_steps s left join workflow_steps w on w.id=s.workflow_step_id where s.id=?", stepId));
        Object proposedId = source.get("targetUserId");
        if (proposedId == null) row.put("proposedUser", null);
        else row.put("proposedUser", jdbc.queryForMap("select u.id,u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\",d.name as \"departmentName\",p.name as \"positionName\",(select count(*) from ticket_steps ts where ts.assignee_user_id=u.id and ts.status='PENDING') as \"openStepCount\" from users u left join departments d on d.id=u.department_id left join positions p on p.id=u.position_id where u.id=?", proposedId));
        Object assignedId = source.get("assignedUserId");
        row.put("assignedUser", assignedId == null ? null : userPerson(((Number) assignedId).longValue()));
      } else {
        Integer processed = jdbc.queryForObject("select count(*) from ticket_steps where ticket_id=? and status='COMPLETED'", Integer.class, ticketId);
        Integer total = jdbc.queryForObject("select count(*) from ticket_steps where ticket_id=?", Integer.class, ticketId);
        Integer holderStep = jdbc.query("select step_order from ticket_steps where ticket_id=? and assignee_user_id=? and status='PENDING' order by step_order limit 1", rs -> rs.next() ? rs.getInt(1) : null, ticketId, actor);
        int completed = processed == null ? 0 : processed;
        row.put("processedSteps", completed); row.put("remainingSteps", Math.max(0, (total == null ? 0 : total) - completed));
        row.put("holderStepNo", holderStep);
      }
      result.add(row);
    }
    return result;
  }

  private Map<String, Object> userPerson(long id) {
    return jdbc.queryForMap("select id,full_name as \"fullName\",avatar_url as \"avatarUrl\" from users where id=?", id);
  }

  @Transactional
  public Map<String, Object> decideCancel(
      long requestId, long actor, boolean approve, String note) {
    Map<String, Object> r =
        lockOne(
            "select id,ticket_id,requester_id,status from cancel_requests where id=? for update",
            requestId);
    if (!"PENDING".equals(r.get("status")))
      throw error("MSG-105", "Đề nghị đã được quyết định", HttpStatus.CONFLICT);
    long ticket = ((Number) r.get("ticket_id")).longValue();
    List<Long> holders =
        jdbc.query(
            "select assignee_user_id from ticket_steps where ticket_id=? and status='PENDING' order"
                + " by step_order limit 1 for update",
            (rs, n) -> {
              long x = rs.getLong(1);
              return rs.wasNull() ? null : x;
            },
            ticket);
    if (holders.isEmpty() || holders.getFirst() == null || holders.getFirst() != actor)
      throw error("MSG-30", "Chỉ người đang giữ bước mới được quyết định", HttpStatus.FORBIDDEN);
    if (!approve && (note == null || note.trim().length() < 5 || note.length() > 2000))
      throw error("MSG-58", "Lý do từ chối phải dài từ 5 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
    String state = approve ? "APPROVED" : "REJECTED";
    jdbc.update(
        "update cancel_requests set status=?,decision_note=?,decided_by=?,decided_at=now() where"
            + " id=?",
        state,
        note,
        actor,
        requestId);
    if (approve) {
      jdbc.update("update tickets set status='CANCELLED',updated_at=now() where id=?", ticket);
      jdbc.update(
          "update ticket_steps set status='SKIPPED' where ticket_id=? and status='PENDING'",
          ticket);
    }
    long requester = ((Number) r.get("requester_id")).longValue();
    notifyUser(
        requester,
        "REQUEST_DECIDED",
        approve
            ? "Đề nghị huỷ đã được chấp thuận"
            : "Đề nghị huỷ bị từ chối" + (note == null ? "" : ": " + note),
        ticket);
    return one(
        "select id,ticket_id as \"ticketId\",requester_id as"
            + " \"requesterId\",reason,status,decision_note as \"decisionNote\",decided_by as"
            + " \"decidedBy\",decided_at as \"decidedAt\" from cancel_requests where id=?",
        requestId);
  }

  @Transactional
  public Map<String, Object> requestTransfer(
      long ticketId, long actor, Long target, String reason) {
    Map<String, Object> t = detail(ticketId, actor, false);
    if (reason == null || reason.trim().length() < 5 || reason.length() > 2000)
      throw error("MSG-58", "Lý do phải dài từ 5 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select id,assignee_user_id from ticket_steps where ticket_id=? and status='PENDING'"
                + " order by step_order limit 1 for update",
            ticketId);
    if (steps.isEmpty()
        || !(steps.getFirst().get("assignee_user_id") instanceof Number n)
        || n.longValue() != actor)
      throw error("MSG-30", "Bạn không được giao bước hiện tại", HttpStatus.FORBIDDEN);
    Long step = ((Number) steps.getFirst().get("id")).longValue();
    Integer exists =
        jdbc.queryForObject(
            "select count(*) from transfer_requests where ticket_step_id=? and status='PENDING'",
            Integer.class,
            step);
    if (exists != null && exists > 0)
      throw error(
          "MSG-115", "Đã có đề nghị chuyển việc cho bước này", HttpStatus.UNPROCESSABLE_ENTITY);
    Long dept =
        jdbc.query(
            "select department_id from users where id=?",
            rs -> rs.next() ? (Long) rs.getObject(1) : null,
            actor);
    Long manager =
        dept == null
            ? null
            : jdbc.query(
                "select manager_user_id from departments where id=?",
                rs -> rs.next() ? (Long) rs.getObject(1) : null,
                dept);
    if (dept == null || manager == null)
      throw error("MSG-103", "Đơn vị chưa có trưởng đơn vị", HttpStatus.UNPROCESSABLE_ENTITY);
    if (target != null) {
      Long targetDept =
          jdbc.query(
              "select department_id from users where id=? and status='ACTIVE'",
              rs -> rs.next() ? (Long) rs.getObject(1) : null,
              target);
      if (targetDept == null || !dept.equals(targetDept))
        throw error(
            "MSG-100", "Người nhận phải thuộc cùng đơn vị", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    Long requestId =
        jdbc.queryForObject(
            "insert into transfer_requests(ticket_step_id,requester_id,target_user_id,reason)"
                + " values(?,?,?,?) returning id",
            Long.class,
            step,
            actor,
            target,
            reason.trim());
    notifyUser(manager, "TRANSFER_REQUESTED", "Có đề nghị chuyển việc cần quyết định", ticketId);
    return one(
        "select id,ticket_step_id as \"ticketStepId\",requester_id as"
            + " \"requesterId\",target_user_id as \"targetUserId\",reason,status,created_at as"
            + " \"createdAt\" from transfer_requests where id=?",
        requestId);
  }

  public List<Map<String, Object>> transferRequests(long actor, String status) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select r.id,r.ticket_step_id as \"ticketStepId\",s.ticket_id as \"ticketId\",t.ticket_code"
            + " as \"ticketCode\",r.requester_id as \"requesterId\",u.full_name as"
            + " \"requesterName\",r.target_user_id as"
            + " \"targetUserId\",r.assigned_user_id as \"assignedUserId\",r.decided_by as \"decidedBy\",r.decided_at as \"decidedAt\",r.reason,r.status,r.created_at as \"createdAt\",r.decision_note as"
            + " \"decisionNote\" from transfer_requests r join ticket_steps s on"
            + " s.id=r.ticket_step_id join tickets t on t.id=s.ticket_id join users u on"
            + " u.id=r.requester_id join users requester on requester.id=r.requester_id where"
            + " (?::text is null or r.status = any(string_to_array(?, ','))) and ?=(with recursive chain(id,parent_id,manager_user_id,depth) as (select d.id,d.parent_id,d.manager_user_id,0 from departments d join users requester on requester.department_id=d.id where requester.id=r.requester_id union all select p.id,p.parent_id,p.manager_user_id,c.depth+1 from departments p join chain c on p.id=c.parent_id) select manager_user_id from chain where manager_user_id is not null order by depth limit 1) order by r.created_at",
        status,
        status,
        actor);
    return requestRows(rows, true, actor);
  }

  @Transactional
  public Map<String, Object> decideTransfer(
      long requestId, long actor, Long assignedUser, String note, boolean approve) {
    Map<String, Object> r =
        lockOne(
            "select r.id,r.ticket_step_id,r.requester_id,r.target_user_id,r.status,s.ticket_id from"
                + " transfer_requests r join ticket_steps s on s.id=r.ticket_step_id where r.id=?"
                + " for update",
            requestId);
    if (!"PENDING".equals(r.get("status")))
      throw error("MSG-105", "Đề nghị đã được quyết định", HttpStatus.CONFLICT);
    long step = ((Number) r.get("ticket_step_id")).longValue(),
        ticket = ((Number) r.get("ticket_id")).longValue();
    Long requester = ((Number) r.get("requester_id")).longValue();
    Long to =
        assignedUser != null
            ? assignedUser
            : (r.get("target_user_id") instanceof Number n ? n.longValue() : null);
    if (approve) {
      if (to == null)
        throw error("MSG-58", "toUserId bắt buộc khi chấp thuận", HttpStatus.BAD_REQUEST);
      Long targetDept =
          jdbc.query(
              "select department_id from users where id=? and status='ACTIVE'",
              rs -> rs.next() ? (Long) rs.getObject(1) : null,
              to);
      Long requesterDept =
          jdbc.query(
              "select department_id from users where id=?",
              rs -> rs.next() ? (Long) rs.getObject(1) : null,
              requester);
      Boolean manager =
          jdbc.queryForObject(
              "with recursive managed(id) as (select id from departments where manager_user_id=?"
                  + " union all select d.id from departments d join managed m on d.parent_id=m.id)"
                  + " select exists(select 1 from managed where id=? )",
              Boolean.class,
              actor,
              requesterDept);
      Boolean targetInScope =
          jdbc.queryForObject(
              "with recursive managed(id) as (select id from departments where manager_user_id=?"
                  + " union all select d.id from departments d join managed m on d.parent_id=m.id)"
                  + " select exists(select 1 from managed where id=? )",
              Boolean.class,
              actor,
              targetDept);
      if (!Boolean.TRUE.equals(manager) || !Boolean.TRUE.equals(targetInScope))
        throw error(
            "MSG-100",
            "Người nhận phải thuộc đơn vị do bạn phụ trách",
            HttpStatus.UNPROCESSABLE_ENTITY);
      jdbc.update(
          "update ticket_steps set assignee_user_id=? where id=? and status='PENDING'", to, step);
      jdbc.update(
          "update transfer_requests set"
              + " status='APPROVED',assigned_user_id=?,decided_by=?,decision_note=?,decided_at=now()"
              + " where id=?",
          to,
          actor,
          note,
          requestId);
      notifyUser(to, "TICKET_ASSIGNED", "Bạn được giao xử lý một đơn", ticket);
    } else {
      if (note == null || note.trim().length() < 5 || note.length() > 2000)
        throw error("MSG-58", "Lý do từ chối phải dài từ 5 đến 2000 ký tự", HttpStatus.BAD_REQUEST);
      jdbc.update(
          "update transfer_requests set"
              + " status='REJECTED',decided_by=?,decision_note=?,decided_at=now() where id=?",
          actor,
          note.trim(),
          requestId);
    }
    notifyUser(
        requester,
        "REQUEST_DECIDED",
        approve
            ? "Đề nghị chuyển việc đã được chấp thuận"
            : "Đề nghị chuyển việc bị từ chối" + (note == null ? "" : ": " + note),
        ticket);
    return one(
        "select id,ticket_step_id as \"ticketStepId\",requester_id as"
            + " \"requesterId\",target_user_id as \"targetUserId\",assigned_user_id as"
            + " \"assignedUserId\",reason,status,decision_note as \"decisionNote\",decided_by as"
            + " \"decidedBy\",decided_at as \"decidedAt\" from transfer_requests where id=?",
        requestId);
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
        "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.description,f.category_id as \"categoryId\",fc.name as \"categoryName\",f.current_version as version,(select count(*) from form_fields ff where ff.form_id=f.id) as \"fieldCount\",greatest(1,ceil((select coalesce(sum(case ff.field_type when 'TEXT' then 0.3 when 'TEXTAREA' then 1.0 when 'NUMBER' then 0.2 when 'DATE' then 0.3 when 'SELECT' then 0.2 when 'CHECKBOX' then 0.2 when 'FILE' then 1.0 else 0 end),0) from form_fields ff where ff.form_id=f.id))::integer as \"estimatedMinutes\",(select count(*) from tickets t where t.form_id=f.id and t.submitter_id=? and t.status<>'DRAFT') as \"myTicketCount\" from form_templates f left join form_categories fc on fc.id=f.category_id where f.status='PUBLISHED' and exists(select 1 from workflows w where w.form_id=f.id and w.status='PUBLISHED') and (?::text is null or f.name ilike ? or f.description ilike ?) and (?::bigint is null or f.category_id=?) order by f.name,f.id",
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
        "select coalesce((select p.package_name from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status='ACTIVE' order by s.start_date desc limit 1),(select p.package_name from public.service_packages p where p.id=t.package_id)) as \"packageName\",coalesce((select p.max_tickets_per_month from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status='ACTIVE' order by s.start_date desc limit 1),(select p.max_tickets_per_month from public.service_packages p where p.id=t.package_id)) as \"limit\" from public.tenants t where t.code=?",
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
    jdbc.update(
        "delete from transfer_requests where ticket_step_id in (select id from ticket_steps where"
            + " ticket_id=?)",
        id);
    jdbc.update("delete from ticket_steps where ticket_id=?", id);
    jdbc.update("update tickets set status='RECALLED',updated_at=now() where id=?", id);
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
        "Đơn đang hiệu chỉnh đã được huỷ",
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
      notifyUser(assignee, "TICKET_ASSIGNED", "Đơn đã được gửi lại sau hiệu chỉnh", id);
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
            "TRANSFER_REQUESTED",
            "CANCEL_REQUESTED",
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
                + " '/tickets/'||coalesce(t.ticket_code,n.reference_id::text) else null end as"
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
                + " '/tickets/'||coalesce(t.ticket_code,n.reference_id::text) else null end as"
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
    Map<String, Object> t =
        one(
            "select"
                + " id,ticket_code,form_id,form_version_id,submitter_id,status,data,priority,submitted_at,completed_at,created_at,updated_at,current_version,revision_count,submission_round"
                + " from tickets where id=?",
            id);
    if (enforceOwner && ((Number) t.get("submitter_id")).longValue() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    t.put(
        "steps",
        frontendSteps(id));
    t.put(
        "attachments",
        frontendAttachments(id));
    addFrontendDetail(t, actor);
    return t;
  }

  private List<Map<String, Object>> frontendSteps(long ticketId) {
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
      step.put("status", switch (status) { case "COMPLETED" -> "DONE"; case "PENDING" -> Objects.equals(firstPending, ((Number) row.get("step_order")).intValue()) ? "IN_PROGRESS" : "WAITING"; case "FORWARDED" -> "FORWARDED"; default -> "SKIPPED"; });
      step.put("assignee", person(row.get("assignee_user_id"), row.get("assignee_name"), row.get("assignee_avatar")));
      step.put("delegatedFrom", person(row.get("delegated_from_user_id"), row.get("delegated_name"), row.get("delegated_avatar")));
      Object rule = row.get("assigned_by_rule");
      step.put("assignedByRule", Set.of("ROUND_ROBIN", "LOAD_BALANCING", "QUEUE", "MANUAL").contains(rule) ? rule : null);
      Object from = row.get("created_from");
      step.put("createdFrom", Set.of("RULE", "MANUAL_FORWARD", "DELEGATION").contains(from) ? from : "RULE");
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

  private void addFrontendDetail(Map<String, Object> t, long actor) {
    long formId = ((Number) t.get("form_id")).longValue();
    long userId = ((Number) t.get("submitter_id")).longValue();
    Map<String, Object> form = jdbc.queryForMap(
        "select f.id,f.form_code as \"formCode\",f.name as \"formName\",t.form_version_id as version from form_templates f cross join tickets t where f.id=? and t.id=?",
        formId, t.get("id"));
    form.put("archiveReason", null);
    t.put("form", form);
    Map<String, Object> creator = jdbc.queryForMap(
        "select u.id,u.full_name as \"fullName\",u.avatar_url as \"avatarUrl\",d.name as \"departmentName\",p.name as \"positionName\" from users u left join departments d on d.id=u.department_id left join positions p on p.id=u.position_id where u.id=?",
        userId);
    t.put("creator", creator);
    t.put("ticketCode", t.get("ticket_code"));
    t.put("priority", priority(t.get("priority")));
    t.put("version", t.get("current_version"));
    t.put("revisionCount", t.get("revision_count"));
    t.put("submissionRound", t.get("submission_round"));
    t.put("createdAt", t.get("created_at"));
    t.put("updatedAt", t.get("updated_at"));
    t.put("submittedAt", t.get("submitted_at"));
    t.put("completedAt", t.get("completed_at"));
    t.put("values", decodeJson(t.get("data")));
    Object previous = jdbc.query(
        "select submitted_values from ticket_submission_history where ticket_id=? and submission_round=?",
        rs -> rs.next() ? decodeJson(rs.getObject(1)) : null, t.get("id"), Math.max(0, ((Number) t.get("submission_round")).intValue() - 1));
    t.put("previousValues", previous);
    t.put("fields", frontendFormFields(formId));
    List<Map<String, Object>> steps = (List<Map<String, Object>>) t.get("steps");
    Map<String, Object> current = steps.stream().filter(s -> "IN_PROGRESS".equals(s.get("status"))).findFirst().orElse(null);
    t.put("currentStepId", current == null ? null : current.get("id"));
    List<Map<String, Object>> pending = jdbc.queryForList(
        "select cr.reason,u.full_name,cr.created_at from cancel_requests cr join users u on u.id=cr.requester_id where cr.ticket_id=? and cr.status='PENDING' order by cr.created_at desc limit 1", t.get("id"));
    List<Map<String, Object>> transfer = jdbc.queryForList(
        "select 1 from transfer_requests r join ticket_steps s on s.id=r.ticket_step_id where s.ticket_id=? and r.status='PENDING' limit 1", t.get("id"));
    Map<String, Object> pendingRequests = new LinkedHashMap<>();
    pendingRequests.put("cancelRequest", pending.isEmpty() ? null : Map.of("requesterName", pending.getFirst().get("full_name"), "createdAt", pending.getFirst().get("created_at")));
    pendingRequests.put("transferRequest", !transfer.isEmpty());
    t.put("pendingRequests", pendingRequests);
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
        if (hasPermission(actor, "TICKET_APPROVE")) actions.addAll(List.of("APPROVE", "REJECT", "REQUEST_REVISION"));
        if (hasPermission(actor, "TICKET_PROCESS")) actions.add("APPROVE");
        if (hasPermission(actor, "TICKET_FORWARD")) actions.add("FORWARD");
        if (hasPermission(actor, "TICKET_REASSIGN")) actions.add("REASSIGN");
        if (hasPermission(actor, "TICKET_REASSIGN")) actions.add("TRANSFER_REQUEST");
      }
    }
    if ("DRAFT".equals(status) || "RECALLED".equals(status)) actions.add("RESUBMIT");
    if ("REVISION_REQUESTED".equals(status)) actions.add("RESUBMIT");
    if ("PENDING".equals(status) && ((Number) t.get("submitter_id")).longValue() == actor) actions.add("CANCEL_REQUEST");
    if (("PENDING".equals(status) && ((Number) t.get("submitter_id")).longValue() == actor) || "DRAFT".equals(status)) actions.add("ADD_ATTACHMENT");
    return actions;
  }

  public Map<String, Object> get(long id, long actor) {
    Map<String, Object> t = detail(id, actor, false);
    boolean owner = ((Number) t.get("submitter_id")).longValue() == actor;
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
            "select s.id,s.assignee_user_id,s.step_order,w.step_type from ticket_steps s left join"
                + " workflow_steps w on w.id=s.workflow_step_id where s.ticket_id=? and"
                + " s.status='PENDING' order by s.step_order,s.id limit 1 for update of s",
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
    String ticketStatus;
    boolean revision = "REVISION_REQUESTED".equals(action);
    int revisions = ((Number) t.get("revision_count")).intValue();
    if (revision && revisions >= 3) {
      ticketStatus = "REJECTED";
      jdbc.update(
          "update ticket_steps set status='COMPLETED',comment=?,action_at=now(),completed_at=now()"
              + " where id=?",
          comment,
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
          "update ticket_steps set status='SKIPPED' where ticket_id=? and status='PENDING' and"
              + " id<>?",
          id,
          stepId);
    } else {
      jdbc.update(
          "update ticket_steps set status='COMPLETED',comment=?,action_at=now(),completed_at=now()"
              + " where id=?",
          comment,
          stepId);
      Integer remaining =
          jdbc.queryForObject(
              "select count(*) from ticket_steps where ticket_id=? and status='PENDING'",
              Integer.class,
              id);
      ticketStatus = remaining != null && remaining > 0 ? "PENDING" : "APPROVED";
    }
    if (revision && revisions < 3)
      jdbc.update(
          "update tickets set status=?,revision_count=revision_count+1,updated_at=now() where id=?",
          ticketStatus,
          id);
    else jdbc.update("update tickets set status=?,updated_at=now() where id=?", ticketStatus, id);
    long submitter = ((Number) t.get("submitter_id")).longValue();
    if (!"PENDING".equals(ticketStatus)) {
      String notificationType =
          "REVISION_REQUESTED".equals(ticketStatus) ? "TICKET_REVISION" : "TICKET_" + ticketStatus;
      notifyUser(
          submitter, notificationType, "Đơn của bạn đã chuyển sang trạng thái " + ticketStatus, id);
    } else {
      List<Long> next =
          jdbc.query(
              "select assignee_user_id from ticket_steps where ticket_id=? and status='PENDING'"
                  + " order by step_order,id limit 1",
              (rs, i) -> {
                long v = rs.getLong(1);
                return rs.wasNull() ? null : v;
              },
              id);
      if (!next.isEmpty() && next.getFirst() != null)
        notifyUser(next.getFirst(), "TICKET_ASSIGNED", "Có bước tiếp theo đang chờ bạn xử lý", id);
    }
    return detail(id, actor, false);
  }

  public List<Map<String, Object>> timeline(long id, long actor) {
    detail(id, actor, false);
    return jdbc.queryForList(
        "select id,workflow_step_id as \"workflowStepId\",assignee_user_id as"
            + " \"assigneeUserId\",status,comment,action_at as \"actionAt\",step_order as"
            + " \"stepOrder\" from ticket_steps where ticket_id=? order by step_order,id",
        id);
  }

  private Map<String, Object> owned(long id, long actor) {
    Map<String, Object> t =
        one(
            "select id,form_id,form_version_id,submitter_id,status,data,current_version,priority from tickets where id=?",
            id);
    if (((Number) t.get("submitter_id")).longValue() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return t;
  }

  private Long firstWorkflow(long form) {
    List<Long> r =
        jdbc.query(
            "select id from workflows where form_id=? and status='PUBLISHED' order by id limit 1",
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
                "select ur.user_id from user_roles ur join users u on u.id=ur.user_id where"
                    + " ur.role_id=? and u.status='ACTIVE' order by ur.user_id",
                (rs, i) -> rs.getLong(1),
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
        + " and (?::bigint is null or exists(select 1 from ticket_steps hs where hs.ticket_id=t.id and hs.assignee_user_id=? and hs.status in ('DONE','COMPLETED') and (?::date is null or (hs.completed_at at time zone 'Asia/Ho_Chi_Minh')::date>=?::date) and (?::date is null or (hs.completed_at at time zone 'Asia/Ho_Chi_Minh')::date<=?::date)))"
        + " and (?::date is null or (t.completed_at at time zone 'Asia/Ho_Chi_Minh')::date>=?::date)"
        + " and (?::date is null or (t.completed_at at time zone 'Asia/Ho_Chi_Minh')::date<=?::date)"
        + " and (?::text is null or case when t.completed_at is null or t.submitted_at is null then null when t.completed_at-t.submitted_at<interval '1 day' then 'UNDER_1D' when t.completed_at-t.submitted_at<interval '3 days' then 'D1_TO_3' when t.completed_at-t.submitted_at<interval '7 days' then 'D3_TO_7' else 'OVER_7D' end=?)"
        + " and (?::text is null or exists(with recursive scope(id) as (select unnest(string_to_array(?, ',')::bigint[]) union all select d.id from departments d join scope s on d.parent_id=s.id) select 1 from scope where id=(select u.department_id from users u where u.id=t.submitter_id)))";
  }

  private Object[] listFilterArgs(Map<String,String> f) {
    return new Object[] {f.get("categoryId"),f.get("categoryId"),f.get("formId"),f.get("formId"),
        f.get("submittedFrom"),f.get("submittedFrom"),f.get("submittedTo"),f.get("submittedTo"),
        f.get("overdueOnly"),f.get("handledBy"),f.get("handledBy"),f.get("handledFrom"),f.get("handledFrom"),f.get("handledTo"),f.get("handledTo"),
        f.get("completedFrom"),f.get("completedFrom"),f.get("completedTo"),f.get("completedTo"),f.get("duration"),f.get("duration"),f.get("departmentId"),f.get("departmentId")};
  }

  private void validateListFilters(Map<String,String> f) {
    try {
      for (String key : List.of("categoryId","formId","departmentId")) if (f.get(key)!=null) for (String item : f.get(key).split(",")) Long.parseLong(item.trim());
      for (String key : List.of("handledBy","delegationId")) if (f.get(key)!=null) Long.parseLong(f.get(key));
      if (f.get("status")!=null) for (String status : f.get("status").split(",")) if (!Set.of("DRAFT","PENDING","REVISION_REQUESTED","APPROVED","REJECTED","CANCELLED","RECALLED").contains(status)) throw new IllegalArgumentException();
      for (String key : List.of("submittedFrom","submittedTo","handledFrom","handledTo","completedFrom","completedTo")) if (f.get(key)!=null) java.time.LocalDate.parse(f.get(key));
      if (f.get("duration")!=null && !Set.of("UNDER_1D","D1_TO_3","D3_TO_7","OVER_7D").contains(f.get("duration"))) throw new IllegalArgumentException();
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
            "select count(*) from user_roles ur join role_permissions rp on rp.role_id=ur.role_id"
                + " where ur.user_id=? and rp.permission_code=?",
            Integer.class,
            actor,
            permission);
    return n != null && n > 0;
  }

  private void notifyUser(long userId, String type, String title, long ticketId) {
    jdbc.update(
        "insert into notifications(user_id,type,title,body,reference_type,reference_id)"
            + " values(?,?,?,?,'TICKET',?)",
        userId,
        type,
        title,
        title,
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
}

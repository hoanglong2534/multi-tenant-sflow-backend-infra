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
  private final ObjectMapper mapper;

  public TicketApplicationService(JdbcTemplate jdbc, ObjectMapper mapper) {
    this.jdbc = jdbc;
    this.mapper = mapper;
  }

  @Transactional
  public Map<String, Object> create(long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    long formId = number(req.get("formId"));
    int version =
        req.get("formVersionId") instanceof Number n
            ? n.intValue()
            : currentPublishedVersion(formId);
    if (version < 1) throw error("MSG-32", "Mẫu đơn chưa được xuất bản", HttpStatus.NOT_FOUND);
    String data = json(req.getOrDefault("data", Map.of()));
    jdbc.update(
        "insert into tickets(form_id,form_version_id,submitter_id,status,data)"
            + " values(?,?,?,'DRAFT',?::jsonb)",
        formId,
        version,
        actor,
        data);
    Long id =
        jdbc.queryForObject("select currval(pg_get_serial_sequence('tickets','id'))", Long.class);
    return detail(Objects.requireNonNull(id), actor, true);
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
    jdbc.update(
        "update tickets set data=?::jsonb,updated_at=now() where id=?",
        json(req.getOrDefault("data", t.get("data"))),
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
  public Map<String, Object> submit(long id, long actor) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> ticket = owned(id, actor);
    if (!Set.of("DRAFT", "RECALLED").contains(ticket.get("status")))
      throw error(
          "MSG-34",
          "Dùng luồng gửi lại riêng cho đơn đang yêu cầu hiệu chỉnh",
          HttpStatus.CONFLICT);
    long formId = ((Number) ticket.get("form_id")).longValue();
    Long workflowId = firstWorkflow(formId);
    if (workflowId == null)
      throw error(
          "MSG-82", "Mẫu đơn chưa gán quy trình đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select id,step_type,assignment_type,assignment_value,assignment_strategy,step_order"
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
              + " ticket_steps(ticket_id,workflow_step_id,assignee_user_id,delegated_from_user_id,status,step_order)"
              + " values(?,?,?,?,?,?)",
          id,
          step.get("id"),
          assignees.get(i),
          delegatedFrom.get(i),
          status,
          step.get("step_order"));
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
            + " where id=?",
        finalStatus,
        code,
        id);
    return detail(id, actor, true);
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

  public Map<String, Object> list(int page, int size, String status, String q, long actor) {
    if (!hasPermission(actor, "TICKET_VIEW_ALL"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_ALL", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, null);
  }

  public Map<String, Object> mine(long actor, int page, int size, String status, String q) {
    if (!hasPermission(actor, "TICKET_VIEW_OWN"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_OWN", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, actor);
  }

  public Map<String, Object> related(long actor, int page, int size, String status, String q) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q + "%";
    String where =
        " where (t.submitter_id=? or exists(select 1 from ticket_steps s where s.ticket_id=t.id and"
            + " s.assignee_user_id=?)) and (?::text is null or t.status=?) and (?::text is null or"
            + " lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as text) like ?)";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select distinct t.id,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.status,t.submitted_at as \"submittedAt\" from tickets t"
                + where
                + " order by t.created_at desc,t.id desc limit ? offset ?",
            actor,
            actor,
            status,
            status,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(distinct t.id) from tickets t" + where,
            Long.class,
            actor,
            actor,
            status,
            status,
            q,
            like,
            like);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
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
                + " submitter_id=?) and (?::text is null or status=?) and (?::text is null or"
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

  public Map<String, Object> assigned(long actor, int page, int size, String status) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String where =
        " where s.assignee_user_id=? and s.status='PENDING' and (?::text is null or t.status=?)";
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select distinct t.id,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.submitter_id as \"submitterId\",t.status,t.submitted_at as"
                + " \"submittedAt\" from tickets t join ticket_steps s on s.ticket_id=t.id"
                + where
                + " order by t.submitted_at desc,t.id desc limit ? offset ?",
            actor,
            status,
            status,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(distinct t.id) from tickets t join ticket_steps s on s.ticket_id=t.id"
                + where,
            Long.class,
            actor,
            status,
            status);
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("submittedAt,desc")
            .build());
  }

  public Map<String, Object> department(long actor, int page, int size, String status, String q) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!hasPermission(actor, "TICKET_VIEW_DEPT"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    String like = q == null ? null : "%" + q + "%";
    String prefix =
        "with recursive managed(id) as (select id from departments where manager_user_id=? union"
            + " all select d.id from departments d join managed m on d.parent_id=m.id) ";
    String where =
        " where u.department_id in (select id from managed) and (?::text is null or t.status=?) and"
            + " (?::text is null or lower(coalesce(t.ticket_code,'')) like lower(?) or cast(t.id as"
            + " text) like ?)";
    Object[] args = {actor, status, status, q, like, like};
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            prefix
                + "select t.id,t.ticket_code as \"ticketCode\",t.form_id as"
                + " \"formId\",t.submitter_id as \"submitterId\",u.full_name as"
                + " \"submitterName\",t.status,t.submitted_at as \"submittedAt\" from tickets t"
                + " join users u on u.id=t.submitter_id"
                + where
                + " order by t.submitted_at desc nulls last,t.id desc limit ? offset ?",
            append(args, size, page * size));
    Long total =
        jdbc.queryForObject(
            prefix + "select count(*) from tickets t join users u on u.id=t.submitter_id" + where,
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
            .sort("submittedAt,desc")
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
              "insert into ticket_attachments(ticket_id,file_name,file_path,uploaded_by)"
                  + " values(?,?,?,?) returning id",
              Long.class,
              ticketId,
              name,
              tenant + "/" + stored,
              actor);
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
    boolean canViewOwn = hasPermission(actor, "TICKET_VIEW_OWN");
    long pending = jdbc.queryForObject(
        "select count(distinct ticket_id) from ticket_steps where assignee_user_id=? and status='PENDING'",
        Long.class, actor);
    List<Map<String, Object>> assignedItems = jdbc.queryForList(
        "select t.id as \"ticketId\",coalesce(t.ticket_code,'T-'||t.id) as \"ticketCode\","
            + "coalesce(f.name,'') as \"formName\",coalesce(u.full_name,'') as \"creatorName\","
            + "coalesce(ws.name,'') as \"stepName\" from ticket_steps ts join tickets t on t.id=ts.ticket_id "
            + "left join form_templates f on f.id=t.form_id left join users u on u.id=t.submitter_id "
            + "left join workflow_steps ws on ws.id=ts.workflow_step_id "
            + "where ts.assignee_user_id=? and ts.status='PENDING' order by ts.step_order,t.created_at limit 5",
        actor);
    List<Map<String, Object>> mineItems = new ArrayList<>();
    for (Map<String, Object> row : assignedItems) {
      Map<String, Object> item = new LinkedHashMap<>(row);
      item.put("dueDate", null);
      item.put("deadline", null);
      mineItems.add(item);
    }
    Map<String, Object> mine = new LinkedHashMap<>();
    mine.put("pendingCount", pending);
    mine.put("overdueCount", 0);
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
    if (hasPermission(actor, "TICKET_REASSIGN") || hasPermission(actor, "TICKET_CANCEL")) {
      dashboard.put("requests", Map.of("total", 0, "items", List.of()));
    }
    if (hasPermission(actor, "TENANT_ADMIN")) {
      Map<String, Object> warnings = new LinkedHashMap<>();
      warnings.put("unresolvedTickets", List.of());
      warnings.put("workflowsMissingRule", List.of());
      warnings.put("quotaExceeded", List.of());
      warnings.put("setup", List.of());
      dashboard.put("configWarnings", warnings);
    }
    if (hasPermission(actor, "REPORT_VIEW")) dashboard.put("reportLinks", true);
    return dashboard;
  }

  public Map<String, Object> reportTickets(long actor, Map<String, String> filters) {
    return reportTickets(actor, filters, true);
  }

  private Map<String, Object> reportTickets(
      long actor, Map<String, String> filters, boolean requireView) {
    requireReportScope(actor, requireView);
    String status = filters.get("status"),
        from = filters.get("from"),
        to = filters.get("to"),
        department = filters.get("departmentId"),
        form = filters.get("formId");
    String scope =
        hasPermission(actor, "TICKET_VIEW_ALL")
            ? "true"
            : "u.department_id in (with recursive managed(id) as (select id from departments where"
                + " manager_user_id=? union all select d.id from departments d join managed m on"
                + " d.parent_id=m.id) select id from managed)";
    List<Object> args = new ArrayList<>();
    if (!hasPermission(actor, "TICKET_VIEW_ALL")) args.add(actor);
    String where =
        " where "
            + scope
            + " and (?::text is null or t.status=?) and (?::date is null or"
            + " t.submitted_at::date>=?::date) and (?::date is null or"
            + " t.submitted_at::date<=?::date) and (?::bigint is null or u.department_id=?) and"
            + " (?::bigint is null or t.form_id=?)";
    args.addAll(
        Arrays.asList(status, status, from, from, to, to, department, department, form, form));
    String base =
        " from tickets t join users u on u.id=t.submitter_id left join departments d on"
            + " d.id=u.department_id left join form_templates f on f.id=t.form_id";
    List<Map<String, Object>> byStatus =
        jdbc.queryForList(
            "select t.status,count(*) as total"
                + base
                + where
                + " group by t.status order by t.status",
            args.toArray());
    List<Map<String, Object>> byDepartment =
        jdbc.queryForList(
            "select d.id as \"departmentId\",d.name as \"departmentName\",count(*) as total"
                + base
                + where
                + " group by d.id,d.name order by total desc",
            args.toArray());
    List<Map<String, Object>> byForm =
        jdbc.queryForList(
            "select f.id as \"formId\",f.name as \"formName\",count(*) as total"
                + base
                + where
                + " group by f.id,f.name order by total desc",
            args.toArray());
    return Map.of("byStatus", byStatus, "byDepartment", byDepartment, "byForm", byForm);
  }

  public Map<String, Object> reportProcessingTime(long actor, Map<String, String> filters) {
    return reportProcessingTime(actor, filters, true);
  }

  private Map<String, Object> reportProcessingTime(
      long actor, Map<String, String> filters, boolean requireView) {
    requireReportScope(actor, requireView);
    String scope =
        hasPermission(actor, "TICKET_VIEW_ALL")
            ? "true"
            : "u.department_id in (with recursive managed(id) as (select id from departments where"
                + " manager_user_id=? union all select d.id from departments d join managed m on"
                + " d.parent_id=m.id) select id from managed)";
    List<Object> args = new ArrayList<>();
    if (!hasPermission(actor, "TICKET_VIEW_ALL")) args.add(actor);
    String where =
        " where "
            + scope
            + " and (?::date is null or t.submitted_at::date>=?::date) and (?::date is null or"
            + " t.submitted_at::date<=?::date)";
    args.addAll(
        Arrays.asList(
            filters.get("from"), filters.get("from"), filters.get("to"), filters.get("to")));
    String joins =
        " from tickets t join users u on u.id=t.submitter_id join ticket_steps s on"
            + " s.ticket_id=t.id left join users assignee on assignee.id=s.assignee_user_id";
    List<Map<String, Object>> byUser =
        jdbc.queryForList(
            "select assignee.id as \"userId\",assignee.full_name as \"fullName\",count(*) as"
                + " \"completedSteps\",round(avg(extract(epoch from"
                + " (coalesce(s.completed_at,s.action_at)-coalesce(s.started_at,t.submitted_at))))::numeric,2)"
                + " as \"averageSeconds\""
                + joins
                + where
                + " and s.action_at is not null group by assignee.id,assignee.full_name order by"
                + " \"averageSeconds\"",
            args.toArray());
    List<Map<String, Object>> byTicket =
        jdbc.queryForList(
            "select t.id,t.ticket_code as \"ticketCode\",extract(epoch from"
                + " (coalesce(max(s.completed_at),max(s.action_at),now())-t.submitted_at)) as"
                + " \"processingSeconds\""
                + joins
                + where
                + " group by t.id,t.ticket_code,t.submitted_at order by t.submitted_at desc",
            args.toArray());
    return Map.of("byUser", byUser, "byTicket", byTicket);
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
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL");
    String scope =
        all
            ? "true"
            : "u.department_id in (with recursive managed(id) as (select id from departments where"
                + " manager_user_id=? union all select d.id from departments d join managed m on"
                + " d.parent_id=m.id) select id from managed)";
    List<Object> args = new ArrayList<>();
    if (!all) args.add(actor);
    String status = filters.get("status"),
        from = filters.get("from"),
        to = filters.get("to"),
        department = filters.get("departmentId"),
        form = filters.get("formId");
    String where =
        " where "
            + scope
            + " and (?::text is null or t.status=?) and (?::date is null or"
            + " t.submitted_at::date>=?::date) and (?::date is null or"
            + " t.submitted_at::date<=?::date) and (?::bigint is null or u.department_id=?) and"
            + " (?::bigint is null or t.form_id=?)";
    args.addAll(
        Arrays.asList(status, status, from, from, to, to, department, department, form, form));
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select t.id,t.ticket_code as \"ticketCode\",t.status,t.form_id as \"formId\",f.name as"
                + " \"formName\",u.full_name as \"submitterName\",d.name as"
                + " \"departmentName\",t.submitted_at as \"submittedAt\" from tickets t join users"
                + " u on u.id=t.submitter_id left join departments d on d.id=u.department_id left"
                + " join form_templates f on f.id=t.form_id"
                + where
                + " order by t.submitted_at desc nulls last,t.id desc",
            args.toArray());
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put("Status", table(report, "byStatus", "status", "total"));
    sheets.put(
        "Departments", table(report, "byDepartment", "departmentId", "departmentName", "total"));
    sheets.put("Forms", table(report, "byForm", "formId", "formName", "total"));
    sheets.put(
        "Tickets",
        table(
            rows,
            "id",
            "ticketCode",
            "status",
            "formId",
            "formName",
            "submitterName",
            "departmentName",
            "submittedAt"));
    return XlsxWorkbookWriter.write(sheets);
  }

  public byte[] exportProcessingReport(long actor, Map<String, String> filters) {
    Map<String, Object> report = reportProcessingTime(actor, filters, false);
    List<Map<String, Object>> tickets = (List<Map<String, Object>>) report.get("byTicket");
    double average =
        tickets.stream()
            .mapToDouble(x -> x.get("processingSeconds") instanceof Number n ? n.doubleValue() : 0)
            .average()
            .orElse(0);
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put(
        "Summary",
        List.of(
            List.of("ticketCount", "averageProcessingSeconds"),
            List.of(tickets.size(), Math.round(average * 100.0) / 100.0)));
    sheets.put(
        "By User",
        table(report, "byUser", "userId", "fullName", "completedSteps", "averageSeconds"));
    sheets.put("By Ticket", table(report, "byTicket", "id", "ticketCode", "processingSeconds"));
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
    return jdbc.queryForList(
        "select cr.id,cr.ticket_id as \"ticketId\",t.ticket_code as \"ticketCode\",cr.requester_id"
            + " as \"requesterId\",u.full_name as"
            + " \"requesterName\",cr.reason,cr.status,cr.created_at as \"createdAt\",cr.decided_by"
            + " as \"decidedBy\",cr.decision_note as \"decisionNote\" from cancel_requests cr join"
            + " tickets t on t.id=cr.ticket_id join users u on u.id=cr.requester_id where (?::text"
            + " is null or cr.status=?) and exists(select 1 from ticket_steps s where"
            + " s.ticket_id=t.id and s.assignee_user_id=? and s.status='PENDING') order by"
            + " cr.created_at",
        status,
        status,
        actor);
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
    return jdbc.queryForList(
        "with recursive managed(id) as (select id from departments where manager_user_id=? union"
            + " all select d.id from departments d join managed m on d.parent_id=m.id) select"
            + " r.id,r.ticket_step_id as \"ticketStepId\",s.ticket_id as \"ticketId\",t.ticket_code"
            + " as \"ticketCode\",r.requester_id as \"requesterId\",u.full_name as"
            + " \"requesterName\",r.target_user_id as"
            + " \"targetUserId\",r.reason,r.status,r.created_at as \"createdAt\",r.decision_note as"
            + " \"decisionNote\" from transfer_requests r join ticket_steps s on"
            + " s.id=r.ticket_step_id join tickets t on t.id=s.ticket_id join users u on"
            + " u.id=r.requester_id join users requester on requester.id=r.requester_id where"
            + " (?::text is null or r.status=?) and requester.department_id in(select id from"
            + " managed) order by r.created_at",
        actor,
        status,
        status);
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

  public List<Map<String, Object>> formCatalog(long actor) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    return jdbc.queryForList(
        "select f.id,f.name,f.description,f.category_id as \"categoryId\",f.current_version as"
            + " \"versionId\" from form_templates f where f.status='PUBLISHED' and exists(select 1"
            + " from workflows w where w.form_id=f.id and w.status='PUBLISHED') order by f.name,f.id");
  }

  public Map<String, Object> formCatalogDetail(long formId, long actor) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> forms =
        jdbc.queryForList(
            "select id,name,description,current_version as \"versionId\" from form_templates where"
                + " id=? and status='PUBLISHED' and exists(select 1 from workflows w where"
                + " w.form_id=form_templates.id and w.status='PUBLISHED')",
            formId);
    if (forms.isEmpty()) throw error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> form = forms.getFirst();
    form.put(
        "fields",
        jdbc.queryForList(
            "select field_key as \"fieldKey\",field_type as"
                + " \"fieldType\",label,required,validation_rules as"
                + " \"validationRules\",options,sort_order as \"sortOrder\" from form_fields where"
                + " form_id=? order by sort_order,id",
            formId));
    return form;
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
        json(req.getOrDefault("data", t.get("data"))),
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
                + " id,ticket_code,form_id,form_version_id,submitter_id,status,data,submitted_at,created_at,updated_at"
                + " from tickets where id=?",
            id);
    if (enforceOwner && ((Number) t.get("submitter_id")).longValue() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    t.put(
        "steps",
        jdbc.queryForList(
            "select id,workflow_step_id as \"workflowStepId\",assignee_user_id as"
                + " \"assigneeUserId\",delegated_from_user_id as"
                + " \"delegatedFromUserId\",status,comment,action_at as \"actionAt\",step_order as"
                + " \"stepOrder\" from ticket_steps where ticket_id=? order by step_order,id",
            id));
    t.put(
        "attachments",
        jdbc.queryForList(
            "select id,file_name as \"fileName\",uploaded_at as \"uploadedAt\" from"
                + " ticket_attachments where ticket_id=? order by id",
            id));
    return t;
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
            "select id,form_id,form_version_id,submitter_id,status,data from tickets where id=?",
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

  private Map<String, Object> pageQuery(int page, int size, String status, String q, Long actor) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String where =
        " where (?::bigint is null or submitter_id=?) and (?::text is null or status=?) and"
            + " (?::text is null or lower(coalesce(ticket_code,'')) like lower(?) or cast(id as"
            + " text) like ?)";
    String like = q == null ? null : "%" + q + "%";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select id,ticket_code as \"ticketCode\",form_id as \"formId\",form_version_id as"
                + " \"formVersionId\",submitter_id as \"submitterId\",status,submitted_at as"
                + " \"submittedAt\",created_at as \"createdAt\" from tickets"
                + where
                + " order by created_at desc,id desc limit ? offset ?",
            actor,
            actor,
            status,
            status,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from tickets" + where,
            Long.class,
            actor,
            actor,
            status,
            status,
            q,
            like,
            like);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .build());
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

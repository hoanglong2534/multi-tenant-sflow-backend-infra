package com.doan.sflow.workflow.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.FieldErrorDetail;
import com.doan.sflow.response.PageMeta;
import java.sql.Statement;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowService {
  private static final Logger log = LoggerFactory.getLogger(WorkflowService.class);
  private final JdbcTemplate jdbc;
  private final List<AssignmentStrategy> assignmentStrategies;
  private final tools.jackson.databind.ObjectMapper mapper;

  public WorkflowService(
      JdbcTemplate jdbc,
      List<AssignmentStrategy> assignmentStrategies,
      tools.jackson.databind.ObjectMapper mapper) {
    this.jdbc = jdbc;
    this.assignmentStrategies = assignmentStrategies;
    this.mapper = mapper;
  }

  public Map<String, Object> list(int page, int size, String q, String status, String sort) {
    requireWorkflowView();
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] s = sort == null ? new String[] {"createdAt", "desc"} : sort.split(",", -1);
    Map<String, String> cols =
        Map.of(
            "id", "w.id",
            "name", "w.name",
            "workflowCode", "w.workflow_code",
            "workflowName", "w.name",
            "createdAt", "w.created_at");
    String col = cols.get(s[0]);
    if (col == null || s.length != 2 || !Set.of("asc", "desc").contains(s[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q.trim() + "%";
    Set<String> statuses =
        status == null || status.isBlank()
            ? Set.of("DRAFT", "PUBLISHED")
            : new LinkedHashSet<>(Arrays.asList(status.split(",")));
    if (!Set.of("DRAFT", "PUBLISHED", "ARCHIVED").containsAll(statuses))
      throw error("MSG-58", "Trạng thái quy trình không hợp lệ", HttpStatus.BAD_REQUEST);
    String statusClause = String.join(",", statuses.stream().map(sv -> "'" + sv + "'").toList());
    String where =
        " where w.status in (" + statusClause + ") and"
            + " (?::text is null or lower(w.name) like lower(?) or lower(w.workflow_code) like lower(?))";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select w.id,w.workflow_code as \"workflowCode\",w.name as \"workflowName\",w.description,w.status,"
                + "(select count(distinct ft.form_code) from form_templates ft where ft.workflow_id=w.id) as \"formCount\","
                + "u.id as \"createdById\",u.full_name as \"createdByName\",w.created_at as \"createdAt\","
                + "(select ft.id from form_templates ft where ft.workflow_id=w.id"
                + " order by case when ft.status='PUBLISHED' then 0 else 1 end, ft.version desc, ft.id desc limit 1) as \"formId\","
                + "(select count(*) from workflow_steps s where s.workflow_id=w.id)"
                + " as \"stepCount\" from workflows w left join users u on u.id=w.created_by"
                + where
                + " order by "
                + col
                + " "
                + s[1]
                + " limit ? offset ?",
            q,
            like,
            like,
            size,
            page * size);
    for (Map<String, Object> row : data) {
      Object creatorId = row.remove("createdById");
      Object creatorName = row.remove("createdByName");
      if (creatorId == null) row.put("createdBy", null);
      else row.put("createdBy", Map.of("id", creatorId, "name", creatorName));
    }
    Long total =
        jdbc.queryForObject(
            "select count(*) from workflows w" + where, Long.class, q, like, like);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(s[0] + "," + s[1])
            .build());
  }

  public Map<String, Object> detail(long id) {
    requireWorkflowView();
    Map<String, Object> w =
        one(
            "select w.id,w.workflow_code as \"workflowCode\",w.name as \"workflowName\",w.description,w.status,"
                + "(select ft.id from form_templates ft where ft.workflow_id=w.id"
                + " order by case when ft.status='PUBLISHED' then 0 else 1 end, ft.version desc, ft.id desc limit 1) as \"formId\","
                + "(select count(distinct ft.form_code) from form_templates ft where ft.workflow_id=w.id) as \"formCount\","
                + "(select count(*) from tickets t join form_templates ft on ft.id=t.form_id"
                + " where ft.workflow_id=w.id and t.status='PENDING') as \"runningTicketCount\","
                + "case when u.id is null then null else jsonb_build_object('id',u.id,'name',u.full_name) end as \"createdBy\","
                + "w.created_at as \"createdAt\" from workflows w left join users u on u.id=w.created_by where w.id=?",
            id);
    Object creator = decodeJson(w.get("createdBy"));
    w.put("createdBy", creator);
    w.put("steps", stepRows(id));
    return w;
  }

  private List<Map<String, Object>> stepRows(long workflowId) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select s.id,s.step_order as \"stepOrder\",s.step_code as \"stepCode\",s.name as \"stepName\","
                + "case when s.step_type='INFO' then 'TASK' else s.step_type end as \"stepType\","
                + "coalesce(s.approver_type,case when s.assignment_type='USER' then 'SPECIFIC_USER' when s.assignment_type='ROLE' then 'SPECIFIC_ROLE' when s.assignment_type='DEPARTMENT_HEAD' then 'DEPARTMENT_MANAGER' else 'DEPARTMENT_POOL' end) as \"approverType\","
                + "s.approver_rank_level as \"approverRankLevel\","
                + "case when au.id is null then null else jsonb_build_object('id',au.id,'name',au.full_name) end as \"approverUser\","
                + "case when ar.id is null then null else jsonb_build_object('id',ar.id,'name',ar.name) end as \"approverRole\","
                + "case when d.id is null then null else jsonb_build_object('id',d.id,'name',d.name) end as \"handlingDepartment\","
                + "s.assignment_strategy as \"assignmentRuleType\","
                + "case when fu.id is null then null else jsonb_build_object('id',fu.id,'name',fu.full_name) end as \"fallbackUser\","
                + "s.sla_hours as \"slaHours\",s.conditions,s.can_delegate as \"canDelegate\" "
                + "from workflow_steps s left join users au on au.id=s.approver_user_id "
                + "left join roles ar on ar.id=s.approver_role_id left join departments d on d.id=s.handling_department_id "
                + "left join users fu on fu.id=s.fallback_user_id where s.workflow_id=? order by s.step_order,s.id",
            workflowId);
    for (Map<String, Object> row : rows) {
      row.put("approverUser", decodeJson(row.get("approverUser")));
      row.put("approverRole", decodeJson(row.get("approverRole")));
      row.put("handlingDepartment", decodeJson(row.get("handlingDepartment")));
      row.put("fallbackUser", decodeJson(row.get("fallbackUser")));
      row.put("conditions", decodeJson(row.get("conditions")));
    }
    return rows;
  }

  public List<Map<String, Object>> forms(long id) {
    detail(id);
    return jdbc.queryForList(
        "select f.id as \"formId\",f.form_code as \"formCode\",f.name as"
            + " \"formName\",f.status,f.version from form_templates f"
            + " where f.workflow_id=? order by f.id",
        id);
  }

  /**
   * EP-07-09: bảy mục kiểm trước xuất bản — hoàn toàn độc lập với mẫu đơn (BE-73). Mục 1, 2, 7
   * là mức quy trình; mục 3 → 6 lặp theo từng bước, kèm `stepId`/`stepOrder`.
   */
  public Map<String, Object> validation(long id) {
    detail(id);
    List<Map<String, Object>> steps = steps(id);
    List<Map<String, Object>> checks = new ArrayList<>();
    checks.add(check(1, "BR-41", !steps.isEmpty(), null, "Quy trình chưa có bước nào."));
    long unconditional =
        steps.stream()
            .filter(
                s -> {
                  Object c = decodeJson(s.get("conditions"));
                  return !(c instanceof List<?> list) || list.isEmpty();
                })
            .count();
    checks.add(
        check(
            2,
            "BR-87",
            unconditional > 0,
            null,
            "Mọi bước đều có điều kiện; sẽ có đơn không sinh được bước nào."));
    for (Map<String, Object> step : steps) {
      String approver = Objects.toString(step.get("approverType"), "");
      checks.add(
          check(
              3,
              "FR-39",
              !approver.isBlank(),
              step,
              "Bước chưa chọn cách xác định nhóm ứng viên."));
      boolean mayResolveMany = Set.of("RANK_THRESHOLD", "SPECIFIC_ROLE", "DEPARTMENT_POOL").contains(approver);
      checks.add(
          check(
              4,
              "FR-39",
              !mayResolveMany || step.get("assignmentRuleType") != null,
              step,
              "Bước có thể giải ra nhiều người nhưng chưa chọn luật chọn."));
      checks.add(
          check(
              5,
              "FR-39",
              !"SPECIFIC_USER".equals(approver) || step.get("approverUser") != null,
              step,
              "Bước chọn một người cụ thể nhưng chưa chọn người."));
      boolean targetOk =
          switch (approver) {
            case "SPECIFIC_ROLE" -> step.get("approverRole") != null;
            case "DEPARTMENT_POOL" -> step.get("handlingDepartment") != null;
            case "RANK_THRESHOLD" -> step.get("approverRankLevel") instanceof Number;
            default -> true;
          };
      checks.add(
          check(6, "FR-39", targetOk, step, "Bước chưa chọn vai trò, bộ phận hoặc cấp bậc tương ứng."));
    }
    List<Integer> orders =
        steps.stream().map(s -> ((Number) s.get("stepOrder")).intValue()).sorted().toList();
    boolean continuous = true;
    for (int i = 0; i < orders.size(); i++) if (orders.get(i) != i + 1) continuous = false;
    checks.add(
        check(7, "BR-38", continuous, null, "Thứ tự bước không liên tục hoặc bị trùng."));
    Map<String, Object> summary =
        Map.of(
            "steps",
            steps.size(),
            "conditionalSteps",
            steps.size() - (int) unconditional,
            "minStepsPerTicket",
            (int) unconditional,
            "maxStepsPerTicket",
            steps.size());
    return Map.of(
        "valid",
        checks.stream().allMatch(c -> Boolean.TRUE.equals(c.get("passed"))),
        "checks",
        checks,
        "summary",
        summary);
  }

  public Map<String, Object> diagram(long id) {
    Map<String, Object> workflow = detail(id);
    List<Map<String, Object>> steps = steps(id);
    List<Map<String, Object>> nodes = new ArrayList<>(), edges = new ArrayList<>();
    Map<String, Object> previous = null;
    for (Map<String, Object> step : steps) {
      Map<String, Object> node = new LinkedHashMap<>();
      node.put("id", step.get("id"));
      node.put("name", step.get("stepName"));
      node.put("stepType", step.get("stepType"));
      node.put("stepOrder", step.get("stepOrder"));
      node.put("assignmentType", step.get("assignmentType"));
      node.put("assignmentValue", decodeJson(step.get("assignmentValue")));
      node.put("conditions", decodeJson(step.get("conditions")));
      nodes.add(node);
      if (previous != null)
        edges.add(Map.of("source", previous.get("id"), "target", node.get("id"), "type", "NEXT"));
      previous = node;
    }
    return Map.of(
        "workflow",
        Map.of("id", workflow.get("id"), "name", workflow.get("workflowName")),
        "nodes",
        nodes,
        "edges",
        edges);
  }

  private Map<String, Object> check(int no, String rule, boolean passed) {
    return check(no, rule, passed, null, null);
  }

  private Map<String, Object> check(
      int no, String rule, boolean passed, Map<String, Object> step, String message) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("no", no);
    item.put("rule", rule);
    item.put("passed", passed);
    if (step != null) {
      Object stepId = step.get("id");
      if (stepId instanceof Number n) item.put("stepId", n.longValue());
      Object stepOrder = step.get("stepOrder");
      if (stepOrder instanceof Number n) item.put("stepOrder", n.intValue());
    }
    if (!passed && message != null) item.put("message", message);
    return item;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> req) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = requiredEither(req, "workflowName", "name");
    String code = required(req, "workflowCode");
    if (!code.matches("[A-Z0-9_-]{2,30}"))
      throw error("MSG-58", "workflowCode không hợp lệ", HttpStatus.BAD_REQUEST);
    Boolean codeExists =
        jdbc.queryForObject(
            "select exists(select 1 from workflows where workflow_code=?)", Boolean.class, code);
    if (Boolean.TRUE.equals(codeExists))
      throw new BusinessException(
          "MSG-61",
          "Mã quy trình đã tồn tại",
          HttpStatus.CONFLICT,
          List.of(FieldErrorDetail.builder().key("workflowCode").message("Mã quy trình đã tồn tại").build()));
    Long formId = number(req.get("formId"));
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into workflows(workflow_code,name,description,form_id,status) values(?,?,?,?,'DRAFT')",
                  new String[] {"id"});
          p.setString(1, code);
          p.setString(2, name);
          p.setString(
              3, req.get("description") == null ? null : String.valueOf(req.get("description")));
          p.setObject(4, formId);
          return p;
        },
        k);
    return detail(Objects.requireNonNull(k.getKey()).longValue());
  }

  @Transactional
  public Map<String, Object> update(long id, Map<String, Object> req) {
    Map<String, Object> w = detail(id);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Hãy ngừng kích hoạt quy trình trước khi sửa", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Long formId = number(req.containsKey("formId") ? req.get("formId") : w.get("formId"));
    jdbc.update(
        "update workflows set name=?,description=?,form_id=?,updated_at=now() where id=?",
        Objects.toString(req.getOrDefault("workflowName", req.getOrDefault("name", w.get("workflowName")))),
        req.getOrDefault("description", w.get("description")),
        formId,
        id);
    return detail(id);
  }

  @Transactional
  public void delete(long id) {
    Map<String, Object> w = detail(id);
    String status = Objects.toString(w.get("status"), "");
    if (!"DRAFT".equals(status) && !"ARCHIVED".equals(status))
      throw error("MSG-34", "Chỉ có thể xoá quy trình nháp hoặc đã lưu trữ", HttpStatus.CONFLICT);
    List<Map<String, Object>> forms =
        jdbc.queryForList(
            "select id,form_code as \"formCode\" from form_templates where workflow_id=?", id);
    if (!forms.isEmpty())
      throw new BusinessException(
          "MSG-89",
          "Quy trình đang được mẫu đơn sử dụng",
          HttpStatus.UNPROCESSABLE_ENTITY,
          List.of(FieldErrorDetail.builder().key("forms").message(forms.toString()).build()));
    Integer n =
        jdbc.queryForObject(
            "select count(*) from tickets t join form_templates ft on ft.id=t.form_id"
                + " where ft.workflow_id=? and t.status='PENDING'",
            Integer.class,
            id);
    if (n != null && n > 0)
      throw error("MSG-34", "Quy trình có đơn đang chạy", HttpStatus.CONFLICT);
    jdbc.update("delete from workflows where id=?", id);
    audit("WORKFLOW_CHANGE", id, Map.of("action", "DELETE", "status", status));
  }

  @Transactional
  public Map<String, Object> setActive(long id, boolean active) {
    return setActive(id, active, 0);
  }

  @Transactional
  public Map<String, Object> setActive(long id, boolean active, long actor) {
    Map<String, Object> w = detail(id);
    if (active) {
      Map<String, Object> result = validation(id);
      if (!Boolean.TRUE.equals(result.get("valid"))) {
        List<FieldErrorDetail> fields = new ArrayList<>();
        for (Object raw : (List<?>) result.get("checks")) {
          if (!(raw instanceof Map<?, ?> check) || Boolean.TRUE.equals(check.get("passed"))) continue;
          fields.add(
              FieldErrorDetail.builder()
                  .key("check-" + check.get("no"))
                  .message(Objects.toString(check.get("message"), "Chưa đạt điều kiện xuất bản"))
                  .build());
        }
        throw new BusinessException(
            "MSG-113",
            "Quy trình chưa đủ điều kiện xuất bản",
            HttpStatus.UNPROCESSABLE_ENTITY,
            fields);
      }
    }
    jdbc.update("update workflows set status=? where id=?", active ? "PUBLISHED" : "ARCHIVED", id);
    Map<String, Object> result = detail(id);
    audit(
        "WORKFLOW_CHANGE",
        id,
        Map.of("action", active ? "PUBLISH" : "ARCHIVE", "actor", actor, "code", w.get("workflowCode")));
    return result;
  }

  @Transactional
  public Map<String, Object> duplicate(long id, Map<String, Object> request) {
    Map<String, Object> src = detail(id);
    Map<String, Object> req = request == null ? new HashMap<>() : new HashMap<>(request);
    req.putIfAbsent("workflowName", src.get("workflowName") + " (bản sao)");
    req.putIfAbsent("workflowCode", "WF_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT));
    Map<String, Object> dst = create(req);
    long newId = ((Number) dst.get("id")).longValue();
    for (Object x : (List<?>) src.get("steps")) {
      if (x instanceof Map<?, ?> raw) {
        Map<String, Object> step = new HashMap<>();
        raw.forEach((k, v) -> step.put(String.valueOf(k), v));
        createStep(newId, step);
      }
    }
    return detail(newId);
  }

  public List<Map<String, Object>> steps(long workflowId) {
    return (List<Map<String, Object>>) detail(workflowId).get("steps");
  }

  public Map<String, Object> step(long workflowId, long stepId) {
    detail(workflowId);
    return stepRows(workflowId).stream()
        .filter(row -> ((Number) row.get("id")).longValue() == stepId)
        .findFirst()
        .orElseThrow(() -> error("MSG-59", "Không tìm thấy bước quy trình", HttpStatus.NOT_FOUND));
  }

  public List<Map<String, Object>> conditionFields(long workflowId) {
    detail(workflowId);
    List<Long> formIds =
        jdbc.query(
            "select id from form_templates where workflow_id=? order by"
                + " case when status='PUBLISHED' then 0 else 1 end, version desc, id desc limit 1",
            (rs, i) -> rs.getLong(1),
            workflowId);
    if (formIds.isEmpty()) return List.of();
    List<Map<String, Object>> fields = jdbc.queryForList(
        "select field_key as \"fieldKey\",label as \"fieldLabel\",field_type as \"fieldType\",options from"
            + " form_fields where form_id=? order by sort_order,id",
        formIds.getFirst());
    for (Map<String, Object> field : fields) {
      Object options = decodeJson(field.get("options"));
      field.put("options", options instanceof List<?> ? options : List.of());
      String type = Objects.toString(field.get("fieldType"), "TEXT");
      field.put("operators", switch (type) {
        case "NUMBER", "DATE" -> List.of("EQ", "NE", "GT", "GTE", "LT", "LTE", "IN");
        default -> List.of("EQ", "NE", "CONTAINS", "IN");
      });
    }
    return fields;
  }

  @Transactional
  public Map<String, Object> assignmentRule(long workflowId, long stepId, Map<String, Object> req) {
    editable(workflowId);
    step(workflowId, stepId);
    Object raw = req.get("assignmentRuleType");
    String type = raw == null ? null : raw.toString();
    if (type != null && !Set.of("ROUND_ROBIN", "LOAD_BALANCING", "QUEUE", "MANUAL").contains(type))
      throw error("MSG-58", "assignmentRuleType không hợp lệ", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update workflow_steps set assignment_strategy=? where workflow_id=? and id=?",
        type,
        workflowId,
        stepId);
    return step(workflowId, stepId);
  }

  @Transactional
  public Map<String, Object> delegate(long workflowId, long stepId, Map<String, Object> req) {
    editable(workflowId);
    step(workflowId, stepId);
    boolean enabled = !Boolean.FALSE.equals(req.get("canDelegate"));
    jdbc.update(
        "update workflow_steps set can_delegate=? where workflow_id=? and id=?",
        enabled,
        workflowId,
        stepId);
    return step(workflowId, stepId);
  }

  public List<Map<String, Object>> candidatesPreview(long workflowId, Map<String, Object> req) {
    detail(workflowId);
    String approver = Objects.toString(req.get("approverType"), "");
    Object userId = req.get("approverUserId");
    Object roleId = req.get("approverRoleId");
    Object departmentId = req.get("handlingDepartmentId");
    Object sampleRequester = req.get("sampleRequesterId");
    String sql;
    Object arg;
    switch (approver) {
      case "SPECIFIC_USER" -> { sql = "select ?::bigint as id"; arg = userId; }
      case "SPECIFIC_ROLE" -> { sql = "select u.id from users u cross join (select ?::bigint as rid) wanted where u.status='ACTIVE' and (exists(select 1 from user_roles ur where ur.user_id=u.id and ur.role_id=wanted.rid) or exists(select 1 from position_roles pr where pr.position_id=u.position_id and pr.role_id=wanted.rid)) order by u.id"; arg = roleId; }
      case "DEPARTMENT_POOL" -> { sql = "select id from users where department_id=? and status='ACTIVE'"; arg = departmentId; }
      case "DEPARTMENT_MANAGER" -> {
        sql = "select d.manager_user_id as id from users requester join departments d on d.id=requester.department_id where requester.id=?";
        arg = sampleRequester;
      }
      case "RANK_THRESHOLD" -> {
        sql = "select u.id from users u join positions p on p.id=u.position_id where p.rank_level<=? and u.status='ACTIVE'";
        arg = req.get("approverRankLevel");
      }
      default -> throw error("MSG-58", "Loại người xử lý không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (arg == null) return List.of();
    List<Long> ids = jdbc.query(sql, (rs, i) -> rs.getLong("id"), arg).stream().filter(id -> id > 0).distinct().toList();
    if (ids.isEmpty()) return List.of();
    return jdbc.queryForList(
        "select u.id as \"userId\",u.full_name as \"fullName\",d.name as \"departmentName\",p.name as \"positionName\" from users u"
            + " left join departments d on d.id=u.department_id left join positions p on p.id=u.position_id"
            + " where u.id in ("
            + String.join(",", Collections.nCopies(ids.size(), "?"))
            + ") and u.status='ACTIVE' order by u.full_name,u.id",
        ids.toArray());
  }

  @Transactional
  public Map<String, Object> setConditions(long workflowId, long stepId, Map<String, Object> req) {
    editable(workflowId);
    step(workflowId, stepId);
    Object conditions = req.get("conditions");
    if (!(conditions instanceof List<?>))
      throw error("MSG-58", "conditions phải là mảng", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update workflow_steps set conditions=?::jsonb where workflow_id=? and id=?",
        json(conditions),
        workflowId,
        stepId);
    return step(workflowId, stepId);
  }

  public Map<String, Object> evaluateConditions(
      long workflowId, long stepId, Map<String, Object> req) {
    Map<String, Object> s = step(workflowId, stepId);
    Object raw = req.getOrDefault("conditions", s.get("conditions"));
    Object input = req.getOrDefault("values", req.get("data"));
    if (!(input instanceof Map<?, ?> values))
      throw error("MSG-58", "data phải là object", HttpStatus.BAD_REQUEST);
    Object decoded = decodeJson(raw);
    if (!(decoded instanceof List<?> conditions))
      throw error("MSG-58", "conditions phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> trace = new ArrayList<>();
    Boolean applies = null;
    int orderIndex = 0;
    for (Object c : conditions) {
      if (!(c instanceof Map<?, ?> m))
        throw error("MSG-58", "Điều kiện không hợp lệ", HttpStatus.BAD_REQUEST);
      orderIndex++;
      String key = Objects.toString(m.get("fieldKey"), "");
      String op = Objects.toString(m.get("operator"), "eq");
      Object actual = values.get(key), expected = m.get("value");
      boolean result = evaluate(actual, expected, op);
      if (applies == null) applies = result;
      else if ("OR".equals(m.get("logicOperator"))) applies |= result;
      else applies &= result;
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("orderIndex", orderIndex);
      item.put("fieldKey", key);
      item.put("operator", op);
      item.put("value", expected);
      item.put("actual", actual);
      item.put("result", result);
      trace.add(item);
    }
    return Map.of("applies", applies == null || applies, "trace", trace);
  }

  private boolean evaluate(Object actual, Object expected, String op) {
    if ("isEmpty".equals(op) || "IS_EMPTY".equals(op)) return actual == null || actual.toString().isBlank();
    if (actual == null) return false;
    int cmp;
    if (actual instanceof Number a && expected instanceof Number b)
      cmp = Double.compare(a.doubleValue(), b.doubleValue());
    else cmp = String.valueOf(actual).compareToIgnoreCase(String.valueOf(expected));
    return switch (op) {
      case "eq", "equals", "EQ" -> Objects.equals(String.valueOf(actual), String.valueOf(expected));
      case "ne", "notEquals", "NE" -> !Objects.equals(String.valueOf(actual), String.valueOf(expected));
      case "gt", "GT" -> cmp > 0;
      case "gte", "GTE" -> cmp >= 0;
      case "lt", "LT" -> cmp < 0;
      case "lte", "LTE" -> cmp <= 0;
      case "contains", "CONTAINS" ->
          actual
              .toString()
              .toLowerCase(Locale.ROOT)
              .contains(Objects.toString(expected, "").toLowerCase(Locale.ROOT));
      case "IN" -> Arrays.stream(Objects.toString(expected, "").split(","))
          .map(String::trim).anyMatch(value -> value.equalsIgnoreCase(actual.toString()));
      default ->
          throw error("MSG-58", "Toán tử điều kiện không được hỗ trợ", HttpStatus.BAD_REQUEST);
    };
  }

  private void editable(long workflowId) {
    if (!"DRAFT".equals(detail(workflowId).get("status")))
      throw error("MSG-34", "Ngừng kích hoạt quy trình trước khi sửa", HttpStatus.CONFLICT);
  }

  private Object decodeJson(Object raw) {
    if (raw == null) return null;
    if (raw instanceof List<?> || raw instanceof Map<?, ?>) return raw;
    try {
      return mapper.readValue(raw.toString(), Object.class);
    } catch (Exception ex) {
      return raw;
    }
  }

  @Transactional
  public Map<String, Object> createStep(long workflowId, Map<String, Object> req) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = requiredEither(req, "stepName", "name");
    String stepCode = required(req, "stepCode");
    if (!stepCode.matches("[A-Z0-9_]{2,30}"))
      throw error("MSG-58", "stepCode không hợp lệ", HttpStatus.BAD_REQUEST);
    Integer stepCount =
        jdbc.queryForObject(
            "select count(*) from workflow_steps where workflow_id=?", Integer.class, workflowId);
    if (stepCount != null && stepCount >= 7)
      throw error("MSG-90", "Đã đạt giới hạn 7 bước mỗi quy trình", HttpStatus.UNPROCESSABLE_ENTITY);
    Boolean stepCodeExists =
        jdbc.queryForObject(
            "select exists(select 1 from workflow_steps where workflow_id=? and step_code=?)",
            Boolean.class,
            workflowId,
            stepCode);
    if (Boolean.TRUE.equals(stepCodeExists))
      throw new BusinessException(
          "MSG-61",
          "Mã bước đã tồn tại trong quy trình",
          HttpStatus.CONFLICT,
          List.of(FieldErrorDetail.builder().key("stepCode").message("Mã bước đã tồn tại").build()));
    String type = Objects.toString(req.getOrDefault("stepType", "APPROVAL"));
    if ("TASK".equals(type)) type = "INFO";
    String approverType = Objects.toString(req.getOrDefault("approverType", "DEPARTMENT_MANAGER"));
    String assignment = assignmentType(approverType);
    if (!Set.of("APPROVAL", "INFO").contains(type)
        || !Set.of("DEPARTMENT_MANAGER", "RANK_THRESHOLD", "SPECIFIC_USER", "SPECIFIC_ROLE", "DEPARTMENT_POOL").contains(approverType))
      throw error("MSG-58", "Loại bước hoặc phân công không hợp lệ", HttpStatus.BAD_REQUEST);
    Integer next =
        jdbc.queryForObject(
            "select coalesce(max(step_order),0)+1 from workflow_steps where workflow_id=?",
            Integer.class,
            workflowId);
    jdbc.update(
        "insert into workflow_steps(workflow_id,name,step_code,step_type,assignment_type,assignment_value,step_order,conditions,can_delegate,"
            + "approver_type,approver_rank_level,approver_user_id,approver_role_id,handling_department_id,fallback_user_id,sla_hours)"
            + " values(?,?,?,?,?,?::jsonb,?,?::jsonb,?,?,?,?,?,?,?,?)",
        workflowId,
        name,
        stepCode,
        type,
        assignment,
        json(assignmentValue(req)),
        req.getOrDefault("stepOrder", next),
        json(req.getOrDefault("conditions", List.of())),
        Boolean.TRUE.equals(req.get("canDelegate")),
        approverType,
        req.get("approverRankLevel"),
        refId(req, "approverUserId", "approverUser"),
        refId(req, "approverRoleId", "approverRole"),
        refId(req, "handlingDepartmentId", "handlingDepartment"),
        refId(req, "fallbackUserId", "fallbackUser"),
        req.get("slaHours"));
    return steps(workflowId).getLast();
  }

  @Transactional
  public Map<String, Object> updateStep(long workflowId, long stepId, Map<String, Object> req) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Map<String, Object> old = step(workflowId, stepId);
    String type = Objects.toString(req.getOrDefault("stepType", old.get("stepType")));
    if ("TASK".equals(type)) type = "INFO";
    String approverType = Objects.toString(req.getOrDefault("approverType", old.get("approverType")));
    Object a = assignmentType(approverType);
    if (!Set.of("APPROVAL", "INFO").contains(type)
        || !Set.of("DEPARTMENT_MANAGER", "RANK_THRESHOLD", "SPECIFIC_USER", "SPECIFIC_ROLE", "DEPARTMENT_POOL").contains(approverType))
      throw error("MSG-58", "Loại bước hoặc phân công không hợp lệ", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update workflow_steps set name=?,step_type=?,assignment_type=?,assignment_value=?::jsonb,step_order=?,conditions=?::jsonb,can_delegate=?,"
            + "approver_type=?,approver_rank_level=?,approver_user_id=?,approver_role_id=?,handling_department_id=?,fallback_user_id=?,sla_hours=?"
            + " where workflow_id=? and id=?",
        req.getOrDefault("stepName", req.getOrDefault("name", old.get("stepName"))),
        type,
        a,
        json(assignmentValue(req)),
        req.getOrDefault("stepOrder", old.get("stepOrder")),
        json(req.getOrDefault("conditions", old.get("conditions"))),
        req.getOrDefault("canDelegate", old.get("canDelegate")),
        approverType,
        req.getOrDefault("approverRankLevel", old.get("approverRankLevel")),
        req.containsKey("approverUserId") ? req.get("approverUserId") : refId(old, "approverUserId", "approverUser"),
        req.containsKey("approverRoleId") ? req.get("approverRoleId") : refId(old, "approverRoleId", "approverRole"),
        req.containsKey("handlingDepartmentId") ? req.get("handlingDepartmentId") : refId(old, "handlingDepartmentId", "handlingDepartment"),
        req.containsKey("fallbackUserId") ? req.get("fallbackUserId") : refId(old, "fallbackUserId", "fallbackUser"),
        req.getOrDefault("slaHours", old.get("slaHours")),
        workflowId,
        stepId);
    return step(workflowId, stepId);
  }

  @Transactional
  public void deleteStep(long workflowId, long stepId) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    jdbc.update("delete from workflow_steps where workflow_id=? and id=?", workflowId, stepId);
  }

  @Transactional
  public List<Map<String, Object>> reorder(long workflowId, List<Map<String, Object>> order) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    List<Long> existing =
        jdbc.query(
            "select id from workflow_steps where workflow_id=? order by step_order,id",
            (rs, i) -> rs.getLong(1),
            workflowId);
    List<Long> requested = new ArrayList<>();
    for (Map<String, Object> item : order) {
      Object id = item.get("id");
      if (!(id instanceof Number n))
        throw error("MSG-58", "Mỗi bước phải có id dạng số", HttpStatus.BAD_REQUEST);
      requested.add(n.longValue());
    }
    if (requested.size() != existing.size()
        || new HashSet<>(requested).size() != requested.size()
        || !new HashSet<>(requested).equals(new HashSet<>(existing)))
      throw error(
          "MSG-58",
          "Thứ tự phải chứa chính xác một lần tất cả bước của quy trình",
          HttpStatus.BAD_REQUEST);
    for (Long id : existing)
      jdbc.update(
          "update workflow_steps set step_order=? where workflow_id=? and id=?",
          -id,
          workflowId,
          id);
    for (int i = 0; i < requested.size(); i++)
      jdbc.update(
          "update workflow_steps set step_order=? where workflow_id=? and id=?",
          i + 1,
          workflowId,
          requested.get(i));
    return steps(workflowId);
  }

  private String json(Object x) {
    if (x == null) return "{}";
    if (x instanceof String s) return s;
    if (x.getClass().getName().equals("org.postgresql.util.PGobject")) return x.toString();
    try {
      return mapper.writeValueAsString(x);
    } catch (Exception e) {
      throw error("MSG-58", "Dữ liệu JSON không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private Map<String, Object> one(String sql, Object... args) {
    List<Map<String, Object>> r = jdbc.queryForList(sql, args);
    if (r.isEmpty())
      throw error("MSG-32", "Không tìm thấy quy trình hoặc bước", HttpStatus.NOT_FOUND);
    return r.getFirst();
  }

  private String required(Map<String, Object> m, String key) {
    if (m == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Object v = m.get(key);
    if (v == null || v.toString().isBlank())
      throw error("MSG-58", "Thiếu trường " + key, HttpStatus.BAD_REQUEST);
    return v.toString().trim();
  }

  private String requiredEither(Map<String, Object> m, String preferred, String legacy) {
    Object value = m == null ? null : m.get(preferred);
    if (value == null || value.toString().isBlank()) return required(m, legacy);
    return value.toString().trim();
  }

  private String assignmentType(String approverType) {
    return switch (approverType) {
      case "SPECIFIC_USER" -> "USER";
      case "SPECIFIC_ROLE" -> "ROLE";
      case "DEPARTMENT_MANAGER" -> "DEPARTMENT_HEAD";
      case "RANK_THRESHOLD" -> "RANK_THRESHOLD";
      case "DEPARTMENT_POOL" -> "DEPARTMENT_POOL";
      default -> null;
    };
  }

  private Map<String, Object> assignmentValue(Map<String, Object> req) {
    String approverType = Objects.toString(req.get("approverType"), "");
    Object target = switch (approverType) {
      case "SPECIFIC_USER" -> refId(req, "approverUserId", "approverUser");
      case "SPECIFIC_ROLE" -> refId(req, "approverRoleId", "approverRole");
      case "DEPARTMENT_POOL" -> refId(req, "handlingDepartmentId", "handlingDepartment");
      case "RANK_THRESHOLD" -> req.get("approverRankLevel");
      default -> null;
    };
    if (target == null) return Map.of();
    String key = switch (approverType) {
      case "SPECIFIC_USER" -> "userId";
      case "DEPARTMENT_POOL" -> "departmentId";
      case "RANK_THRESHOLD" -> "rankLevel";
      default -> "roleId";
    };
    return Map.of(key, target);
  }

  private Object refId(Map<String, Object> values, String idKey, String refKey) {
    Object id = values.get(idKey);
    if (id != null) return id;
    Object ref = values.get(refKey);
    return ref instanceof Map<?, ?> map ? map.get("id") : null;
  }

  private Long number(Object value) {
    if (value == null) return null;
    if (value instanceof Number n) return n.longValue();
    try {
      return Long.valueOf(value.toString());
    } catch (NumberFormatException ex) {
      throw error("MSG-58", "Giá trị số không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }

  /** Ghi nhật ký xuất bản/lưu trữ quy trình vào CSDL tenant (BE-89). */
  private void audit(String action, long workflowId, Object detail) {
    try {
      var authentication =
          org.springframework.security.core.context.SecurityContextHolder.getContext()
              .getAuthentication();
      if (!(authentication
          instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken token))
        return;
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail)"
              + " values(?,?,'WORKFLOW',?,?::jsonb)",
          Long.parseLong(token.getToken().getSubject()),
          action,
          Long.toString(workflowId),
          mapper.writeValueAsString(detail));
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} workflow={}", action, workflowId, ex);
    }
  }

  /** BE-77: workflow definitions are not part of a staff member's read surface. */
  private void requireWorkflowView() {
    var authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (!(authentication
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
            token))
      throw error("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
    long actor;
    try {
      actor = Long.parseLong(token.getToken().getSubject());
    } catch (RuntimeException ex) {
      throw error("MSG-16", "Danh tính phiên không hợp lệ", HttpStatus.UNAUTHORIZED);
    }
    boolean allowed = hasPermission(actor, "WORKFLOW_VIEW") || hasPermission(actor, "FORM_EDIT");
    if (!allowed) throw error("MSG-30", "Thiếu quyền WORKFLOW_VIEW", HttpStatus.FORBIDDEN);
  }

  private boolean hasPermission(long actor, String code) {
    Integer n =
        jdbc.queryForObject(
            "select count(*) from role_permissions rp where rp.permission_code=? and rp.role_id in ("
                + "select role_id from user_roles where user_id=? union "
                + "select pr.role_id from position_roles pr join users u on u.position_id=pr.position_id"
                + " where u.id=?)",
            Integer.class, code, actor, actor);
    return n != null && n > 0;
  }
}

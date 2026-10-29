package com.doan.sflow.workflow.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageMeta;
import java.sql.Statement;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowService {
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
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] s = sort == null ? new String[] {"createdAt", "desc"} : sort.split(",", -1);
    Map<String, String> cols = Map.of("id", "id", "name", "name", "createdAt", "created_at");
    String col = cols.get(s[0]);
    if (col == null || s.length != 2 || !Set.of("asc", "desc").contains(s[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q + "%";
    String where =
        " where (?::text is null or status=?) and (?::text is null or lower(name) like lower(?))";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select w.id,w.name,w.description,w.form_id as \"formId\",w.status,w.created_at as"
                + " \"createdAt\",(select count(*) from workflow_steps s where s.workflow_id=w.id)"
                + " as \"stepCount\" from workflows w"
                + where
                + " order by "
                + col
                + " "
                + s[1]
                + " limit ? offset ?",
            status,
            status,
            q,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from workflows" + where, Long.class, status, status, q, like);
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
    Map<String, Object> w =
        one(
            "select id,name,description,form_id as \"formId\",status,created_at as \"createdAt\""
                + " from workflows where id=?",
            id);
    w.put(
        "steps",
        jdbc.queryForList(
            "select id,name,step_type as \"stepType\",assignment_type as"
                + " \"assignmentType\",assignment_value as \"assignmentValue\",assignment_strategy"
                + " as \"assignmentStrategy\",step_order as \"stepOrder\",conditions,can_delegate"
                + " as \"canDelegate\" from workflow_steps where workflow_id=? order by"
                + " step_order,id",
            id));
    return w;
  }

  public List<Map<String, Object>> forms(long id) {
    detail(id);
    return jdbc.queryForList(
        "select f.id as \"formId\",f.form_code as \"formCode\",f.name as"
            + " \"formName\",f.status,f.current_version as version from form_templates f join"
            + " workflows w on w.form_id=f.id where w.id=? order by f.id",
        id);
  }

  public Map<String, Object> validation(long id) {
    Map<String, Object> workflow = detail(id);
    List<Map<String, Object>> steps = steps(id);
    List<Map<String, Object>> checks = new ArrayList<>();
    Object formId = workflow.get("formId");
    boolean formExists = formId instanceof Number;
    boolean formPublished =
        formExists
            && Boolean.TRUE.equals(
                jdbc.queryForObject(
                    "select exists(select 1 from form_templates where id=? and status='PUBLISHED')",
                    Boolean.class,
                    formId));
    boolean hasSteps = !steps.isEmpty();
    boolean validAssignments =
        steps.stream()
            .filter(s -> "APPROVAL".equals(s.get("stepType")))
            .allMatch(s -> s.get("assignmentType") != null && s.get("assignmentValue") != null);
    boolean knownAssignments =
        steps.stream()
            .filter(s -> "APPROVAL".equals(s.get("stepType")))
            .allMatch(
                s ->
                    assignmentStrategies.stream()
                        .anyMatch(
                            strategy ->
                                strategy.supports(Objects.toString(s.get("assignmentType"), ""))));
    boolean validConditions =
        steps.stream()
            .allMatch(
                s -> {
                  Object c = decodeJson(s.get("conditions"));
                  return c == null || c instanceof List<?>;
                });
    boolean hasUnconditional =
        steps.stream()
            .anyMatch(
                s -> {
                  Object c = decodeJson(s.get("conditions"));
                  return !(c instanceof List<?> list) || list.isEmpty();
                });
    checks.add(check(1, "BR-41", formExists));
    checks.add(check(2, "BR-87", hasUnconditional));
    checks.add(check(3, "FR-39", hasSteps));
    checks.add(check(4, "FR-39", validAssignments));
    checks.add(check(5, "FR-39", knownAssignments));
    checks.add(check(6, "FR-39", validConditions));
    checks.add(check(7, "BR-38", formPublished));
    int conditional =
        (int)
            steps.stream()
                .filter(
                    s -> {
                      Object c = decodeJson(s.get("conditions"));
                      return c instanceof List<?> list && !list.isEmpty();
                    })
                .count();
    Map<String, Object> summary =
        Map.of(
            "steps",
            steps.size(),
            "conditionalSteps",
            conditional,
            "minStepsPerTicket",
            Math.max(1, steps.size() - conditional),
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
      node.put("name", step.get("name"));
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
        Map.of("id", workflow.get("id"), "name", workflow.get("name")),
        "nodes",
        nodes,
        "edges",
        edges);
  }

  private Map<String, Object> check(int no, String rule, boolean passed) {
    return Map.of("no", no, "rule", rule, "passed", passed);
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> req) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = required(req, "name");
    Long formId = number(req.get("formId"));
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into workflows(name,description,form_id,status) values(?,?,?,'INACTIVE')",
                  Statement.RETURN_GENERATED_KEYS);
          p.setString(1, name);
          p.setString(
              2, req.get("description") == null ? null : String.valueOf(req.get("description")));
          p.setObject(3, formId);
          return p;
        },
        k);
    return detail(Objects.requireNonNull(k.getKey()).longValue());
  }

  @Transactional
  public Map<String, Object> update(long id, Map<String, Object> req) {
    Map<String, Object> w = detail(id);
    if ("ACTIVE".equals(w.get("status")))
      throw error("MSG-34", "Hãy ngừng kích hoạt quy trình trước khi sửa", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Long formId = number(req.containsKey("formId") ? req.get("formId") : w.get("formId"));
    jdbc.update(
        "update workflows set name=?,description=?,form_id=?,updated_at=now() where id=?",
        Objects.toString(req.getOrDefault("name", w.get("name"))),
        req.getOrDefault("description", w.get("description")),
        formId,
        id);
    return detail(id);
  }

  @Transactional
  public void delete(long id) {
    Map<String, Object> w = detail(id);
    if ("ACTIVE".equals(w.get("status")))
      throw error("MSG-34", "Không thể xóa quy trình đang hoạt động", HttpStatus.CONFLICT);
    Integer n =
        jdbc.queryForObject(
            "select count(*) from tickets where form_id=? and status not in ('DRAFT','CANCELLED')",
            Integer.class,
            w.get("formId"));
    if (n != null && n > 0)
      throw error("MSG-34", "Quy trình có đơn đang chạy", HttpStatus.CONFLICT);
    jdbc.update("delete from workflows where id=?", id);
  }

  @Transactional
  public Map<String, Object> setActive(long id, boolean active) {
    Map<String, Object> w = detail(id);
    if (active) {
      Map<String, Object> result = validation(id);
      if (!Boolean.TRUE.equals(result.get("valid")))
        throw error(
            "MSG-82",
            "Quy trình chưa đạt các điều kiện kiểm tra để kích hoạt",
            HttpStatus.UNPROCESSABLE_ENTITY);
    }
    jdbc.update("update workflows set status=? where id=?", active ? "ACTIVE" : "INACTIVE", id);
    return detail(id);
  }

  @Transactional
  public Map<String, Object> duplicate(long id) {
    Map<String, Object> src = detail(id);
    Map<String, Object> req = new HashMap<>(src);
    req.put("name", src.get("name") + " (bản sao)");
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
    return one(
        "select id,name,step_type as \"stepType\",assignment_type as"
            + " \"assignmentType\",assignment_value as \"assignmentValue\",assignment_strategy as"
            + " \"assignmentStrategy\",step_order as \"stepOrder\",conditions,can_delegate as"
            + " \"canDelegate\" from workflow_steps where workflow_id=? and id=?",
        workflowId,
        stepId);
  }

  public List<Map<String, Object>> conditionFields(long workflowId) {
    Map<String, Object> w = detail(workflowId);
    Object form = w.get("formId");
    if (!(form instanceof Number n)) return List.of();
    return jdbc.queryForList(
        "select field_key as \"fieldKey\",label,field_type as \"fieldType\",required from"
            + " form_fields where form_id=? order by sort_order,id",
        n.longValue());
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
    String type = Objects.toString(req.get("assignmentType"), "");
    long submitter =
        req.get("submitterId") instanceof Number n
            ? n.longValue()
            : req.get("userId") instanceof Number n ? n.longValue() : 0L;
    if (submitter <= 0)
      throw error("MSG-58", "Cần submitterId để xem trước người xử lý", HttpStatus.BAD_REQUEST);
    Object raw = req.get("assignmentValue");
    List<Long> ids =
        assignmentStrategies.stream()
            .filter(s -> s.supports(type))
            .findFirst()
            .orElseThrow(
                () -> error("MSG-58", "Loại phân công không hợp lệ", HttpStatus.BAD_REQUEST))
            .resolve(submitter, decodeJson(raw));
    if (ids.isEmpty()) return List.of();
    return jdbc.queryForList(
        "select id,username,full_name as \"fullName\",department_id as \"departmentId\" from users"
            + " where id in ("
            + String.join(",", Collections.nCopies(ids.size(), "?"))
            + ") order by full_name,id",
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
    Object input = req.get("data");
    if (!(input instanceof Map<?, ?> values))
      throw error("MSG-58", "data phải là object", HttpStatus.BAD_REQUEST);
    Object decoded = decodeJson(raw);
    if (!(decoded instanceof List<?> conditions))
      throw error("MSG-58", "conditions phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> results = new ArrayList<>();
    boolean passed = true;
    for (Object c : conditions) {
      if (!(c instanceof Map<?, ?> m))
        throw error("MSG-58", "Điều kiện không hợp lệ", HttpStatus.BAD_REQUEST);
      String key = Objects.toString(m.get("fieldKey"), "");
      String op = Objects.toString(m.get("operator"), "eq");
      Object actual = values.get(key), expected = m.get("value");
      boolean result = evaluate(actual, expected, op);
      passed &= result;
      results.add(Map.of("fieldKey", key, "operator", op, "passed", result));
    }
    return Map.of("passed", passed, "results", results);
  }

  private boolean evaluate(Object actual, Object expected, String op) {
    if ("isEmpty".equals(op)) return actual == null || actual.toString().isBlank();
    if (actual == null) return false;
    int cmp;
    if (actual instanceof Number a && expected instanceof Number b)
      cmp = Double.compare(a.doubleValue(), b.doubleValue());
    else cmp = String.valueOf(actual).compareToIgnoreCase(String.valueOf(expected));
    return switch (op) {
      case "eq", "equals" -> Objects.equals(String.valueOf(actual), String.valueOf(expected));
      case "ne", "notEquals" -> !Objects.equals(String.valueOf(actual), String.valueOf(expected));
      case "gt" -> cmp > 0;
      case "gte" -> cmp >= 0;
      case "lt" -> cmp < 0;
      case "lte" -> cmp <= 0;
      case "contains" ->
          actual
              .toString()
              .toLowerCase(Locale.ROOT)
              .contains(Objects.toString(expected, "").toLowerCase(Locale.ROOT));
      default ->
          throw error("MSG-58", "Toán tử điều kiện không được hỗ trợ", HttpStatus.BAD_REQUEST);
    };
  }

  private void editable(long workflowId) {
    if ("ACTIVE".equals(detail(workflowId).get("status")))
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
    if ("ACTIVE".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = required(req, "name");
    String type = Objects.toString(req.getOrDefault("stepType", "APPROVAL"));
    String assignment =
        req.get("assignmentType") == null ? null : String.valueOf(req.get("assignmentType"));
    if (!Set.of("APPROVAL", "INFO").contains(type)
        || assignment != null
            && !Set.of("ROLE", "USER", "DEPARTMENT_HEAD", "DIRECT_MANAGER", "SUBMITTER_DEPT_HEAD")
                .contains(assignment)
        || "APPROVAL".equals(type) && assignment == null)
      throw error("MSG-58", "Loại bước hoặc phân công không hợp lệ", HttpStatus.BAD_REQUEST);
    Integer next =
        jdbc.queryForObject(
            "select coalesce(max(step_order),0)+1 from workflow_steps where workflow_id=?",
            Integer.class,
            workflowId);
    jdbc.update(
        "insert into"
            + " workflow_steps(workflow_id,name,step_type,assignment_type,assignment_value,step_order,conditions,can_delegate)"
            + " values(?,?,?, ?,?::jsonb,?,?::jsonb,?)",
        workflowId,
        name,
        type,
        assignment,
        json(req.get("assignmentValue")),
        req.getOrDefault("stepOrder", next),
        json(req.getOrDefault("conditions", List.of())),
        Boolean.TRUE.equals(req.get("canDelegate")));
    return steps(workflowId).getLast();
  }

  @Transactional
  public Map<String, Object> updateStep(long workflowId, long stepId, Map<String, Object> req) {
    Map<String, Object> w = detail(workflowId);
    if ("ACTIVE".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Map<String, Object> old =
        one(
            "select id,name,step_type as \"stepType\",assignment_type as"
                + " \"assignmentType\",assignment_value as \"assignmentValue\",step_order as"
                + " \"stepOrder\",conditions,can_delegate as \"canDelegate\" from workflow_steps"
                + " where workflow_id=? and id=?",
            workflowId,
            stepId);
    String type = Objects.toString(req.getOrDefault("stepType", old.get("stepType")));
    Object a =
        req.containsKey("assignmentType") ? req.get("assignmentType") : old.get("assignmentType");
    if (!Set.of("APPROVAL", "INFO").contains(type) || "APPROVAL".equals(type) && a == null)
      throw error("MSG-58", "Loại bước hoặc phân công không hợp lệ", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update workflow_steps set"
            + " name=?,step_type=?,assignment_type=?,assignment_value=?::jsonb,step_order=?,conditions=?::jsonb,can_delegate=?"
            + " where workflow_id=? and id=?",
        req.getOrDefault("name", old.get("name")),
        type,
        a,
        json(req.getOrDefault("assignmentValue", old.get("assignmentValue"))),
        req.getOrDefault("stepOrder", old.get("stepOrder")),
        json(req.getOrDefault("conditions", old.get("conditions"))),
        req.getOrDefault("canDelegate", old.get("canDelegate")),
        workflowId,
        stepId);
    return step(workflowId, stepId);
  }

  @Transactional
  public void deleteStep(long workflowId, long stepId) {
    Map<String, Object> w = detail(workflowId);
    if ("ACTIVE".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    jdbc.update("delete from workflow_steps where workflow_id=? and id=?", workflowId, stepId);
  }

  @Transactional
  public List<Map<String, Object>> reorder(long workflowId, List<Map<String, Object>> order) {
    Map<String, Object> w = detail(workflowId);
    if ("ACTIVE".equals(w.get("status")))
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
}

package com.doan.sflow.workflow.service;

import com.doan.sflow.domain.entity.Department;
import com.doan.sflow.domain.entity.Role;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.entity.Workflow;
import com.doan.sflow.domain.entity.WorkflowStep;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.FieldErrorDetail;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.workflow.repository.CandidateKind;
import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import com.doan.sflow.workflow.repository.WorkflowListFilter;
import com.doan.sflow.workflow.repository.WorkflowRepository;
import com.doan.sflow.workflow.repository.WorkflowStepRepository;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class WorkflowService {
  private static final Logger log = LoggerFactory.getLogger(WorkflowService.class);

  /** Các khoá sort được phép từ hợp đồng frontend; repository tự ánh xạ sang cột HQL. */
  private static final Set<String> SORT_KEYS =
      Set.of("id", "name", "workflowCode", "workflowName", "createdAt");

  private final WorkflowJpaSupport jpa;
  private final WorkflowRepository workflowRepository;
  private final WorkflowStepRepository stepRepository;
  private final List<AssignmentStrategy> assignmentStrategies;
  private final ObjectMapper mapper;

  public WorkflowService(
      WorkflowJpaSupport jpa,
      WorkflowRepository workflowRepository,
      WorkflowStepRepository stepRepository,
      List<AssignmentStrategy> assignmentStrategies,
      ObjectMapper mapper) {
    this.jpa = jpa;
    this.workflowRepository = workflowRepository;
    this.stepRepository = stepRepository;
    this.assignmentStrategies = assignmentStrategies;
    this.mapper = mapper;
  }

  public PageResult<Map<String, Object>> list(
      int page, int size, String q, String status, String sort) {
    requireWorkflowView();
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] s = sort == null ? new String[] {"createdAt", "desc"} : sort.split(",", -1);
    if (!SORT_KEYS.contains(s[0]) || s.length != 2 || !Set.of("asc", "desc").contains(s[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q.trim() + "%";
    Set<String> statuses =
        status == null || status.isBlank()
            ? Set.of("DRAFT", "PUBLISHED")
            : new LinkedHashSet<>(Arrays.asList(status.split(",")));
    if (!Set.of("DRAFT", "PUBLISHED", "ARCHIVED").containsAll(statuses))
      throw error("MSG-58", "Trạng thái quy trình không hợp lệ", HttpStatus.BAD_REQUEST);
    WorkflowListFilter filter =
        new WorkflowListFilter(statuses, q, like, page, size, s[0], s[1]);

    List<Map<String, Object>> data = jpa.findWorkflowPage(filter);
    data.forEach(this::normalizeWorkflowRow);

    long totalElements = jpa.countWorkflows(filter);
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(totalElements)
            .totalPages((int) Math.ceil(totalElements / (double) size))
            .sort(s[0] + "," + s[1])
            .build());
  }

  public Map<String, Object> detail(long id) {
    requireWorkflowView();
    Map<String, Object> workflow = jpa.findWorkflowRow(id);
    if (workflow == null || workflow.isEmpty())
      throw error("MSG-32", "Không tìm thấy quy trình hoặc bước", HttpStatus.NOT_FOUND);
    normalizeWorkflowRow(workflow);
    workflow.put("steps", stepRows(id));
    return workflow;
  }

  private List<Map<String, Object>> stepRows(long workflowId) {
    List<Map<String, Object>> rows = jpa.findStepRows(workflowId);
    for (Map<String, Object> row : rows) {
      row.put("approverUser", person(row.remove("approverUserId"), row.remove("approverUserName")));
      row.put("approverRole", person(row.remove("approverRoleId"), row.remove("approverRoleName")));
      row.put(
          "handlingDepartment",
          person(row.remove("handlingDepartmentId"), row.remove("handlingDepartmentName")));
      row.put("fallbackUser", person(row.remove("fallbackUserId"), row.remove("fallbackUserName")));
      row.put("conditions", decodeJson(row.get("conditions")));
    }
    return rows;
  }

  private Map<String, Object> person(Object id, Object name) {
    if (!(id instanceof Number number)) return null;
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", number.longValue());
    result.put("name", Objects.toString(name, ""));
    return result;
  }

  private void normalizeWorkflowRow(Map<String, Object> row) {
    Object creatorId = row.remove("createdById");
    Object creatorName = row.remove("createdByName");
    row.put("createdBy", person(creatorId, creatorName));
  }

  public List<Map<String, Object>> forms(long id) {
    detail(id);
    return jpa.findWorkflowForms(id);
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
      // Contract FE /api/workflows/{id}/diagram: mỗi node có `conditions` (đã decode ở stepRows).
      node.put("conditions", step.get("conditions"));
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
    if (workflowRepository.existsByWorkflowCode(code))
      throw new BusinessException(
          "MSG-61",
          "Mã quy trình đã tồn tại",
          HttpStatus.CONFLICT,
          List.of(FieldErrorDetail.builder().key("workflowCode").message("Mã quy trình đã tồn tại").build()));
    OffsetDateTime now = OffsetDateTime.now();
    Workflow workflow =
        workflowRepository.save(
            Workflow.builder()
                .workflowCode(code)
                .name(name)
                .description(req.get("description") == null ? null : String.valueOf(req.get("description")))
                .formId(number(req.get("formId")))
                .status("DRAFT")
                .createdAt(now)
                .updatedAt(now)
                .build());
    return detail(workflow.getId());
  }

  @Transactional
  public Map<String, Object> update(long id, Map<String, Object> req) {
    Map<String, Object> w = detail(id);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Hãy ngừng kích hoạt quy trình trước khi sửa", HttpStatus.CONFLICT);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Long formId = number(req.containsKey("formId") ? req.get("formId") : w.get("formId"));
    Workflow workflow =
        workflowRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy quy trình", HttpStatus.NOT_FOUND));
    workflow.setName(Objects.toString(req.getOrDefault("workflowName", req.getOrDefault("name", w.get("workflowName")))));
    Object description = req.getOrDefault("description", w.get("description"));
    workflow.setDescription(description == null ? null : String.valueOf(description));
    workflow.setFormId(formId);
    workflow.setUpdatedAt(OffsetDateTime.now());
    workflowRepository.save(workflow);
    return detail(id);
  }

  @Transactional
  public void delete(long id) {
    Map<String, Object> w = detail(id);
    String status = Objects.toString(w.get("status"), "");
    if (!"DRAFT".equals(status) && !"ARCHIVED".equals(status))
      throw error("MSG-34", "Chỉ có thể xoá quy trình nháp hoặc đã lưu trữ", HttpStatus.CONFLICT);
    List<Map<String, Object>> forms = jpa.findFormsUsingWorkflow(id);
    if (!forms.isEmpty())
      throw new BusinessException(
          "MSG-89",
          "Quy trình đang được mẫu đơn sử dụng",
          HttpStatus.UNPROCESSABLE_ENTITY,
          List.of(FieldErrorDetail.builder().key("forms").message(forms.toString()).build()));
    long running = jpa.countRunningTickets(id);
    if (running > 0)
      throw error("MSG-34", "Quy trình có đơn đang chạy", HttpStatus.CONFLICT);
    workflowRepository.deleteById(id);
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
    Workflow workflow =
        workflowRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy quy trình", HttpStatus.NOT_FOUND));
    workflow.setStatus(active ? "PUBLISHED" : "ARCHIVED");
    workflowRepository.save(workflow);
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
    Long formId = jpa.findLatestFormId(workflowId);
    if (formId == null) return List.of();
    List<Map<String, Object>> fields = jpa.findConditionFields(formId);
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
    WorkflowStep step =
        stepRepository
            .findByWorkflowIdAndId(workflowId, stepId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy bước quy trình", HttpStatus.NOT_FOUND));
    step.setAssignmentStrategy(type);
    stepRepository.save(step);
    return step(workflowId, stepId);
  }

  @Transactional
  public Map<String, Object> delegate(long workflowId, long stepId, Map<String, Object> req) {
    editable(workflowId);
    step(workflowId, stepId);
    boolean enabled = !Boolean.FALSE.equals(req.get("canDelegate"));
    WorkflowStep step =
        stepRepository
            .findByWorkflowIdAndId(workflowId, stepId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy bước quy trình", HttpStatus.NOT_FOUND));
    step.setCanDelegate(enabled);
    stepRepository.save(step);
    return step(workflowId, stepId);
  }

  public List<Map<String, Object>> candidatesPreview(long workflowId, Map<String, Object> req) {
    detail(workflowId);
    String approver = Objects.toString(req.get("approverType"), "");
    Object arg;
    List<Long> ids;
    switch (approver) {
      case "SPECIFIC_USER" -> {
        arg = number(req.get("approverUserId"));
        ids = candidateIds(CandidateKind.SPECIFIC_USER, arg);
      }
      case "SPECIFIC_ROLE" -> {
        arg = number(req.get("approverRoleId"));
        ids = candidateIds(CandidateKind.SPECIFIC_ROLE, arg);
      }
      case "DEPARTMENT_POOL" -> {
        arg = number(req.get("handlingDepartmentId"));
        ids = candidateIds(CandidateKind.DEPARTMENT_POOL, arg);
      }
      case "DEPARTMENT_MANAGER" -> {
        arg = number(req.get("sampleRequesterId"));
        ids = candidateIds(CandidateKind.DEPARTMENT_MANAGER, arg);
      }
      case "RANK_THRESHOLD" -> {
        arg = integer(req.get("approverRankLevel"));
        ids = candidateIds(CandidateKind.RANK_THRESHOLD, arg);
      }
      default -> throw error("MSG-58", "Loại người xử lý không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (ids.isEmpty()) return List.of();
    return jpa.findApproverCandidates(ids);
  }

  private List<Long> candidateIds(CandidateKind kind, Object value) {
    if (value == null) return List.of();
    return jpa.findCandidateIds(kind, value);
  }

  @Transactional
  public Map<String, Object> setConditions(long workflowId, long stepId, Map<String, Object> req) {
    editable(workflowId);
    step(workflowId, stepId);
    Object conditions = req.get("conditions");
    if (!(conditions instanceof List<?>))
      throw error("MSG-58", "conditions phải là mảng", HttpStatus.BAD_REQUEST);
    WorkflowStep step =
        stepRepository
            .findByWorkflowIdAndId(workflowId, stepId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy bước quy trình", HttpStatus.NOT_FOUND));
    step.setConditions(json(conditions));
    stepRepository.save(step);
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
    if (stepRepository.countByWorkflowId(workflowId) >= 7)
      throw error("MSG-90", "Đã đạt giới hạn 7 bước mỗi quy trình", HttpStatus.UNPROCESSABLE_ENTITY);
    if (stepRepository.existsByWorkflowIdAndStepCode(workflowId, stepCode))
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
    Integer next = stepRepository.findNextStepOrder(workflowId);
    Workflow workflow = jpa.getReference(Workflow.class, workflowId);
    stepRepository.save(
        WorkflowStep.builder()
            .workflow(workflow)
            .name(name)
            .stepCode(stepCode)
            .stepType(type)
            .assignmentType(assignment)
            .assignmentValue(json(assignmentValue(req)))
            .stepOrder(integer(req.getOrDefault("stepOrder", next)))
            .conditions(json(req.getOrDefault("conditions", List.of())))
            .canDelegate(Boolean.TRUE.equals(req.get("canDelegate")))
            .approverType(approverType)
            .approverRankLevel(integer(req.get("approverRankLevel")))
            .approverUser(ref(User.class, refId(req, "approverUserId", "approverUser")))
            .approverRole(ref(Role.class, refId(req, "approverRoleId", "approverRole")))
            .handlingDepartment(ref(Department.class, refId(req, "handlingDepartmentId", "handlingDepartment")))
            .fallbackUser(ref(User.class, refId(req, "fallbackUserId", "fallbackUser")))
            .slaHours(integer(req.get("slaHours")))
            .createdAt(OffsetDateTime.now())
            .build());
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
    WorkflowStep step =
        stepRepository
            .findByWorkflowIdAndId(workflowId, stepId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy bước quy trình", HttpStatus.NOT_FOUND));
    step.setName(Objects.toString(req.getOrDefault("stepName", req.getOrDefault("name", old.get("stepName")))));
    step.setStepType(type);
    step.setAssignmentType(Objects.toString(a));
    step.setAssignmentValue(json(assignmentValue(req)));
    step.setStepOrder(integer(req.getOrDefault("stepOrder", old.get("stepOrder"))));
    step.setConditions(json(req.getOrDefault("conditions", old.get("conditions"))));
    step.setCanDelegate(Boolean.TRUE.equals(req.getOrDefault("canDelegate", old.get("canDelegate"))));
    step.setApproverType(approverType);
    step.setApproverRankLevel(integer(req.getOrDefault("approverRankLevel", old.get("approverRankLevel"))));
    step.setApproverUser(
        ref(User.class, req.containsKey("approverUserId") ? req.get("approverUserId") : refId(old, "approverUserId", "approverUser")));
    step.setApproverRole(
        ref(Role.class, req.containsKey("approverRoleId") ? req.get("approverRoleId") : refId(old, "approverRoleId", "approverRole")));
    step.setHandlingDepartment(
        ref(Department.class, req.containsKey("handlingDepartmentId") ? req.get("handlingDepartmentId") : refId(old, "handlingDepartmentId", "handlingDepartment")));
    step.setFallbackUser(
        ref(User.class, req.containsKey("fallbackUserId") ? req.get("fallbackUserId") : refId(old, "fallbackUserId", "fallbackUser")));
    step.setSlaHours(integer(req.getOrDefault("slaHours", old.get("slaHours"))));
    stepRepository.save(step);
    return step(workflowId, stepId);
  }

  @Transactional
  public void deleteStep(long workflowId, long stepId) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    stepRepository.deleteByWorkflowIdAndId(workflowId, stepId);
  }

  @Transactional
  public List<Map<String, Object>> reorder(long workflowId, List<Map<String, Object>> order) {
    Map<String, Object> w = detail(workflowId);
    if (!"DRAFT".equals(w.get("status")))
      throw error("MSG-34", "Quy trình đang hoạt động", HttpStatus.CONFLICT);
    List<Long> existing = stepRepository.findIdsByWorkflowIdOrderByStepOrder(workflowId);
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
    Map<Long, WorkflowStep> byId =
        new HashMap<>();
    stepRepository.findAllById(existing).forEach(step -> byId.put(step.getId(), step));
    for (Long id : existing) byId.get(id).setStepOrder(-id.intValue());
    stepRepository.flush();
    for (int i = 0; i < requested.size(); i++) byId.get(requested.get(i)).setStepOrder(i + 1);
    stepRepository.saveAll(byId.values());
    return steps(workflowId);
  }

  private String json(Object x) {
    if (x == null) return "{}";
    if (x instanceof String s) return s;
    try {
      return mapper.writeValueAsString(x);
    } catch (Exception e) {
      throw error("MSG-58", "Dữ liệu JSON không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private <T> T ref(Class<T> type, Object id) {
    if (id == null) return null;
    Long value = number(id);
    return value == null ? null : jpa.getReference(type, value);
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

  private Integer integer(Object value) {
    Long n = number(value);
    return n == null ? null : n.intValue();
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
      jpa.save(
          TenantAuditLog.builder()
              .actorUserId(Long.parseLong(token.getToken().getSubject()))
              .action(action)
              .entityType("WORKFLOW")
              .targetId(Long.toString(workflowId))
              .detail(mapper.writeValueAsString(detail))
              .createdAt(OffsetDateTime.now())
              .build());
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
    return jpa.hasPermission(actor, code);
  }
}

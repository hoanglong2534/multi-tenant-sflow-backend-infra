package com.doan.sflow.form.service;

import com.doan.sflow.domain.entity.FormCategory;
import com.doan.sflow.domain.entity.FormField;
import com.doan.sflow.domain.entity.FormTemplate;
import com.doan.sflow.domain.entity.FormVersion;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.Workflow;
import com.doan.sflow.domain.entity.WorkflowStep;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.form.repository.FormCategoryRepository;
import com.doan.sflow.form.repository.FormFieldRepository;
import com.doan.sflow.form.repository.FormJpaSupport;
import com.doan.sflow.form.repository.FormListFilter;
import com.doan.sflow.form.repository.FormTemplateRepository;
import com.doan.sflow.form.repository.FormVersionRepository;
import com.doan.sflow.form.repository.TenantAuditLogRepository;
import com.doan.sflow.form.repository.TicketLookupRepository;
import com.doan.sflow.form.repository.UserLookupRepository;
import com.doan.sflow.form.repository.WorkflowLookupRepository;
import com.doan.sflow.form.repository.WorkflowStepRepository;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class FormService {
  private static final Logger log = LoggerFactory.getLogger(FormService.class);
  private static final Set<String> FIELD_TYPES =
      Set.of(
          "TEXT",
          "TEXTAREA",
          "NUMBER",
          "DATE",
          "SELECT",
          "MULTISELECT",
          "CHECKBOX",
          "FILE",
          "USER_PICKER",
          "DEPARTMENT_PICKER");
  private static final Set<String> RUNNING_STATUSES = Set.of("PENDING", "REVISION_REQUESTED");

  private static final Set<String> SORT_KEYS =
      Set.of("id", "formCode", "formName", "name", "updatedAt", "createdAt");

  private final FormCategoryRepository categoryRepository;
  private final FormTemplateRepository templateRepository;
  private final FormFieldRepository fieldRepository;
  private final FormVersionRepository versionRepository;
  private final WorkflowLookupRepository workflowRepository;
  private final WorkflowStepRepository workflowStepRepository;
  private final UserLookupRepository userRepository;
  private final TicketLookupRepository ticketRepository;
  private final TenantAuditLogRepository auditRepository;
  private final FormJpaSupport formJpaSupport;
  private final ObjectMapper mapper;

  public FormService(
      FormCategoryRepository categoryRepository,
      FormTemplateRepository templateRepository,
      FormFieldRepository fieldRepository,
      FormVersionRepository versionRepository,
      WorkflowLookupRepository workflowRepository,
      WorkflowStepRepository workflowStepRepository,
      UserLookupRepository userRepository,
      TicketLookupRepository ticketRepository,
      TenantAuditLogRepository auditRepository,
      FormJpaSupport formJpaSupport,
      ObjectMapper mapper) {
    this.categoryRepository = categoryRepository;
    this.templateRepository = templateRepository;
    this.fieldRepository = fieldRepository;
    this.versionRepository = versionRepository;
    this.workflowRepository = workflowRepository;
    this.workflowStepRepository = workflowStepRepository;
    this.userRepository = userRepository;
    this.ticketRepository = ticketRepository;
    this.auditRepository = auditRepository;
    this.formJpaSupport = formJpaSupport;
    this.mapper = mapper;
  }

  public List<Map<String, Object>> categories() {
    List<Map<String, Object>> rows = categoryRepository.findCategoryRows();
    Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
    for (var row : rows) {
      row.put("children", new ArrayList<Map<String, Object>>());
      index.put(((Number) row.get("id")).longValue(), row);
    }
    List<Map<String, Object>> roots = new ArrayList<>();
    for (var row : rows) {
      Object parent = row.get("parentId");
      if (parent instanceof Number number && index.containsKey(number.longValue()))
        ((List<Map<String, Object>>) index.get(number.longValue()).get("children")).add(row);
      else roots.add(row);
    }
    return roots;
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> req) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = reqStringAlias(req, "name", "categoryName");
    if (name.length() > 100)
      throw error("MSG-58", "categoryName không được vượt quá 100 ký tự", HttpStatus.BAD_REQUEST);
    String code =
        Objects.toString(
                req.getOrDefault(
                    "categoryCode", "CAT_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()))
            .trim();
    if (!code.matches("[A-Z0-9_-]{2,30}"))
      throw error("MSG-58", "categoryCode không đúng định dạng", HttpStatus.BAD_REQUEST);
    if (categoryRepository.existsByCategoryCode(code))
      throw error("MSG-61", "Mã lĩnh vực đã tồn tại", HttpStatus.CONFLICT);
    Long parent = id(req.get("parentId"));
    int level = 1;
    if (parent != null) {
      level = categoryLevel(parent) + 1;
      if (level > 5)
        throw error(
            "MSG-76", "Lĩnh vực không được vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    int finalLevel = level;
    FormCategory entity =
        FormCategory.builder()
            .categoryCode(code)
            .name(name)
            .parent(parent == null ? null : categoryRepository.getReferenceById(parent))
            .sortOrder(integer(req.getOrDefault("sortOrder", 0)))
            .level(finalLevel)
            .build();
    FormCategory created = categoryRepository.save(entity);
    Map<String, Object> result = category(created.getId());
    audit("ORG_CHANGE", "FORM_CATEGORY", result.get("id"), Map.of("action", "CREATE", "name", name));
    return result;
  }

  public Map<String, Object> category(long id) {
    Map<String, Object> row = categoryRepository.findCategoryRow(id);
    if (row == null || row.isEmpty())
      throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return row;
  }

  @Transactional
  public Map<String, Object> updateCategory(long id, Map<String, Object> req) {
    Map<String, Object> current = category(id);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Object requestedName = req.containsKey("name") ? req.get("name") : req.get("categoryName");
    String name =
        requestedName == null
            ? String.valueOf(current.get("name"))
            : requestedName.toString().trim();
    if (name.isBlank() || name.length() > 100)
      throw error("MSG-58", "categoryName phải từ 1 đến 100 ký tự", HttpStatus.BAD_REQUEST);
    FormCategory entity =
        categoryRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy lĩnh vực", HttpStatus.NOT_FOUND));
    entity.setName(name);
    entity.setSortOrder(integer(req.getOrDefault("sortOrder", current.get("sortOrder"))));
    categoryRepository.save(entity);
    Map<String, Object> updated = category(id);
    audit("ORG_CHANGE", "FORM_CATEGORY", id, Map.of("action", "UPDATE", "name", name));
    return updated;
  }

  @Transactional
  public void reorderCategories(List<Map<String, Object>> items) {
    Set<Long> seen = new HashSet<>();
    for (Map<String, Object> item : items) {
      long id = requiredId(item, "id");
      if (!seen.add(id))
        throw error("MSG-58", "Danh sách lĩnh vực bị trùng ID", HttpStatus.BAD_REQUEST);
      category(id);
      FormCategory entity =
        categoryRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy lĩnh vực", HttpStatus.NOT_FOUND));
      entity.setSortOrder(integer(item.get("sortOrder")));
      categoryRepository.save(entity);
    }
    audit("ORG_CHANGE", "FORM_CATEGORY", null, Map.of("action", "REORDER", "items", items));
  }

  @Transactional
  public void deleteCategory(long id) {
    category(id);
    // BE-78: bản mẫu đã lưu trữ và không còn đơn tham chiếu không được chặn xoá lĩnh vực.
    List<FormTemplate> archived = templateRepository.findByCategoryIdAndStatus(id, "ARCHIVED");
    for (FormTemplate form : archived) {
      if (ticketRepository.countByFormId(form.getId()) == 0) delete(form.getId());
    }
    long used = categoryRepository.countByParentId(id) + categoryRepository.countFormsByCategoryId(id);
    if (used > 0)
      throw error("MSG-34", "Lĩnh vực đang có lĩnh vực con hoặc mẫu đơn", HttpStatus.CONFLICT);
    categoryRepository.deleteById(id);
    audit("ORG_CHANGE", "FORM_CATEGORY", id, Map.of("action", "DELETE"));
  }

  public PageResult<Map<String, Object>> list(
      int page,
      int size,
      List<String> requestedStatuses,
      List<Long> categoryIds,
      String formType,
      Long workflowId,
      String q,
      String sort) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] parts = sort == null ? new String[] {"updatedAt", "desc"} : sort.split(",", -1);
    if (!SORT_KEYS.contains(parts[0]) || parts.length != 2 || !Set.of("asc", "desc").contains(parts[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    Set<String> statuses =
        requestedStatuses == null || requestedStatuses.isEmpty()
            ? new LinkedHashSet<>(List.of("DRAFT", "PUBLISHED"))
            : new LinkedHashSet<>(requestedStatuses);
    if (statuses.isEmpty() || !Set.of("DRAFT", "PUBLISHED", "ARCHIVED").containsAll(statuses))
      throw error("MSG-58", "Trạng thái mẫu đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    if (formType != null && !formType.isBlank()) formType = formType(formType);
    List<Long> selectedCategories =
        categoryIds == null
            ? List.of()
            : categoryIds.stream().filter(Objects::nonNull).distinct().toList();
    String like = q == null ? null : "%" + q.trim() + "%";
    FormListFilter filter =
        new FormListFilter(
            statuses, selectedCategories, formType, workflowId, like, parts[0], parts[1], page, size);

    List<Map<String, Object>> data =
        formJpaSupport.findRows(filter).stream().map(this::normalizeFormRow).toList();
    long total = formJpaSupport.countRows(filter);
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort(parts[0] + "," + parts[1])
            .build());
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> req, long actor) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = reqStringAlias(req, "name", "formName");
    validateFormName(name);
    Long category = id(req.get("categoryId"));
    if (category != null) category(category);
    String code =
        Objects.toString(
                req.getOrDefault(
                    "formCode", "F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()))
            .trim();
    if (code.isBlank()) throw error("MSG-58", "Thiếu trường formCode", HttpStatus.BAD_REQUEST);
    if (code.length() > 30 || !code.matches("[A-Z0-9_-]{2,30}"))
      throw error("MSG-58", "formCode không đúng định dạng", HttpStatus.BAD_REQUEST);
    if (templateRepository.existsByFormCode(code))
      throw error("MSG-86", "Mã mẫu đơn đã tồn tại", HttpStatus.BAD_REQUEST);
    String type = formType(req.get("formType"));
    Long workflowId = id(req.get("workflowId"));
    OffsetDateTime now = OffsetDateTime.now();
    FormTemplate entity =
        FormTemplate.builder()
            .formCode(code)
            .category(category == null ? null : categoryRepository.getReferenceById(category))
            .name(name)
            .description(req.get("description") == null ? null : String.valueOf(req.get("description")))
            .formType(type)
            .createdBy(actor)
            .status("DRAFT")
            .version(1)
            .currentVersion(1)
            .createdAt(now)
            .updatedAt(now)
            .build();
    FormTemplate saved = templateRepository.save(entity);
    if (workflowId != null) assignWorkflow(saved.getId(), workflowId);
    Map<String, Object> result = saveResult(saved.getId(), Map.of());
    audit("FORM_CREATE", "FORM", saved.getId(), Map.of("formCode", code, "name", name));
    return result;
  }

  public Map<String, Object> detail(long id) {
    Map<String, Object> form = normalizeFormRow(formRow(id));
    List<Map<String, Object>> fields =
        fieldRepository.findFieldRows(id).stream().map(this::fieldContract).toList();
    form.put("fields", fields);
    form.put("latestVersionId", form.get("id"));
    form.put("ticketCountOfCode", form.get("ticketCount"));
    return form;
  }

  @Transactional
  public Map<String, Object> update(long id, Map<String, Object> req) {
    Map<String, Object> old = detail(id);
    Map<String, Object> editable = editableVersion(old);
    long target = ((Number) editable.get("id")).longValue();
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Long categoryId = id(req.getOrDefault("categoryId", old.get("categoryId")));
    if (categoryId != null) category(categoryId);
    Object requestedName = req.containsKey("name") ? req.get("name") : req.get("formName");
    String name =
        requestedName == null ? String.valueOf(old.get("name")) : requestedName.toString().trim();
    validateFormName(name);
    String type =
        req.containsKey("formType")
            ? formType(req.get("formType"))
            : String.valueOf(old.get("formType"));
    FormTemplate entity =
        templateRepository
            .findById(target)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND));
    entity.setName(name);
    entity.setCategory(categoryId == null ? null : categoryRepository.getReferenceById(categoryId));
    entity.setDescription(req.getOrDefault("description", old.get("description")) == null
        ? null : String.valueOf(req.getOrDefault("description", old.get("description"))));
    entity.setFormType(type);
    entity.setUpdatedAt(OffsetDateTime.now());
    templateRepository.save(entity);
    if (req.containsKey("workflowId")) assignWorkflow(target, id(req.get("workflowId")));
    Map<String, Object> result = saveResult(target, editable);
    audit("FORM_EDIT", "FORM", target, Map.of("action", "UPDATE", "name", name));
    return result;
  }

  @Transactional
  public void delete(long id) {
    Map<String, Object> form = detail(id);
    if (!Set.of("DRAFT", "ARCHIVED").contains(String.valueOf(form.get("status"))))
      throw error(
          "MSG-34",
          "Chỉ có thể xoá mẫu đơn ở trạng thái nháp hoặc đã lưu trữ",
          HttpStatus.CONFLICT);
    if (ticketRepository.countByFormId(id) > 0)
      throw error("MSG-34", "Mẫu đơn đã có đơn tham chiếu", HttpStatus.CONFLICT);
    fieldRepository.deleteByFormId(id);
    versionRepository.deleteByFormId(id);
    templateRepository.deleteById(id);
    workflowRepository.clearFormLink(id);
    audit("FORM_ARCHIVE", "FORM", id, Map.of("action", "DELETE"));
  }

  @Transactional
  public Map<String, Object> replaceFields(long id, List<Map<String, Object>> fields) {
    Map<String, Object> editable = editableVersion(detail(id));
    long target = ((Number) editable.get("id")).longValue();
    Set<String> keys = new HashSet<>();
    fieldRepository.deleteByFormId(target);
    // Spring Data xoá theo derived query chỉ xếp DELETE vào hàng đợi; flush ngay để DELETE chạy
    // trước INSERT khi khôi phục snapshot có cùng field_key (tránh trùng unique constraint).
    fieldRepository.flush();
    FormTemplate form = templateRepository.getReferenceById(target);
    int order = 0;
    for (Map<String, Object> field : fields) {
      String key = reqString(field, "fieldKey"),
          type = reqString(field, "fieldType"),
          label = reqStringAlias(field, "label", "fieldLabel");
      if (!key.matches("[a-z][a-z0-9_]{1,49}") || !keys.add(key) || !FIELD_TYPES.contains(type))
        throw error(
            "MSG-58", "fieldKey bị trùng hoặc fieldType không hợp lệ", HttpStatus.BAD_REQUEST);
      int sortOrder = field.containsKey("sortOrder") ? integer(field.get("sortOrder")) : ++order;
      Object validation =
          field.containsKey("validationRules") ? field.get("validationRules") : field.get("validation");
      Object required = field.containsKey("required") ? field.get("required") : field.get("isRequired");
      if (required == null && validation instanceof Map<?, ?> rules) required = rules.get("isRequired");
      FormField entity =
          FormField.builder()
              .form(form)
              .fieldKey(key)
              .fieldType(type)
              .label(label)
              .required(Boolean.TRUE.equals(required))
              .sortOrder(sortOrder)
              .validationRules(validation == null ? null : json(validation))
              .options(field.get("options") == null ? null : json(field.get("options")))
              .placeholder(field.get("placeholder") == null ? null : String.valueOf(field.get("placeholder")))
              .helpText(field.get("helpText") == null ? null : String.valueOf(field.get("helpText")))
              .defaultValue(field.get("defaultValue") == null ? null : String.valueOf(field.get("defaultValue")))
              .build();
      fieldRepository.save(entity);
    }
    Map<String, Object> result = saveResult(target, editable);
    result.put("fields", detail(target).get("fields"));
    return result;
  }

  public List<Map<String, Object>> publishCheck(long id) {
    Map<String, Object> form = detail(id);
    List<?> fields = (List<?>) form.get("fields");
    List<Map<String, Object>> missing = missingConditions(id, linkedWorkflow(id));
    boolean hasWorkflow = form.get("workflowId") instanceof Number;
    // `normalizeFormRow` gộp trạng thái quy trình vào `workflow.status` và xoá khoá phẳng
    // `workflowStatus`; đọc khoá cũ khiến mẫu đơn mới không bao giờ xuất bản được (BE-98).
    Object workflowBlock = form.get("workflow");
    String workflowStatus =
        workflowBlock instanceof Map<?, ?> workflow ? Objects.toString(workflow.get("status"), null) : null;
    boolean publishedWorkflow = "PUBLISHED".equals(workflowStatus);
    List<Map<String, Object>> checks = new ArrayList<>();
    checks.add(check(1, !fields.isEmpty(), "Phải có ít nhất một trường"));
    checks.add(check(2, hasWorkflow, "Phải gán quy trình"));
    checks.add(check(3, publishedWorkflow, "Quy trình phải ở trạng thái đang dùng"));
    Map<String, Object> conditionCheck = check(4, missing.isEmpty(), "Điều kiện quy trình phải giải được");
    conditionCheck.put("missing", missing);
    checks.add(conditionCheck);
    checks.add(check(5, true, "Còn hạn mức mẫu đơn xuất bản"));
    return checks;
  }

  private Map<String, Object> check(int no, boolean passed, String message) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("no", no);
    item.put("passed", passed);
    item.put("message", message);
    return item;
  }

  public Map<String, Object> workflowCheck(long id, Long workflowId) {
    Map<String, Object> form = detail(id);
    Long effective = workflowId == null ? linkedWorkflow(id) : workflowId;
    List<Map<String, Object>> missing =
        effective == null ? List.of() : missingConditions(id, effective);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("resolvable", missing.isEmpty());
    result.put("missing", missing);
    if (effective == null) result.put("workflowId", form.get("workflowId"));
    else result.put("workflowId", effective);
    return result;
  }

  private Long linkedWorkflow(long formId) {
    return templateRepository
        .findById(formId)
        .map(FormTemplate::getWorkflow)
        .map(Workflow::getId)
        .orElse(null);
  }

  /** Các điều kiện của quy trình trỏ tới trường không còn tồn tại trong mẫu đơn. */
  private List<Map<String, Object>> missingConditions(long formId, Long workflowId) {
    if (workflowId == null) return List.of();
    Set<String> known = new HashSet<>(fieldRepository.findFieldKeyByFormId(formId));
    List<Map<String, Object>> missing = new ArrayList<>();
    List<WorkflowStep> steps = workflowStepRepository.findByWorkflowIdOrderByStepOrderAscIdAsc(workflowId);
    for (WorkflowStep step : steps) {
      Object decoded = decodeJson(step.getConditions());
      if (!(decoded instanceof List<?> conditions)) continue;
      for (Object raw : conditions) {
        if (!(raw instanceof Map<?, ?> condition)) continue;
        String fieldKey = Objects.toString(condition.get("fieldKey"), "");
        if (fieldKey.isBlank() || known.contains(fieldKey)) continue;
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stepOrder", step.getStepOrder());
        item.put("stepName", step.getName());
        item.put("fieldKey", fieldKey);
        Map<String, Object> reference = new LinkedHashMap<>();
        condition.forEach((key, value) -> reference.put(String.valueOf(key), value));
        reference.putIfAbsent("fieldKey", fieldKey);
        reference.putIfAbsent("operator", "EQ");
        reference.putIfAbsent("value", "");
        item.put("condition", reference);
        item.put("stepId", step.getId());
        missing.add(item);
      }
    }
    return missing;
  }

  public int workflowLinked(long id) {
    return (int) templateRepository.countLinkedById(id);
  }

  public List<Map<String, Object>> fieldReferences(long id, String fieldKey) {
    detail(id);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : workflowRepository.findAllStepReferences()) {
      Object decoded = decodeJson(row.get("conditions"));
      if (!(decoded instanceof List<?> conditions)) continue;
      for (Object raw : conditions) {
        if (!(raw instanceof Map<?, ?> condition)) continue;
        if (!fieldKey.equals(Objects.toString(condition.get("fieldKey"), ""))) continue;
        Map<String, Object> reference = new LinkedHashMap<>(row);
        reference.remove("conditions");
        Map<String, Object> conditionReference = new LinkedHashMap<>();
        condition.forEach((key, value) -> conditionReference.put(String.valueOf(key), value));
        conditionReference.putIfAbsent("fieldKey", fieldKey);
        reference.put("condition", conditionReference);
        result.add(reference);
        break;
      }
    }
    return result;
  }

  @Transactional
  public Map<String, Object> publish(long id, long actor) {
    for (Map<String, Object> item : publishCheck(id)) {
      if (!Boolean.TRUE.equals(item.get("passed")))
        throw error(
            "MSG-81",
            "Mẫu đơn chưa đủ điều kiện xuất bản: " + item.get("message"),
            HttpStatus.UNPROCESSABLE_ENTITY);
    }
    Map<String, Object> form = detail(id);
    int version = ((Number) form.get("currentVersion")).intValue() + 1;
    FormTemplate template = templateRepository.getReferenceById(id);
    versionRepository.save(
        FormVersion.builder()
            .form(template)
            .versionNumber(version)
            .fieldsSnapshot(json(form.get("fields")))
            .publishedAt(OffsetDateTime.now())
            .publishedBy(actor)
            .build());
    String code = String.valueOf(form.get("formCode"));
    templateRepository.supersedePublishedForms(code, id, OffsetDateTime.now());
    FormTemplate entity =
        templateRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND));
    entity.setStatus("PUBLISHED");
    entity.setArchiveReason(null);
    entity.setArchivedAt(null);
    entity.setCurrentVersion(version);
    entity.setUpdatedAt(OffsetDateTime.now());
    templateRepository.save(entity);
    // BE-109: giữ workflow.form_id trỏ tới phiên bản PUBLISHED hiện hành để mọi truy vấn dựa
    // trên liên kết workflow->form không bị rơi vào phiên bản đã lưu trữ.
    Long workflowId = linkedWorkflow(id);
    if (workflowId != null) {
      workflowRepository.clearFormLinkOnOtherWorkflows(id, workflowId);
      workflowRepository.setFormLink(id, workflowId);
    }
    Map<String, Object> result = detail(id);
    audit("FORM_PUBLISH", "FORM", id, Map.of("action", "PUBLISH", "version", version, "actor", actor));
    return result;
  }

  @Transactional
  public Map<String, Object> archive(long id) {
    return archive(id, null, 0);
  }

  @Transactional
  public Map<String, Object> archive(long id, String reason) {
    return archive(id, reason, 0);
  }

  @Transactional
  public Map<String, Object> archive(long id, String reason, long actor) {
    detail(id);
    String archiveReason = null;
    if (reason != null && !reason.isBlank())
      archiveReason = "SUPERSEDED".equalsIgnoreCase(reason.trim()) ? "SUPERSEDED" : "WITHDRAWN";
    FormTemplate entity =
        templateRepository
            .findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND));
    entity.setStatus("ARCHIVED");
    entity.setArchiveReason(archiveReason);
    entity.setArchivedAt(OffsetDateTime.now());
    entity.setUpdatedAt(OffsetDateTime.now());
    templateRepository.save(entity);
    Map<String, Object> result = detail(id);
    // BE-104: Map.of không chấp nhận giá trị null khi ô lý do được để trống.
    Map<String, Object> detail = new LinkedHashMap<>();
    detail.put("action", "ARCHIVE");
    if (archiveReason != null) detail.put("reason", archiveReason);
    detail.put("actor", actor);
    audit("FORM_ARCHIVE", "FORM", id, detail);
    return result;
  }

  @Transactional
  public Map<String, Object> duplicate(long id, long actor, Map<String, Object> request) {
    Map<String, Object> form = detail(id);
    Map<String, Object> req = new HashMap<>();
    Object requestedName = request == null ? null : request.get("formName");
    req.put("formName", requestedName == null ? form.get("name") + " (bản sao)" : requestedName);
    Object requestedCode = request == null ? null : request.get("formCode");
    req.put(
        "formCode",
        requestedCode == null
            ? "F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
            : requestedCode);
    req.put("categoryId", form.get("categoryId"));
    req.put("description", form.get("description"));
    req.put("formType", form.get("formType"));
    Map<String, Object> copy = create(req, actor);
    replaceFields(
        ((Number) copy.get("id")).longValue(), (List<Map<String, Object>>) form.get("fields"));
    return detail(((Number) copy.get("id")).longValue());
  }

  public List<Map<String, Object>> versions(long id) {
    Map<String, Object> source = detail(id);
    List<Map<String, Object>> rows =
        versionRepository.findVersionRows(String.valueOf(source.get("formCode")));
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> item = new LinkedHashMap<>(row);
      Object snapshot = decodeJson(item.remove("fieldsSnapshot"));
      Object publishedById = item.remove("publishedBy");
      Object publishedByName = item.remove("publishedByName");
      item.put(
          "createdBy",
          publishedById instanceof Number number
              ? Map.of("id", number.longValue(), "name", Objects.toString(publishedByName, ""))
              : null);
      item.put("fieldCount", snapshot instanceof List<?> fields ? fields.size() : 0);
      result.add(item);
    }
    return result;
  }

  @Transactional
  public Map<String, Object> restore(long id, int version) {
    Map<String, Object> editable = editableVersion(detail(id));
    long target = ((Number) editable.get("id")).longValue();
    Map<String, Object> source = detail(id);
    List<String> snapshots =
        versionRepository.findSnapshots(String.valueOf(source.get("formCode")), version);
    if (snapshots.isEmpty())
      throw error("MSG-32", "Không tìm thấy phiên bản", HttpStatus.NOT_FOUND);
    try {
      Object snapshot = decodeJson(snapshots.getFirst());
      if (!(snapshot instanceof List<?> list)) throw new IllegalArgumentException();
      List<Map<String, Object>> fields = new ArrayList<>();
      for (Object item : list) {
        if (item instanceof Map<?, ?> raw) {
          Map<String, Object> field = new HashMap<>();
          raw.forEach((key, value) -> field.put(String.valueOf(key), value));
          fields.add(field);
        }
      }
      replaceFields(target, fields);
    } catch (BusinessException ex) {
      throw ex;
    } catch (Exception ex) {
      throw error("MSG-59", "Không đọc được snapshot phiên bản", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    return saveResult(target, editable);
  }

  @Transactional
  public Map<String, Object> restoreSourceVersion(long id, long sourceVersionId) {
    Map<String, Object> source = detail(id);
    Integer version =
        versionRepository
            .findVersionNumber(sourceVersionId, String.valueOf(source.get("formCode")))
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy phiên bản nguồn", HttpStatus.NOT_FOUND));
    return restore(id, version);
  }

  private int categoryLevel(long id) {
    return ((Number) category(id).get("level")).intValue();
  }

  /**
   * Sao chép khi sửa (BE-73): bản DRAFT sửa trực tiếp; bản PUBLISHED/ARCHIVED tạo hoặc tái sử dụng
   * bản nháp cùng mã, phiên bản mới và chép đủ trường. Bản gốc không bị ghi đè.
   */
  private Map<String, Object> editableVersion(Map<String, Object> source) {
    Map<String, Object> result = new LinkedHashMap<>();
    if ("DRAFT".equals(source.get("status"))) {
      result.put("id", source.get("id"));
      return result;
    }
    long sourceId = ((Number) source.get("id")).longValue();
    String code = Objects.toString(source.get("formCode"));
    var draft =
        templateRepository.findFirstByFormCodeAndStatusOrderByVersionDescIdDesc(code, "DRAFT");
    if (draft.isPresent()) {
      result.put("id", draft.get().getId());
      result.put("redirectedFromId", sourceId);
      return result;
    }
    Long maxVersion = templateRepository.findMaxVersion(code);
    int nextVersion = (int) ((maxVersion == null ? 0 : maxVersion) + 1);
    Object creator = source.get("createdBy");
    Long createdBy =
        creator instanceof Map<?, ?> map && map.get("id") instanceof Number number
            ? number.longValue()
            : null;
    Object workflowId = source.get("workflowId");
    OffsetDateTime now = OffsetDateTime.now();
    FormTemplate entity =
        FormTemplate.builder()
            .formCode(code)
            .category(source.get("categoryId") instanceof Number number
                ? categoryRepository.getReferenceById(number.longValue()) : null)
            .name(Objects.toString(source.get("name"), ""))
            .description(Objects.toString(source.get("description"), ""))
            .formType(Objects.toString(source.get("formType"), "APPROVAL"))
            .createdBy(createdBy)
            .status("DRAFT")
            .version(nextVersion)
            .currentVersion(((Number) source.get("currentVersion")).intValue())
            .workflow(workflowId instanceof Number number
                ? workflowRepository.getReferenceById(number.longValue()) : null)
            .createdAt(now)
            .updatedAt(now)
            .build();
    FormTemplate saved = templateRepository.save(entity);
    fieldRepository.copyFields(sourceId, saved.getId());
    result.put("id", saved.getId());
    result.put("redirectedFromId", sourceId);
    return result;
  }

  private Map<String, Object> saveResult(long target, Map<String, Object> editable) {
    Map<String, Object> result = new LinkedHashMap<>(detail(target));
    if (editable.get("redirectedFromId") != null)
      result.put("redirectedFromId", editable.get("redirectedFromId"));
    Long workflowId = linkedWorkflow(target);
    if (workflowId != null) {
      List<Map<String, Object>> warnings = missingConditions(target, workflowId);
      result.put("workflowWarnings", warnings);
      result.put("brokenConditions", warnings);
    }
    return result;
  }

  /** Đọc một dòng mẫu đơn dưới dạng Map, dùng chung cho list() và detail(). */
  private Map<String, Object> formRow(long id) {
    Map<String, Object> row = formJpaSupport.findRow(id);
    if (row == null || row.isEmpty())
      throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return row;
  }

  private String json(Object value) {
    try {
      return value == null ? "null" : mapper.writeValueAsString(value);
    } catch (Exception ex) {
      throw error("MSG-58", "JSON không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  /**
   * Chuẩn hoá một dòng mẫu đơn sang hợp đồng frontend (`FormRow`) và vẫn giữ
   * các khoá cũ (`categoryId`, `workflowId`, `currentVersion`, `name`).
   */
  private Map<String, Object> normalizeFormRow(Map<String, Object> row) {
    Map<String, Object> output = new LinkedHashMap<>(row);
    Object categoryId = output.get("categoryId");
    Map<String, Object> category = null;
    if (categoryId instanceof Number number) {
      category = new LinkedHashMap<>();
      category.put("id", number.longValue());
      category.put("categoryName", output.get("categoryName"));
      category.put("icon", null);
    }
    output.put("category", category);
    Map<String, Object> workflow = null;
    if (output.get("workflowId") instanceof Number number) {
      workflow = new LinkedHashMap<>();
      workflow.put("id", number.longValue());
      workflow.put("workflowName", output.get("workflowName"));
      workflow.put("stepCount", intOrZero(output.get("workflowStepCount")));
      workflow.put("status", output.get("workflowStatus"));
    }
    output.put("workflow", workflow);
    Object createdById = output.get("createdById");
    output.put(
        "createdBy",
        createdById instanceof Number number
            ? Map.of(
                "id",
                number.longValue(),
                "name",
                Objects.toString(output.get("createdByName"), "Người dùng đã xoá #" + number.longValue()))
            : null);
    int version = Math.max(1, intOrZero(output.get("version")));
    boolean published = "PUBLISHED".equals(output.get("status"));
    output.put("version", version);
    output.put("publishedVersion", published ? version : null);
    output.put("publishedId", published && output.get("id") instanceof Number number ? number.longValue() : null);
    output.put("hasDraft", "DRAFT".equals(output.get("status")));
    output.put("fieldCount", intOrZero(output.get("fieldCount")));
    output.put("versionCount", intOrZero(output.get("versionCount")));
    output.put("ticketCount", intOrZero(output.get("ticketCount")));
    output.put("runningTicketCount", intOrZero(output.get("runningTicketCount")));
    output.remove("createdById");
    output.remove("createdByName");
    output.remove("workflowStatus");
    output.remove("workflowStepCount");
    output.remove("categoryName");
    return output;
  }

  /** Chuẩn hoá một trường mẫu đơn sang `FormFieldDefinition`, không lộ giá trị `PGobject`. */
  private Map<String, Object> fieldContract(Map<String, Object> row) {
    Map<String, Object> output = new LinkedHashMap<>(row);
    Object decoded = decodeJson(output.get("validationRules"));
    Map<String, Object> rules = new LinkedHashMap<>();
    if (decoded instanceof Map<?, ?> raw)
      raw.forEach((key, value) -> rules.put(String.valueOf(key), value));
    boolean required = Boolean.TRUE.equals(output.get("required"));
    Map<String, Object> validation = new LinkedHashMap<>();
    validation.put("isRequired", required);
    validation.put("minLength", rules.get("minLength"));
    validation.put("maxLength", rules.get("maxLength"));
    validation.put("minValue", rules.get("minValue"));
    validation.put("maxValue", rules.get("maxValue"));
    validation.put("customPattern", rules.get("customPattern"));
    validation.put("allowedExtensions", extensionList(rules.get("allowedExtensions")));
    validation.put("maxSizeMb", rules.get("maxSizeMb"));
    validation.put("errorMessage", rules.get("errorMessage"));
    output.put("validation", validation);
    output.put("validationRules", rules.isEmpty() ? null : rules);
    output.put("options", optionList(decodeJson(output.get("options"))));
    output.put("fieldLabel", output.get("label"));
    output.put("isRequired", required);
    return output;
  }

  private Object decodeJson(Object raw) {
    if (raw == null) return null;
    if (raw instanceof Map<?, ?> || raw instanceof Collection<?>) return raw;
    try {
      return mapper.readValue(raw.toString(), Object.class);
    } catch (Exception ex) {
      return raw;
    }
  }

  private List<String> optionList(Object raw) {
    if (raw == null) return null;
    if (raw instanceof Collection<?> values)
      return values.stream().filter(Objects::nonNull).map(String::valueOf).toList();
    String value = raw.toString();
    if (value.isBlank() || "null".equals(value)) return null;
    return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
  }

  private List<String> extensionList(Object raw) {
    if (raw == null) return null;
    if (raw instanceof Collection<?> values)
      return values.stream().filter(Objects::nonNull).map(String::valueOf).toList();
    String value = raw.toString();
    if (value.isBlank() || "null".equals(value)) return null;
    return Arrays.stream(value.split("[,\\s]+")).map(String::trim).filter(item -> !item.isEmpty()).toList();
  }

  private int intOrZero(Object raw) {
    return raw instanceof Number number ? number.intValue() : 0;
  }

  private String formType(Object value) {
    if (value == null || value.toString().isBlank()) return "APPROVAL";
    String type = value.toString().trim().toUpperCase(Locale.ROOT);
    if (!Set.of("APPROVAL", "SERVICE").contains(type))
      throw error("MSG-58", "formType không hợp lệ", HttpStatus.BAD_REQUEST);
    return type;
  }

  private void validateFormName(String name) {
    if (name == null || name.length() < 3 || name.length() > 200)
      throw error("MSG-58", "formName phải từ 3 đến 200 ký tự", HttpStatus.BAD_REQUEST);
  }

  private void assignWorkflow(long formId, Long workflowId) {
    FormTemplate form =
        templateRepository
            .findById(formId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND));
    if (workflowId == null) {
      form.setWorkflow(null);
      templateRepository.save(form);
      workflowRepository.clearFormLink(formId);
      return;
    }
    Workflow workflow =
        workflowRepository
            .findById(workflowId)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy quy trình", HttpStatus.NOT_FOUND));
    if (!"PUBLISHED".equals(workflow.getStatus()))
      throw error("MSG-81", "Chỉ được gán quy trình đã xuất bản", HttpStatus.UNPROCESSABLE_ENTITY);
    // BE-73: liên kết authoritative là form_templates.workflow_id; một quy trình được dùng
    // chung bởi nhiều mẫu đơn. Bản nháp mới khi sửa mẫu đã xuất bản cùng form_code nên không
    // được coi là "mẫu khác" chỉ vì khác khoá dòng (cũng như workflows.form_id legacy).
    form.setWorkflow(workflow);
    templateRepository.save(form);
    // Dual-write for one release: ticket-service still reads workflows.form_id.
    // Cột legacy này chỉ chứa một khoá, nên với nhiều mẫu dùng chung nó trỏ tới mẫu gán gần nhất;
    // danh mục tạo đơn phải đọc form_templates.workflow_id (xem báo cáo BE-109).
    workflowRepository.clearFormLinkOnOtherWorkflows(formId, workflowId);
    workflowRepository.setFormLink(formId, workflowId);
  }

  private String reqStringAlias(Map<String, Object> request, String primary, String alias) {
    Object value = request == null ? null : request.get(primary);
    if (value == null || value.toString().isBlank()) value = request == null ? null : request.get(alias);
    if (value == null || value.toString().isBlank())
      throw error("MSG-58", "Thiếu trường " + primary, HttpStatus.BAD_REQUEST);
    return value.toString().trim();
  }

  private String reqString(Map<String, Object> request, String key) {
    if (request == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Object value = request.get(key);
    if (value == null || value.toString().isBlank())
      throw error("MSG-58", "Thiếu trường " + key, HttpStatus.BAD_REQUEST);
    return value.toString().trim();
  }

  private Long id(Object value) {
    return value == null ? null : ((Number) value).longValue();
  }

  private long requiredId(Map<String, Object> map, String key) {
    Long value = id(map.get(key));
    if (value == null) throw error("MSG-58", "Thiếu id", HttpStatus.BAD_REQUEST);
    return value;
  }

  private int integer(Object value) {
    return value instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(value));
  }

  private BusinessException error(String code, String message, HttpStatus status) {
    return new BusinessException(code, message, status);
  }

  /** Ghi nhật ký cấu hình mẫu đơn/lĩnh vực vào CSDL tenant (BE-89). */
  private void audit(String action, String entityType, Object target, Object detail) {
    try {
      var authentication =
          org.springframework.security.core.context.SecurityContextHolder.getContext()
              .getAuthentication();
      if (!(authentication
          instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken token))
        return;
      auditRepository.save(
          TenantAuditLog.builder()
              .actorUserId(Long.parseLong(token.getToken().getSubject()))
              .action(action)
              .entityType(entityType)
              .targetId(Objects.toString(target, null))
              .detail(mapper.writeValueAsString(detail == null ? Map.of() : detail))
              .createdAt(OffsetDateTime.now())
              .build());
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} entity={} target={}", action, entityType, target, ex);
    }
  }
}

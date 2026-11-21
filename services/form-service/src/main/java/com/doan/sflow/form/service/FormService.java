package com.doan.sflow.form.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageMeta;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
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
  /** Liên kết mẫu đơn -> quy trình là nguồn sự thật từ V15; vẫn giữ cột cũ để tương thích. */
  private static final String WORKFLOW_LINK_COLUMNS =
      "f.workflow_id as \"workflowId\",w.name as \"workflowName\",w.status as \"workflowStatus\","
          + "(select count(*) from workflow_steps ws where ws.workflow_id=w.id) as \"workflowStepCount\"";
  private final JdbcTemplate jdbc;
  private final ObjectMapper mapper;

  public FormService(JdbcTemplate jdbc, ObjectMapper mapper) {
    this.jdbc = jdbc;
    this.mapper = mapper;
  }

  public List<Map<String, Object>> categories() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select c.id,c.category_code as \"categoryCode\",c.name,c.name as \"categoryName\","
                + "c.parent_id as \"parentId\",c.sort_order as \"sortOrder\",c.sort_order as \"orderIndex\","
                + "(select count(*) from form_templates f where f.category_id=c.id) as \"formCount\" "
                + "from form_categories c order by c.sort_order,c.id");
    Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
    for (var r : rows) {
      r.put("children", new ArrayList<Map<String, Object>>());
      index.put(((Number) r.get("id")).longValue(), r);
    }
    List<Map<String, Object>> roots = new ArrayList<>();
    for (var r : rows) {
      Object p = r.get("parentId");
      if (p instanceof Number n && index.containsKey(n.longValue()))
        ((List<Map<String, Object>>) index.get(n.longValue()).get("children")).add(r);
      else roots.add(r);
    }
    return roots;
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> req) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = reqStringAlias(req, "name", "categoryName");
    if (name.length() > 100)
      throw error("MSG-58", "categoryName không được vượt quá 100 ký tự", HttpStatus.BAD_REQUEST);
    String code = Objects.toString(req.getOrDefault(
        "categoryCode", "CAT_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())).trim();
    if (!code.matches("[A-Z0-9_-]{2,30}"))
      throw error("MSG-58", "categoryCode không đúng định dạng", HttpStatus.BAD_REQUEST);
    if (Boolean.TRUE.equals(jdbc.queryForObject(
        "select exists(select 1 from form_categories where category_code=?)", Boolean.class, code)))
      throw error("MSG-61", "Mã lĩnh vực đã tồn tại", HttpStatus.CONFLICT);
    Long parent = id(req.get("parentId"));
    int level = 1;
    if (parent != null) {
      level = categoryLevel(parent) + 1;
      if (level > 5)
        throw error(
            "MSG-76", "Lĩnh vực không được vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    KeyHolder k = new GeneratedKeyHolder();
    int finalLevel = level;
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into form_categories(category_code,name,parent_id,sort_order,level) values(?,?,?,?,?)",
                  new String[] {"id"});
          p.setString(1, code);
          p.setString(2, name);
          p.setObject(3, parent);
          p.setInt(4, integer(req.getOrDefault("sortOrder", 0)));
          p.setInt(5, finalLevel);
          return p;
        },
        k);
    Map<String, Object> created = category(Objects.requireNonNull(k.getKey()).longValue());
    audit("ORG_CHANGE", "FORM_CATEGORY", created.get("id"), Map.of("action", "CREATE", "name", name));
    return created;
  }

  public Map<String, Object> category(long id) {
    return one(
        "select id,category_code as \"categoryCode\",name,name as \"categoryName\","
            + "parent_id as \"parentId\",sort_order as \"sortOrder\",sort_order as \"orderIndex\",level "
            + "from form_categories where id=?",
        id);
  }

  @Transactional
  public Map<String, Object> updateCategory(long id, Map<String, Object> req) {
    Map<String, Object> c = category(id);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Object requestedName = req.containsKey("name") ? req.get("name") : req.get("categoryName");
    String name = requestedName == null ? String.valueOf(c.get("name")) : requestedName.toString().trim();
    if (name.isBlank() || name.length() > 100)
      throw error("MSG-58", "categoryName phải từ 1 đến 100 ký tự", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update form_categories set name=?,sort_order=? where id=?",
        name,
        integer(req.getOrDefault("sortOrder", c.get("sortOrder"))),
        id);
    Map<String, Object> updated = category(id);
    audit("ORG_CHANGE", "FORM_CATEGORY", id, Map.of("action", "UPDATE", "name", name));
    return updated;
  }

  @Transactional
  public void reorderCategories(List<Map<String, Object>> items) {
    Set<Long> seen = new HashSet<>();
    for (Map<String, Object> x : items) {
      long id = requiredId(x, "id");
      if (!seen.add(id))
        throw error("MSG-58", "Danh sách lĩnh vực bị trùng ID", HttpStatus.BAD_REQUEST);
      category(id);
      int order = integer(x.get("sortOrder"));
      jdbc.update("update form_categories set sort_order=? where id=?", order, id);
    }
    audit("ORG_CHANGE", "FORM_CATEGORY", null, Map.of("action", "REORDER", "items", items));
  }

  @Transactional
  public void deleteCategory(long id) {
    category(id);
    // BE-78: bản mẫu đã lưu trữ và không còn đơn tham chiếu không được chặn xoá lĩnh vực.
    List<Long> archived =
        jdbc.queryForList(
            "select id from form_templates where category_id=? and status='ARCHIVED'", Long.class, id);
    for (long formId : archived) {
      Integer used =
          jdbc.queryForObject("select count(*) from tickets where form_id=?", Integer.class, formId);
      if (used == null || used == 0) delete(formId);
    }
    Integer n =
        jdbc.queryForObject(
            "select (select count(*) from form_categories where parent_id=?)+(select count(*) from"
                + " form_templates where category_id=?)",
            Integer.class,
            id,
            id);
    if (n != null && n > 0)
      throw error("MSG-34", "Lĩnh vực đang có lĩnh vực con hoặc mẫu đơn", HttpStatus.CONFLICT);
    jdbc.update("delete from form_categories where id=?", id);
    audit("ORG_CHANGE", "FORM_CATEGORY", id, Map.of("action", "DELETE"));
  }

  public Map<String, Object> list(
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
    String[] p = sort == null ? new String[] {"updatedAt", "desc"} : sort.split(",", -1);
    Map<String, String> sortCols =
        Map.of(
            "id", "f.id",
            "formCode", "f.form_code",
            "formName", "f.name",
            "name", "f.name",
            "updatedAt", "f.updated_at",
            "createdAt", "f.created_at");
    String col = sortCols.get(p[0]);
    if (col == null || p.length != 2 || !Set.of("asc", "desc").contains(p[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    Set<String> statuses =
        requestedStatuses == null || requestedStatuses.isEmpty()
            ? new LinkedHashSet<>(List.of("DRAFT", "PUBLISHED"))
            : new LinkedHashSet<>(requestedStatuses);
    if (statuses.isEmpty() || !Set.of("DRAFT", "PUBLISHED", "ARCHIVED").containsAll(statuses))
      throw error("MSG-58", "Trạng thái mẫu đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    if (formType != null && !formType.isBlank()) formType = formType(formType);
    String statusPlaceholders = String.join(",", Collections.nCopies(statuses.size(), "?"));
    StringBuilder categoryClause = new StringBuilder();
    List<Long> selectedCategories =
        categoryIds == null
            ? List.of()
            : categoryIds.stream().filter(Objects::nonNull).distinct().toList();
    List<Long> realCategories =
        selectedCategories.stream().filter(value -> value != 0L).toList();
    if (selectedCategories.contains(0L)) {
      if (realCategories.isEmpty()) categoryClause.append(" and f.category_id is null");
      else
        categoryClause
            .append(" and (f.category_id is null or f.category_id in (")
            .append(String.join(",", Collections.nCopies(realCategories.size(), "?")))
            .append("))");
    } else if (!realCategories.isEmpty()) {
      categoryClause
          .append(" and f.category_id in (")
          .append(String.join(",", Collections.nCopies(realCategories.size(), "?")))
          .append(")");
    }
    String where =
        " where f.status in (" + statusPlaceholders + ")"
            + categoryClause
            + " and (?::text is null or f.form_type=?)"
            + " and (?::bigint is null or f.workflow_id=?)"
            + " and (?::text is null or lower(f.name) like lower(?) or lower(coalesce(f.form_code,'')) like lower(?))";
    String like = q == null ? null : "%" + q.trim() + "%";
    List<Object> filterArgs = new ArrayList<>(statuses);
    filterArgs.addAll(realCategories);
    filterArgs.add(formType);
    filterArgs.add(formType);
    filterArgs.add(workflowId);
    filterArgs.add(workflowId);
    filterArgs.add(q);
    filterArgs.add(like);
    filterArgs.add(like);
    List<Object> dataArgs = new ArrayList<>(filterArgs);
    dataArgs.add(size);
    dataArgs.add(page * size);
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.name as name,"
                + "f.description,f.category_id as \"categoryId\",c.name as \"categoryName\","
                + "f.form_type as \"formType\",f.status,f.current_version as \"currentVersion\","
                + "f.version,f.archive_reason as \"archiveReason\",f.created_by as \"createdById\","
                + "u.full_name as \"createdByName\"," + WORKFLOW_LINK_COLUMNS + ","
                + "(select count(*) from form_fields ff where ff.form_id=f.id) as \"fieldCount\","
                + "(select count(*) from form_versions fv where fv.form_id=f.id) as \"versionCount\","
                + "(select count(*) from tickets t where t.form_id=f.id) as \"ticketCount\","
                + "(select count(*) from tickets t where t.form_id=f.id and t.status in ('PENDING','REVISION_REQUESTED')) as \"runningTicketCount\","
                + "f.created_at as \"createdAt\",f.updated_at as \"updatedAt\" from form_templates f"
                + " left join form_categories c on c.id=f.category_id"
                + " left join users u on u.id=f.created_by"
                + " left join workflows w on w.id=f.workflow_id"
                + where
                + " order by "
                + col
                + " "
                + p[1]
                + " limit ? offset ?",
            dataArgs.toArray());
    data = data.stream().map(this::formRow).toList();
    Long total =
        jdbc.queryForObject(
            "select count(*) from form_templates f" + where, Long.class, filterArgs.toArray());
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(p[0] + "," + p[1])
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
    if (Boolean.TRUE.equals(jdbc.queryForObject(
        "select exists(select 1 from form_templates where form_code=?)", Boolean.class, code)))
      throw error("MSG-86", "Mã mẫu đơn đã tồn tại", HttpStatus.BAD_REQUEST);
    String formType = formType(req.get("formType"));
    Long workflowId = id(req.get("workflowId"));
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into form_templates(form_code,category_id,name,description,form_type,created_by,version,current_version)"
                      + " values(?,?,?,?,?,?,1,1)",
                  new String[] {"id"});
          p.setString(1, code);
          p.setObject(2, category);
          p.setString(3, name);
          p.setString(
              4, req.get("description") == null ? null : String.valueOf(req.get("description")));
          p.setString(5, formType);
          p.setLong(6, actor);
          return p;
        },
        k);
    long formId = Objects.requireNonNull(k.getKey()).longValue();
    if (workflowId != null) assignWorkflow(formId, workflowId);
    Map<String, Object> result = saveResult(formId, Map.of());
    audit("FORM_CREATE", "FORM", formId, Map.of("formCode", code, "name", name));
    return result;
  }

  public Map<String, Object> detail(long id) {
    Map<String, Object> f =
        formRow(
            one(
                "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.name as name,"
                    + "f.description,f.category_id as \"categoryId\",c.name as \"categoryName\","
                    + "f.form_type as \"formType\",f.status,f.current_version as \"currentVersion\","
                    + "f.version,f.archive_reason as \"archiveReason\",f.created_by as \"createdById\","
                    + "u.full_name as \"createdByName\"," + WORKFLOW_LINK_COLUMNS + ","
                    + "(select count(*) from form_fields ff where ff.form_id=f.id) as \"fieldCount\","
                    + "(select count(*) from form_versions fv where fv.form_id=f.id) as \"versionCount\","
                    + "(select count(*) from tickets t where t.form_id=f.id) as \"ticketCount\","
                    + "(select count(*) from tickets t where t.form_id=f.id and t.status in ('PENDING','REVISION_REQUESTED')) as \"runningTicketCount\","
                    + "f.created_at as \"createdAt\",f.updated_at as \"updatedAt\" from form_templates f"
                    + " left join form_categories c on c.id=f.category_id"
                    + " left join users u on u.id=f.created_by"
                    + " left join workflows w on w.id=f.workflow_id where f.id=?",
                id));
    List<Map<String, Object>> fields =
        jdbc.queryForList(
            "select id,field_key as \"fieldKey\",field_type as \"fieldType\",label,"
                + "label as \"fieldLabel\",required,required as \"isRequired\",sort_order as \"sortOrder\","
                + "placeholder,help_text as \"helpText\",default_value as \"defaultValue\","
                + "validation_rules as \"validationRules\",validation_rules as validation,options"
                + " from form_fields where form_id=? order by sort_order,id",
            id);
    f.put("fields", fields.stream().map(this::fieldContract).toList());
    f.put("latestVersionId", ((Number) f.get("id")).longValue());
    f.put("ticketCountOfCode", f.get("ticketCount"));
    return f;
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
    String name = requestedName == null ? String.valueOf(old.get("name")) : requestedName.toString().trim();
    validateFormName(name);
    String type = req.containsKey("formType") ? formType(req.get("formType")) : String.valueOf(old.get("formType"));
    jdbc.update(
        "update form_templates set name=?,category_id=?,description=?,form_type=?,updated_at=now() where id=?",
        name,
        categoryId,
        req.getOrDefault("description", old.get("description")),
        type,
        target);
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
    Integer used =
        jdbc.queryForObject(
            "select count(*) from tickets where form_id=?", Integer.class, id);
    if (used != null && used > 0)
      throw error("MSG-34", "Mẫu đơn đã có đơn tham chiếu", HttpStatus.CONFLICT);
    jdbc.update("delete from form_fields where form_id=?", id);
    jdbc.update("delete from form_versions where form_id=?", id);
    jdbc.update("delete from form_templates where id=?", id);
    jdbc.update("update workflows set form_id=null where form_id=?", id);
    audit("FORM_ARCHIVE", "FORM", id, Map.of("action", "DELETE"));
  }

  @Transactional
  public Map<String, Object> replaceFields(long id, List<Map<String, Object>> fields) {
    Map<String, Object> editable = editableVersion(detail(id));
    long target = ((Number) editable.get("id")).longValue();
    Set<String> keys = new HashSet<>();
    jdbc.update("delete from form_fields where form_id=?", target);
    int order = 0;
    for (Map<String, Object> x : fields) {
      String key = reqString(x, "fieldKey"),
          type = reqString(x, "fieldType"),
          label = reqStringAlias(x, "label", "fieldLabel");
      if (!key.matches("[a-z][a-z0-9_]{1,49}") || !keys.add(key) || !FIELD_TYPES.contains(type))
        throw error(
            "MSG-58", "fieldKey bị trùng hoặc fieldType không hợp lệ", HttpStatus.BAD_REQUEST);
      int sortOrder = x.containsKey("sortOrder") ? integer(x.get("sortOrder")) : ++order;
      Object validation = x.containsKey("validationRules") ? x.get("validationRules") : x.get("validation");
      Object required = x.containsKey("required") ? x.get("required") : x.get("isRequired");
      if (required == null && validation instanceof Map<?, ?> rules) required = rules.get("isRequired");
      jdbc.update(
          "insert into"
              + " form_fields(form_id,field_key,field_type,label,required,sort_order,validation_rules,options,placeholder,help_text,default_value)"
              + " values(?,?,?,?,?,?,?::jsonb,?::jsonb,?,?,?)",
          target,
          key,
          type,
          label,
          Boolean.TRUE.equals(required),
          sortOrder,
          json(validation),
          json(x.get("options")),
          x.get("placeholder"),
          x.get("helpText"),
          x.get("defaultValue"));
    }
    Map<String, Object> result = saveResult(target, editable);
    result.put("fields", detail(target).get("fields"));
    return result;
  }

  public List<Map<String, Object>> publishCheck(long id) {
    Map<String, Object> f = detail(id);
    List<?> fields = (List<?>) f.get("fields");
    List<Map<String, Object>> missing = missingConditions(id, linkedWorkflow(id));
    boolean hasWorkflow = f.get("workflowId") instanceof Number;
    boolean publishedWorkflow = "PUBLISHED".equals(f.get("workflowStatus"));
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
    Map<String, Object> f = detail(id);
    Long effective = workflowId == null ? linkedWorkflow(id) : workflowId;
    List<Map<String, Object>> missing =
        effective == null ? List.of() : missingConditions(id, effective);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("resolvable", missing.isEmpty());
    result.put("missing", missing);
    if (effective == null) result.put("workflowId", f.get("workflowId"));
    else result.put("workflowId", effective);
    return result;
  }

  private Long linkedWorkflow(long formId) {
    Object value =
        jdbc.queryForObject("select workflow_id from form_templates where id=?", Object.class, formId);
    return value instanceof Number n ? n.longValue() : null;
  }

  /** Các điều kiện của quy trình trỏ tới trường không còn tồn tại trong mẫu đơn. */
  private List<Map<String, Object>> missingConditions(long formId, long workflowId) {
    Set<String> known = new HashSet<>(
        jdbc.queryForList(
            "select field_key from form_fields where form_id=?", String.class, formId));
    List<Map<String, Object>> missing = new ArrayList<>();
    List<Map<String, Object>> steps =
        jdbc.queryForList(
            "select id,step_order as \"stepOrder\",name as \"stepName\",conditions from"
                + " workflow_steps where workflow_id=? order by step_order,id",
            workflowId);
    for (Map<String, Object> step : steps) {
      Object decoded = decodeJson(step.get("conditions"));
      if (!(decoded instanceof List<?> conditions)) continue;
      for (Object raw : conditions) {
        if (!(raw instanceof Map<?, ?> condition)) continue;
        String fieldKey = Objects.toString(condition.get("fieldKey"), "");
        if (fieldKey.isBlank() || known.contains(fieldKey)) continue;
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("stepOrder", step.get("stepOrder"));
        item.put("stepName", step.get("stepName"));
        item.put("fieldKey", fieldKey);
        Map<String, Object> ref = new LinkedHashMap<>();
        condition.forEach((k, v) -> ref.put(String.valueOf(k), v));
        ref.putIfAbsent("fieldKey", fieldKey);
        ref.putIfAbsent("operator", "EQ");
        ref.putIfAbsent("value", "");
        item.put("condition", ref);
        item.put("stepId", step.get("id"));
        missing.add(item);
      }
    }
    return missing;
  }

  public int workflowLinked(long id) {
    Integer count =
        jdbc.queryForObject(
            "select count(*) from form_templates where id=? and workflow_id is not null",
            Integer.class,
            id);
    return count == null ? 0 : count;
  }

  public List<Map<String, Object>> fieldReferences(long id, String fieldKey) {
    detail(id);
    List<Map<String, Object>> result = new ArrayList<>();
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select s.id as \"stepId\",s.step_order as \"stepOrder\",s.name as \"stepName\","
                + "w.id as \"workflowId\",w.name as \"workflowName\",s.conditions from"
                + " workflow_steps s join workflows w on w.id=s.workflow_id"
                + " order by w.id,s.step_order,s.id");
    for (Map<String, Object> row : rows) {
      Object decoded = decodeJson(row.get("conditions"));
      if (!(decoded instanceof List<?> conditions)) continue;
      for (Object raw : conditions) {
        if (!(raw instanceof Map<?, ?> condition)) continue;
        if (!fieldKey.equals(Objects.toString(condition.get("fieldKey"), ""))) continue;
        Map<String, Object> ref = new LinkedHashMap<>(row);
        ref.remove("conditions");
        Map<String, Object> conditionRef = new LinkedHashMap<>();
        condition.forEach((k, v) -> conditionRef.put(String.valueOf(k), v));
        conditionRef.putIfAbsent("fieldKey", fieldKey);
        ref.put("condition", conditionRef);
        result.add(ref);
        break;
      }
    }
    return result;
  }

  @Transactional
  public Map<String, Object> publish(long id, long actor) {
    for (Map<String, Object> item : publishCheck(id)) {
      if (!Boolean.TRUE.equals(item.get("passed")))
        throw error("MSG-81", "Mẫu đơn chưa đủ điều kiện xuất bản: " + item.get("message"), HttpStatus.UNPROCESSABLE_ENTITY);
    }
    Map<String, Object> f = detail(id);
    int v = ((Number) f.get("currentVersion")).intValue() + 1;
    jdbc.update(
        "insert into"
            + " form_versions(form_id,version_number,fields_snapshot,published_at,published_by)"
            + " values(?,?,?::jsonb,now(),?)",
        id,
        v,
        json(f.get("fields")),
        actor);
    jdbc.update(
        "update form_templates set status='ARCHIVED',archive_reason='SUPERSEDED',archived_at=now(),updated_at=now()"
            + " where form_code=? and status='PUBLISHED' and id<>?",
        f.get("formCode"),
        id);
    jdbc.update(
        "update form_templates set status='PUBLISHED',archive_reason=null,archived_at=null,"
            + "current_version=?,updated_at=now() where id=?",
        v,
        id);
    Map<String, Object> result = detail(id);
    audit("FORM_PUBLISH", "FORM", id, Map.of("action", "PUBLISH", "version", v, "actor", actor));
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
      archiveReason =
          "SUPERSEDED".equalsIgnoreCase(reason.trim()) ? "SUPERSEDED" : "WITHDRAWN";
    jdbc.update(
        "update form_templates set status='ARCHIVED',archive_reason=?,archived_at=now(),updated_at=now() where id=?",
        archiveReason,
        id);
    Map<String, Object> result = detail(id);
    audit("FORM_ARCHIVE", "FORM", id, Map.of("action", "ARCHIVE", "reason", archiveReason, "actor", actor));
    return result;
  }

  @Transactional
  public Map<String, Object> duplicate(long id, long actor, Map<String, Object> request) {
    Map<String, Object> f = detail(id);
    Map<String, Object> req = new HashMap<>();
    Object requestedName = request == null ? null : request.get("formName");
    req.put("formName", requestedName == null ? f.get("name") + " (bản sao)" : requestedName);
    Object requestedCode = request == null ? null : request.get("formCode");
    req.put(
        "formCode",
        requestedCode == null
            ? "F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
            : requestedCode);
    req.put("categoryId", f.get("categoryId"));
    req.put("description", f.get("description"));
    req.put("formType", f.get("formType"));
    Map<String, Object> copy = create(req, actor);
    replaceFields(
        ((Number) copy.get("id")).longValue(), (List<Map<String, Object>>) f.get("fields"));
    return detail(((Number) copy.get("id")).longValue());
  }

  public List<Map<String, Object>> versions(long id) {
    Map<String, Object> source = detail(id);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select fv.id,fv.version_number as \"version\",f.status,f.archive_reason as"
                + " \"archiveReason\",w.name as \"workflowName\","
                + " coalesce(fv.published_at,f.created_at) as \"createdAt\","
                + " fv.published_by as \"publishedBy\",u.full_name as \"publishedByName\","
                + " fv.fields_snapshot as \"fieldsSnapshot\" from form_versions fv"
                + " join form_templates f on f.id=fv.form_id"
                + " left join workflows w on w.id=f.workflow_id"
                + " left join users u on u.id=fv.published_by"
                + " where f.form_code=? order by fv.version_number desc",
            source.get("formCode"));
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> item = new LinkedHashMap<>(row);
      Object snapshot = decodeJson(item.remove("fieldsSnapshot"));
      Object publishedById = item.remove("publishedBy");
      Object publishedByName = item.remove("publishedByName");
      item.put(
          "createdBy",
          publishedById instanceof Number n
              ? Map.of("id", n.longValue(), "name", Objects.toString(publishedByName, ""))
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
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select fv.fields_snapshot from form_versions fv join form_templates f on f.id=fv.form_id"
                + " where f.form_code=? and fv.version_number=? order by fv.id desc limit 1",
            source.get("formCode"),
            version);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy phiên bản", HttpStatus.NOT_FOUND);
    Object snapshot = rows.getFirst().get("fields_snapshot");
    try {
      if (!(snapshot instanceof List<?>))
        snapshot = mapper.readValue(snapshot.toString(), Object.class);
      if (!(snapshot instanceof List<?> list)) throw new IllegalArgumentException();
      List<Map<String, Object>> fields = new ArrayList<>();
      for (Object item : list) {
        if (item instanceof Map<?, ?> raw) {
          Map<String, Object> f = new HashMap<>();
          raw.forEach((k, v) -> f.put(String.valueOf(k), v));
          fields.add(f);
        }
      }
      replaceFields(target, fields);
    } catch (Exception e) {
      throw error("MSG-59", "Không đọc được snapshot phiên bản", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    return saveResult(target, editable);
  }

  @Transactional
  public Map<String, Object> restoreSourceVersion(long id, long sourceVersionId) {
    Map<String, Object> source = detail(id);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select fv.version_number as \"versionNumber\" from form_versions fv"
                + " join form_templates f on f.id=fv.form_id"
                + " where fv.id=? and f.form_code=?",
            sourceVersionId,
            source.get("formCode"));
    if (rows.isEmpty())
      throw error("MSG-32", "Không tìm thấy phiên bản nguồn", HttpStatus.NOT_FOUND);
    return restore(id, ((Number) rows.getFirst().get("versionNumber")).intValue());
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
    List<Map<String, Object>> drafts =
        jdbc.queryForList(
            "select id from form_templates where form_code=? and status='DRAFT' order by version desc,id desc limit 1",
            code);
    if (!drafts.isEmpty()) {
      result.put("id", drafts.getFirst().get("id"));
      result.put("redirectedFromId", sourceId);
      return result;
    }
    Long nextVersion =
        jdbc.queryForObject(
            "select coalesce(max(version),0)+1 from form_templates where form_code=?",
            Long.class,
            code);
    Object creator = source.get("createdBy");
    Long createdBy =
        creator instanceof Map<?, ?> map && map.get("id") instanceof Number n ? n.longValue() : null;
    Object workflowId = source.get("workflowId");
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into form_templates(form_code,category_id,name,description,form_type,created_by,status,version,current_version,workflow_id)"
                      + " values(?,?,?,?,?,?,'DRAFT',?,?,?)",
                  new String[] {"id"});
          p.setString(1, code);
          p.setObject(2, source.get("categoryId"));
          p.setString(3, Objects.toString(source.get("name"), ""));
          p.setString(4, Objects.toString(source.get("description"), ""));
          p.setString(5, Objects.toString(source.get("formType"), "APPROVAL"));
          p.setObject(6, createdBy);
          p.setLong(7, nextVersion == null ? 1 : nextVersion);
          p.setObject(8, source.get("currentVersion"));
          p.setObject(9, workflowId instanceof Number n ? n.longValue() : null);
          return p;
        },
        k);
    long target = Objects.requireNonNull(k.getKey()).longValue();
    jdbc.update(
        "insert into form_fields(form_id,field_key,field_type,label,required,sort_order,validation_rules,options,placeholder,help_text,default_value)"
            + " select ?,field_key,field_type,label,required,sort_order,validation_rules,options,placeholder,help_text,default_value"
            + " from form_fields where form_id=?",
        target,
        sourceId);
    result.put("id", target);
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

  private String json(Object value) {
    try {
      return value == null ? "null" : mapper.writeValueAsString(value);
    } catch (Exception e) {
      throw error("MSG-58", "JSON không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  /**
   * Chuẩn hoá một dòng mẫu đơn sang hợp đồng frontend (`FormRow`) và vẫn giữ
   * các khoá cũ (`categoryId`, `workflowId`, `currentVersion`, `name`).
   */
  private Map<String, Object> formRow(Map<String, Object> row) {
    Map<String, Object> out = new LinkedHashMap<>(row);
    Object categoryId = out.get("categoryId");
    Map<String, Object> category = null;
    if (categoryId instanceof Number n) {
      category = new LinkedHashMap<>();
      category.put("id", n.longValue());
      category.put("categoryName", out.get("categoryName"));
      category.put("icon", null);
    }
    out.put("category", category);
    Map<String, Object> workflow = null;
    if (out.get("workflowId") instanceof Number n) {
      workflow = new LinkedHashMap<>();
      workflow.put("id", n.longValue());
      workflow.put("workflowName", out.get("workflowName"));
      workflow.put("stepCount", intOrZero(out.get("workflowStepCount")));
      workflow.put("status", out.get("workflowStatus"));
    }
    out.put("workflow", workflow);
    Object createdById = out.get("createdById");
    out.put(
        "createdBy",
        createdById instanceof Number n
            ? Map.of(
                "id", n.longValue(),
                "name",
                Objects.toString(out.get("createdByName"), "Người dùng đã xoá #" + n.longValue()))
            : null);
    int version = Math.max(1, intOrZero(out.get("version")));
    boolean published = "PUBLISHED".equals(out.get("status"));
    out.put("version", version);
    out.put("publishedVersion", published ? version : null);
    out.put("publishedId", published && out.get("id") instanceof Number n ? n.longValue() : null);
    out.put("hasDraft", "DRAFT".equals(out.get("status")));
    out.put("fieldCount", intOrZero(out.get("fieldCount")));
    out.put("versionCount", intOrZero(out.get("versionCount")));
    out.put("ticketCount", intOrZero(out.get("ticketCount")));
    out.put("runningTicketCount", intOrZero(out.get("runningTicketCount")));
    out.remove("createdById");
    out.remove("createdByName");
    out.remove("workflowStatus");
    out.remove("workflowStepCount");
    out.remove("categoryName");
    return out;
  }

  /** Chuẩn hoá một trường mẫu đơn sang `FormFieldDefinition`, không lộ giá trị `PGobject`. */
  private Map<String, Object> fieldContract(Map<String, Object> row) {
    Map<String, Object> out = new LinkedHashMap<>(row);
    Object decoded = decodeJson(out.get("validationRules"));
    Map<String, Object> rules = new LinkedHashMap<>();
    if (decoded instanceof Map<?, ?> raw)
      raw.forEach((key, value) -> rules.put(String.valueOf(key), value));
    boolean required = Boolean.TRUE.equals(out.get("required"));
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
    out.put("validation", validation);
    out.put("validationRules", rules.isEmpty() ? null : rules);
    out.put("options", optionList(decodeJson(out.get("options"))));
    out.put("fieldLabel", out.get("label"));
    out.put("isRequired", required);
    return out;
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
    return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  private List<String> extensionList(Object raw) {
    if (raw == null) return null;
    if (raw instanceof Collection<?> values)
      return values.stream().filter(Objects::nonNull).map(String::valueOf).toList();
    String value = raw.toString();
    if (value.isBlank() || "null".equals(value)) return null;
    return Arrays.stream(value.split("[,\\s]+")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  private int intOrZero(Object raw) {
    return raw instanceof Number n ? n.intValue() : 0;
  }

  private Map<String, Object> one(String sql, Object id) {
    List<Map<String, Object>> x = jdbc.queryForList(sql, id);
    if (x.isEmpty()) throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return x.getFirst();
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
    if (workflowId == null) {
      jdbc.update("update form_templates set workflow_id=null where id=?", formId);
      jdbc.update("update workflows set form_id=null where form_id=?", formId);
      return;
    }
    List<Map<String, Object>> workflows =
        jdbc.queryForList("select id,status,form_id as \"formId\" from workflows where id=?", workflowId);
    if (workflows.isEmpty())
      throw error("MSG-32", "Không tìm thấy quy trình", HttpStatus.NOT_FOUND);
    Map<String, Object> workflow = workflows.getFirst();
    if (!"PUBLISHED".equals(workflow.get("status")))
      throw error("MSG-81", "Chỉ được gán quy trình đã xuất bản", HttpStatus.UNPROCESSABLE_ENTITY);
    Boolean linkedElsewhere =
        jdbc.queryForObject(
            "select exists(select 1 from form_templates where workflow_id=? and id<>?)",
            Boolean.class,
            workflowId,
            formId);
    Object linkedForm = workflow.get("formId");
    if (Boolean.TRUE.equals(linkedElsewhere)
        || linkedForm instanceof Number n && n.longValue() != formId)
      throw error("MSG-34", "Quy trình đã được gán cho mẫu đơn khác", HttpStatus.CONFLICT);
    jdbc.update("update form_templates set workflow_id=? where id=?", workflowId, formId);
    // Dual-write for one release: ticket-service still reads workflows.form_id.
    jdbc.update("update workflows set form_id=null where form_id=? and id<>?", formId, workflowId);
    jdbc.update("update workflows set form_id=? where id=?", formId, workflowId);
  }

  private String reqStringAlias(Map<String, Object> r, String primary, String alias) {
    Object value = r == null ? null : r.get(primary);
    if (value == null || value.toString().isBlank()) value = r == null ? null : r.get(alias);
    if (value == null || value.toString().isBlank())
      throw error("MSG-58", "Thiếu trường " + primary, HttpStatus.BAD_REQUEST);
    return value.toString().trim();
  }

  private String reqString(Map<String, Object> r, String k) {
    if (r == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Object v = r.get(k);
    if (v == null || v.toString().isBlank())
      throw error("MSG-58", "Thiếu trường " + k, HttpStatus.BAD_REQUEST);
    return v.toString().trim();
  }

  private Long id(Object x) {
    return x == null ? null : ((Number) x).longValue();
  }

  private long requiredId(Map<String, Object> m, String k) {
    Long x = id(m.get(k));
    if (x == null) throw error("MSG-58", "Thiếu id", HttpStatus.BAD_REQUEST);
    return x;
  }

  private int integer(Object x) {
    return x instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(x));
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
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
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail)"
              + " values(?,?,?,?,?::jsonb)",
          Long.parseLong(token.getToken().getSubject()),
          action,
          entityType,
          Objects.toString(target, null),
          mapper.writeValueAsString(detail == null ? Map.of() : detail));
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} entity={} target={}", action, entityType, target, ex);
    }
  }
}

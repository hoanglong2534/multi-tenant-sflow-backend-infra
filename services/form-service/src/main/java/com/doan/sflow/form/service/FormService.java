package com.doan.sflow.form.service;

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
import tools.jackson.databind.ObjectMapper;

@Service
public class FormService {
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
  private final JdbcTemplate jdbc;
  private final ObjectMapper mapper;

  public FormService(JdbcTemplate jdbc, ObjectMapper mapper) {
    this.jdbc = jdbc;
    this.mapper = mapper;
  }

  public List<Map<String, Object>> categories() {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select id,name,parent_id,sort_order from form_categories order by sort_order,id");
    Map<Long, Map<String, Object>> index = new LinkedHashMap<>();
    for (var r : rows) {
      r.put("children", new ArrayList<Map<String, Object>>());
      index.put(((Number) r.get("id")).longValue(), r);
    }
    List<Map<String, Object>> roots = new ArrayList<>();
    for (var r : rows) {
      Object p = r.get("parent_id");
      if (p instanceof Number n && index.containsKey(n.longValue()))
        ((List<Map<String, Object>>) index.get(n.longValue()).get("children")).add(r);
      else roots.add(r);
    }
    return roots;
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> req) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = reqString(req, "name");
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
                  "insert into form_categories(name,parent_id,sort_order,level) values(?,?,?,?)",
                  Statement.RETURN_GENERATED_KEYS);
          p.setString(1, name);
          p.setObject(2, parent);
          p.setInt(3, integer(req.getOrDefault("sortOrder", 0)));
          p.setInt(4, finalLevel);
          return p;
        },
        k);
    return category(Objects.requireNonNull(k.getKey()).longValue());
  }

  public Map<String, Object> category(long id) {
    return one("select id,name,parent_id,sort_order,level from form_categories where id=?", id);
  }

  @Transactional
  public Map<String, Object> updateCategory(long id, Map<String, Object> req) {
    Map<String, Object> c = category(id);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update form_categories set name=?,sort_order=? where id=?",
        Objects.toString(req.getOrDefault("name", c.get("name"))),
        integer(req.getOrDefault("sortOrder", c.get("sort_order"))),
        id);
    return category(id);
  }

  @Transactional
  public void reorderCategories(List<Map<String, Object>> items) {
    for (Map<String, Object> x : items) {
      long id = requiredId(x, "id");
      int order = integer(x.get("sortOrder"));
      jdbc.update("update form_categories set sort_order=? where id=?", order, id);
    }
  }

  @Transactional
  public void deleteCategory(long id) {
    category(id);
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
  }

  public Map<String, Object> list(
      int page, int size, String status, Long categoryId, String q, String sort) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] p = sort == null ? new String[] {"updatedAt", "desc"} : sort.split(",", -1);
    Map<String, String> sortCols =
        Map.of("id", "id", "name", "name", "updatedAt", "updated_at", "createdAt", "created_at");
    String col = sortCols.get(p[0]);
    if (col == null || p.length != 2 || !Set.of("asc", "desc").contains(p[1]))
      throw error("MSG-58", "Trường sort không hợp lệ", HttpStatus.BAD_REQUEST);
    String where =
        " where (?::text is null or f.status=?) and (?::bigint is null or f.category_id=?) and"
            + " (?::text is null or lower(f.name) like lower(?) or lower(coalesce(f.form_code,''))"
            + " like lower(?))";
    String like = q == null ? null : "%" + q + "%";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select f.id,f.form_code as \"formCode\",f.name as \"formName\",f.category_id as"
                + " \"categoryId\",f.status,f.current_version as version,f.created_at as"
                + " \"createdAt\",f.updated_at as \"updatedAt\" from form_templates f"
                + where
                + " order by "
                + col
                + " "
                + p[1]
                + " limit ? offset ?",
            status,
            status,
            categoryId,
            categoryId,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from form_templates f" + where,
            Long.class,
            status,
            status,
            categoryId,
            categoryId,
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
            .sort(p[0] + "," + p[1])
            .build());
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> req, long actor) {
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    String name = reqString(req, "name");
    Long category = id(req.get("categoryId"));
    if (category != null) category(category);
    String code =
        Objects.toString(
                req.getOrDefault(
                    "formCode", "F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()))
            .trim();
    if (code.isBlank()) throw error("MSG-58", "Thiếu trường formCode", HttpStatus.BAD_REQUEST);
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into form_templates(form_code,category_id,name,description,created_by)"
                      + " values(?,?,?,?,?)",
                  Statement.RETURN_GENERATED_KEYS);
          p.setString(1, code);
          p.setObject(2, category);
          p.setString(3, name);
          p.setString(
              4, req.get("description") == null ? null : String.valueOf(req.get("description")));
          p.setLong(5, actor);
          return p;
        },
        k);
    return detail(Objects.requireNonNull(k.getKey()).longValue());
  }

  public Map<String, Object> detail(long id) {
    Map<String, Object> f =
        one(
            "select id,form_code as \"formCode\",category_id as"
                + " \"categoryId\",name,description,status,current_version as"
                + " \"currentVersion\",created_by as \"createdBy\",created_at as"
                + " \"createdAt\",updated_at as \"updatedAt\" from form_templates where id=?",
            id);
    f.put(
        "fields",
        jdbc.queryForList(
            "select id,field_key as \"fieldKey\",field_type as"
                + " \"fieldType\",label,required,sort_order as \"sortOrder\",validation_rules as"
                + " \"validationRules\",options from form_fields where form_id=? order by"
                + " sort_order,id",
            id));
    return f;
  }

  @Transactional
  public Map<String, Object> update(long id, Map<String, Object> req) {
    Map<String, Object> old = detail(id);
    ensureDraft(old);
    if (req == null) throw error("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    Long categoryId = id(req.getOrDefault("categoryId", old.get("categoryId")));
    if (categoryId != null) category(categoryId);
    jdbc.update(
        "update form_templates set name=?,category_id=?,description=?,updated_at=now() where id=?",
        Objects.toString(req.getOrDefault("name", old.get("name"))),
        categoryId,
        req.getOrDefault("description", old.get("description")),
        id);
    return detail(id);
  }

  @Transactional
  public void delete(long id) {
    Map<String, Object> form = detail(id);
    ensureDraft(form);
    Integer used =
        jdbc.queryForObject("select count(*) from workflows where form_id=?", Integer.class, id);
    if (used != null && used > 0)
      throw error("MSG-34", "Mẫu đơn đang được quy trình sử dụng", HttpStatus.CONFLICT);
    jdbc.update("delete from form_templates where id=?", id);
  }

  @Transactional
  public List<Map<String, Object>> replaceFields(long id, List<Map<String, Object>> fields) {
    Map<String, Object> f = detail(id);
    ensureDraft(f);
    Set<String> keys = new HashSet<>();
    jdbc.update("delete from form_fields where form_id=?", id);
    int order = 0;
    for (Map<String, Object> x : fields) {
      String key = reqString(x, "fieldKey"),
          type = reqString(x, "fieldType"),
          label = reqString(x, "label");
      if (!keys.add(key) || !FIELD_TYPES.contains(type))
        throw error(
            "MSG-58", "fieldKey bị trùng hoặc fieldType không hợp lệ", HttpStatus.BAD_REQUEST);
      jdbc.update(
          "insert into"
              + " form_fields(form_id,field_key,field_type,label,required,sort_order,validation_rules,options)"
              + " values(?,?,?,?,?,?,?::jsonb,?::jsonb)",
          id,
          key,
          type,
          label,
          Boolean.TRUE.equals(x.get("required")),
          integer(x.getOrDefault("sortOrder", order++)),
          json(x.get("validationRules")),
          json(x.get("options")));
    }
    return (List<Map<String, Object>>) detail(id).get("fields");
  }

  public Map<String, Object> publishCheck(long id) {
    Map<String, Object> f = detail(id);
    List<?> fields = (List<?>) f.get("fields");
    List<String> issues = new ArrayList<>();
    if (fields.isEmpty()) issues.add("At least one field is required");
    if (f.get("categoryId") == null) issues.add("A category is required");
    return Map.of("publishable", issues.isEmpty(), "issues", issues);
  }

  public int workflowLinked(long id) {
    return jdbc.queryForObject("select count(*) from workflows where form_id=?", Integer.class, id);
  }

  public List<Map<String, Object>> fieldReferences(long id, String fieldKey) {
    detail(id);
    return jdbc.queryForList(
        "select distinct w.id,w.name,w.status from workflows w join workflow_steps s on"
            + " s.workflow_id=w.id where w.form_id=? and coalesce(s.conditions::text,'') like ?",
        id,
        "%" + fieldKey + "%");
  }

  @Transactional
  public Map<String, Object> publish(long id, long actor) {
    Map<String, Object> check = publishCheck(id);
    if (!Boolean.TRUE.equals(check.get("publishable")))
      throw error("MSG-81", "Mẫu đơn chưa đủ điều kiện xuất bản", HttpStatus.UNPROCESSABLE_ENTITY);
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
        "update form_templates set status='PUBLISHED',current_version=?,updated_at=now() where"
            + " id=?",
        v,
        id);
    return detail(id);
  }

  @Transactional
  public Map<String, Object> archive(long id) {
    Map<String, Object> f = detail(id);
    jdbc.update("update form_templates set status='ARCHIVED',updated_at=now() where id=?", id);
    return detail(id);
  }

  @Transactional
  public Map<String, Object> duplicate(long id, long actor) {
    Map<String, Object> f = detail(id);
    Map<String, Object> req = new HashMap<>();
    req.put("name", f.get("name") + " (bản sao)");
    req.put("formCode", "F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    req.put("categoryId", f.get("categoryId"));
    req.put("description", f.get("description"));
    Map<String, Object> copy = create(req, actor);
    replaceFields(
        ((Number) copy.get("id")).longValue(), (List<Map<String, Object>>) f.get("fields"));
    return detail(((Number) copy.get("id")).longValue());
  }

  public List<Map<String, Object>> versions(long id) {
    detail(id);
    return jdbc.queryForList(
        "select id,version_number as \"versionNumber\",fields_snapshot as"
            + " \"fieldsSnapshot\",published_at as \"publishedAt\",published_by as \"publishedBy\""
            + " from form_versions where form_id=? order by version_number desc",
        id);
  }

  @Transactional
  public Map<String, Object> restore(long id, int version) {
    Map<String, Object> form = detail(id);
    ensureDraft(form);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select fields_snapshot from form_versions where form_id=? and version_number=?",
            id,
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
      replaceFields(id, fields);
    } catch (Exception e) {
      throw error("MSG-59", "Không đọc được snapshot phiên bản", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    return detail(id);
  }

  private int categoryLevel(long id) {
    return ((Number) category(id).get("level")).intValue();
  }

  private void ensureDraft(Map<String, Object> f) {
    if (!"DRAFT".equals(f.get("status")))
      throw error("MSG-34", "Chỉ có thể sửa mẫu đơn ở trạng thái DRAFT", HttpStatus.CONFLICT);
  }

  private String json(Object value) {
    try {
      return value == null ? "null" : mapper.writeValueAsString(value);
    } catch (Exception e) {
      throw error("MSG-58", "JSON không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private Map<String, Object> one(String sql, Object id) {
    List<Map<String, Object>> x = jdbc.queryForList(sql, id);
    if (x.isEmpty()) throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return x.getFirst();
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
}

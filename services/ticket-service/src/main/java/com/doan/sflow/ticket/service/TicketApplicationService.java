package com.doan.sflow.ticket.service;

import com.doan.sflow.ticket.repository.TicketQueryText;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.ticket.repository.CodeSequenceInitializer;
import com.doan.sflow.ticket.repository.CodeSequenceRepository;
import com.doan.sflow.ticket.repository.TicketJpaSupport;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
public class TicketApplicationService {
  private static final Logger log = LoggerFactory.getLogger(TicketApplicationService.class);

  private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);
  private static final Set<String> TICKET_STATUSES =
      Set.of("DRAFT", "PENDING", "REVISION_REQUESTED", "APPROVED", "REJECTED", "CANCELLED", "RECALLED");

  private final TicketJpaSupport jpa;
  private final CodeSequenceRepository codeSequences;
  private final CodeSequenceInitializer codeSequenceInitializer;
  private final TenantPlanRepository tenantPlans;

  private final ObjectMapper mapper;
  private final RagStorageClient ragStorageClient;

  public TicketApplicationService(
      TicketJpaSupport jpa,
      CodeSequenceRepository codeSequences,
      CodeSequenceInitializer codeSequenceInitializer,
      TenantPlanRepository tenantPlans,
      ObjectMapper mapper,
      org.springframework.beans.factory.ObjectProvider<RagStorageClient> ragStorageClient) {
    this.jpa = jpa;
    this.codeSequences = codeSequences;
    this.codeSequenceInitializer = codeSequenceInitializer;
    this.tenantPlans = tenantPlans;
    this.mapper = mapper;
    this.ragStorageClient = ragStorageClient.getIfAvailable();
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
    String data = json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", Map.of()));
    String priority = priority(req.get("priority"));
    OffsetDateTime now = OffsetDateTime.now();
    Ticket ticket =
        Ticket.builder()
            .formId(formId)
            .formVersionId((long) version)
            .submitterId(actor)
            .status("DRAFT")
            .data(data)
            .priority(priority)
            .revisionCount(0)
            .submissionRound(0)
            .currentVersion(1)
            .createdAt(now)
            .updatedAt(now)
            .build();
    jpa.saveAndFlush(ticket);
    return detail(ticket.getId(), actor, true);
  }

  public Map<String, Object> internalTicketAttachmentStorage() {
    Long totalBytes = jpa.scalar(TicketQueryText.Q_1, Long.class);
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
    Ticket ticket = jpa.find(Ticket.class, id);
    ticket.setData(json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", t.get("data"))));
    ticket.setPriority(priority(req.getOrDefault("priority", t.get("priority"))));
    ticket.setCurrentVersion(ticket.getCurrentVersion() + 1);
    ticket.setUpdatedAt(OffsetDateTime.now());
    return detail(id, actor, true);
  }

  @Transactional
  public void delete(long id, long actor) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> t = owned(id, actor);
    if (!"DRAFT".equals(t.get("status")))
      throw error("MSG-34", "Chỉ xóa được đơn nháp", HttpStatus.CONFLICT);
    jpa.delete(jpa.find(Ticket.class, id));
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
    Ticket ticketEntity = jpa.find(Ticket.class, id);
    ticketEntity.setData(json(values));
    long formId = ((Number) ticket.get("form_id")).longValue();
    Long workflowId = firstWorkflow(formId);
    if (workflowId == null)
      throw error(
          "MSG-82", "Mẫu đơn chưa gán quy trình đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> steps =
        jpa.rows(
            TicketQueryText.Q_2
                + "s.assignmentType as assignment_type,s.assignmentValue as assignment_value,"
                + "s.assignmentStrategy as assignment_strategy,s.stepOrder as step_order,"
                + "s.slaHours as sla_hours,s.fallbackUser.id as fallback_user_id)"
                + TicketQueryText.Q_3,
            workflowId);
    if (steps.isEmpty())
      throw error("MSG-82", "Quy trình chưa có bước", HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep old : currentSteps(id)) jpa.delete(old);
    jpa.flush();
    OffsetDateTime now = OffsetDateTime.now();
    boolean first = true;
    Long firstAssignee = null;
    Long firstDelegate = null;
    for (Map<String, Object> step : steps) {
      String strategy = Objects.toString(step.get("assignment_strategy"), "");
      // BE-74: chỉ bước tới lượt mới chọn người. Các bước sau giữ WAITING, chưa có người giữ,
      // để phép loại "đã xử lý" và uỷ quyền mới được áp dụng đúng vào lúc bước đó mở ra.
      Long assignee = null;
      Long delegate = null;
      String createdFrom = "RULE";
      if (first) {
        assignee = resolveAssignee(step, actor, id, strategy);
        // BE-99: không có ứng viên hợp lệ thì giao quản trị doanh nghiệp thay vì để đơn treo không
        // ai giữ. Nếu vẫn không có (tenant chưa có admin), bước cứ ở lại chờ ghi đè.
        // BE-113: QUEUE/MANUAL phải giữ bước chưa giao để vào hàng đợi / giao tay.
        if (assignee == null && !Set.of("QUEUE", "MANUAL").contains(strategy)) {
          Long admin = jpa.scalar(TicketQueryText.Q_229, Long.class);
          if (admin != null && admin != actor) {
            assignee = admin;
            createdFrom = "ADMIN_FALLBACK";
          }
        }
        delegate = assignee == null ? null : activeDelegate(assignee);
      }
      String status = first ? "PENDING" : "WAITING";
      Integer sla = step.get("sla_hours") instanceof Number n ? n.intValue() : null;
      // BE-124: bước đầu vào hàng đợi chung / chờ giao tay cũng có hạn = lúc vào bước + slaHours,
      // không phụ thuộc đã có người giữ hay chưa. Các bước sau chỉ tính hạn khi được mở.
      boolean noDue = !first;
      TicketStep created =
          TicketStep.builder()
              .ticketId(id)
              .workflowStepId(((Number) step.get("id")).longValue())
              .assigneeUserId(delegate == null ? assignee : delegate)
              // BE-75: lưu người bị uỷ quyền (assignee gốc) để huỷ uỷ quyền trả việc lại được.
              .delegatedFromUserId(delegate == null ? null : assignee)
              .status(status)
              .stepOrder((Integer) step.get("step_order"))
              .stepName(Objects.toString(step.get("name"), null))
              .stepType(Objects.toString(step.get("step_type"), null))
              .dueDate(noDue || sla == null ? null : now.plusHours(sla))
              .assignedByRule(strategy)
              .createdFrom(createdFrom)
              .startedAt(first ? now : null)
              .build();
      jpa.saveAndFlush(created);
      if (first) {
        firstAssignee = assignee;
        firstDelegate = delegate;
      }
      first = false;
    }
    String code =
        ticket.get("ticket_code") == null
            ? nextTicketCode(formId)
            : ticket.get("ticket_code").toString();
    ticketEntity.setStatus("PENDING");
    ticketEntity.setTicketCode(code);
    ticketEntity.setSubmittedAt(now);
    ticketEntity.setSubmissionRound(ticketEntity.getSubmissionRound() + 1);
    ticketEntity.setCurrentVersion(ticketEntity.getCurrentVersion() + 1);
    ticketEntity.setUpdatedAt(now);
    ticketEntity.setCompletedAt(null);
    // BE-76: thông báo phải được ghi sau khi mã đơn/trạng thái đã có trên entity.
    if (firstAssignee != null)
      notifyUser(
          firstDelegate == null ? firstAssignee : firstDelegate,
          "TICKET_ASSIGNED",
          "có bước mới chờ bạn xử lý",
          id);
    String submitAction = "RECALLED".equals(ticket.get("status")) ? "RESUBMIT" : "SUBMIT";
    logEvent(id, null, null, submitAction, actor, null, null, "PENDING", null, null, null);
    return detail(id, actor, true);
  }

  /** BE-66: mã đơn theo từng mã mẫu đơn và tháng, đánh số qua bảng `code_sequences`. */
  private String nextTicketCode(long formId) {
    String formCode = jpa.scalar(TicketQueryText.Q_4, String.class, formId);
    if (formCode == null) throw error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND);
    String code = formCode.trim();
    String month = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
    String key = code + "-" + month;
    // Tạo hàng trong transaction riêng: va chạm unique chỉ rollback transaction đó,
    // không đánh dấu rollback-only cho transaction đang gửi đơn.
    try {
      codeSequenceInitializer.ensure(key);
    } catch (org.springframework.dao.DataIntegrityViolationException ignored) {
      // Request khác đã tạo cùng key trước đó.
    }
    // JPQL update có điều kiện số cũ: atomic và không cần FOR UPDATE thuần SQL.
    for (int attempt = 0; attempt < 5; attempt++) {
      Integer current = codeSequences.lastNumber(key);
      if (current == null)
        throw error("MSG-58", "Không khoá được số thứ tự", HttpStatus.CONFLICT);
      int next = current + 1;
      if (next > 9999)
        throw error("MSG-116", "Mẫu đơn đã dùng hết 9.999 số thứ tự trong tháng", HttpStatus.UNPROCESSABLE_ENTITY);
      if (codeSequences.advance(key, current, next, OffsetDateTime.now()) == 1)
        return code + "-" + month + "-" + String.format("%04d", next);
    }
    throw error("MSG-58", "Không khoá được số thứ tự", HttpStatus.CONFLICT);
  }

  private void logEvent(long ticketId, Long stepId, String stepCode, String action, Long actor,
      Long onBehalfOf, Long target, String toStatus, String comment, String fromStatus, String stepName) {
    String actorName = jpa.scalar(TicketQueryText.Q_5, String.class, actor);
    jpa.saveAndFlush(
        TicketApprovalLog.builder()
            .id(java.util.UUID.randomUUID())
            .ticketId(ticketId)
            .stepId(stepId)
            .stepCode(stepCode)
            .action(action)
            .actorId(actor)
            .actorName(actorName)
            .targetId(target)
            .fromStatus(fromStatus == null ? "PENDING" : fromStatus)
            .toStatus(toStatus)
            .comment(comment)
            .createdAt(OffsetDateTime.now())
            .build());
  }

  private void validateTicketValues(long ticketId, long formId, Object rawValues) {
    if (!(rawValues instanceof Map<?, ?> values))
      throw error("MSG-58", "Giá trị các trường phải là một đối tượng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> fields = jpa.rows(
        TicketQueryText.Q_6
            + TicketQueryText.Q_7
            + TicketQueryText.Q_8,
        formId);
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
        Long files =
            jpa.scalar(
                TicketQueryText.Q_9,
                Long.class,
                ticketId,
                key);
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
    return jpa.firstScalar(
        TicketQueryText.Q_10
            + TicketQueryText.Q_11,
        Long.class,
        delegator,
        currentDate());
  }

  public PageResult<Map<String, Object>> list(int page, int size, String status, String q, String sort, Map<String,String> filters, long actor) {
    if (!hasPermission(actor, "TICKET_VIEW_ALL"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_ALL", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, null);
  }

  public PageResult<Map<String, Object>> mine(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (!hasPermission(actor, "TICKET_VIEW_OWN"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_OWN", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, actor);
  }

  public PageResult<Map<String, Object>> related(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_12 + a.p(actor)
        + TicketQueryText.Q_13 + a.p(actor) + "))"
        + commonTicketFilters(a, status, q, filters, null);
    List<Map<String, Object>> data = ticketPageRows(where, a, orderClause(sort, "createdAt,desc", "t"), page, size);
    data = frontendTicketRows(data);
    long total = jpa.count(TicketQueryText.Q_14 + where, a.values());
    return pageResult(page, size, sort, "createdAt,desc", data, total);
  }

  public Map<String, Object> export(long actor, String status, String q) {
    if (!hasPermission(actor, "REPORT_EXPORT"))
      throw error("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    boolean all = hasPermission(actor, "TICKET_VIEW_ALL");
    if (!all && !hasPermission(actor, "TICKET_VIEW_OWN"))
      throw error("MSG-30", "Thiếu quyền xem đơn", HttpStatus.FORBIDDEN);
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_15 + (all ? "1=1" : "t.submitterId=" + a.p(actor))
        + statusFilter(a, status) + searchFilter(a, q, false);
    List<Map<String, Object>> rows =
        jpa.rows(
            TicketQueryText.Q_16
                + "t.submitterId as submitterId,t.status as status,t.submittedAt as submittedAt)"
                + TicketQueryText.Q_17 + where + TicketQueryText.Q_18,
            a.values());
    return Map.of("items", rows, "count", rows.size());
  }

  /** BE-114: xuất đúng tab đang xem và bộ lọc thành tệp xlsx (EP-08-13), giữ nguyên path. */
  @SuppressWarnings("unchecked")
  public byte[] exportTickets(
      long actor, String scope, String statuses, String q, String sort, Map<String, String> filters) {
    if (!hasPermission(actor, "REPORT_EXPORT"))
      throw error("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    Map<String, String> f = new LinkedHashMap<>(filters == null ? Map.of() : filters);
    String departmentId = f.remove("departmentId");
    List<Map<String, Object>> rows = new ArrayList<>();
    long total;
    int page = 0;
    while (true) {
      PageResult<Map<String, Object>> chunk =
          switch (Objects.toString(scope, "all")) {
            case "mine" -> mine(actor, page, 100, statuses, q, sort, f);
            case "assigned" -> assigned(actor, page, 100, statuses, q, sort, f);
            case "related" -> related(actor, page, 100, statuses, q, sort, f);
            case "department" -> department(actor, page, 100, statuses, q, departmentId, sort, f);
            default -> list(page, 100, statuses, q, sort, f, actor);
          };
      rows.addAll(chunk.getData());
      total = chunk.getMeta().getTotalElements();
      if (chunk.getData().isEmpty() || rows.size() >= total) break;
      page++;
    }
    List<Map<String, Object>> exportRows = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> d = detail(((Number) row.get("id")).longValue(), 0, false);
      Map<String, Object> form = (Map<String, Object>) d.get("form");
      Map<String, Object> category = (Map<String, Object>) form.get("category");
      Map<String, Object> creator = (Map<String, Object>) d.get("creator");
      Map<String, Object> current =
          ((List<Map<String, Object>>) d.get("steps")).stream()
              .filter(s -> "IN_PROGRESS".equals(s.get("status")))
              .findFirst()
              .orElse(null);
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("ticketCode", d.get("ticketCode"));
      item.put("status", d.get("status"));
      item.put("formName", form.get("formName"));
      item.put("categoryName", category == null ? null : category.get("categoryName"));
      item.put("submitter", creator == null ? null : creator.get("fullName"));
      item.put("priority", d.get("priority"));
      item.put("submittedAt", d.get("submittedAt"));
      item.put("updatedAt", d.get("updatedAt"));
      item.put("completedAt", d.get("completedAt"));
      item.put("currentStep", current == null ? null : current.get("stepName"));
      exportRows.add(item);
    }
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put(
        "Đơn",
        table(
            exportRows,
            "ticketCode:Mã đơn", "status:Trạng thái", "formName:Mẫu đơn", "categoryName:Lĩnh vực",
            "submitter:Người gửi", "priority:Độ ưu tiên", "submittedAt:Ngày gửi", "updatedAt:Cập nhật",
            "completedAt:Hoàn thành", "currentStep:Bước hiện tại"));
    return XlsxWorkbookWriter.write(sheets);
  }

  public PageResult<Map<String, Object>> assigned(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where =
        TicketQueryText.Q_19
            + TicketQueryText.Q_20
            + commonTicketFilters(a, status, q, filters, null);
    List<Map<String, Object>> candidates =
        jpa.rows(
            TicketQueryText.Q_16
                + "t.submitterId as submitterId,t.status as status,t.submittedAt as submittedAt,"
                + "t.createdAt as createdAt,t.updatedAt as updatedAt,t.completedAt as completedAt,"
                + "t.priority as priority,s.id as stepId,s.assigneeUserId as assigneeUserId,"
                + "s.assignedByRule as assignedByRule,"
                + "s.delegatedFromUserId as delegatedFromUserId,s.startedAt as startedAt,"
                + "u.department.id as submitterDepartmentId)"
                + TicketQueryText.Q_21
                + TicketQueryText.Q_22 + where,
            a.values());
    boolean awaiting = "true".equalsIgnoreCase(filters.get("awaitingMyAssignment"));
    Long delegationId = filters.get("delegationId") == null ? null : Long.valueOf(filters.get("delegationId"));
    List<Map<String, Object>> matched = new ArrayList<>();
    for (Map<String, Object> row : candidates) {
      Object assignee = row.get("assigneeUserId");
      if (awaiting) {
        if (assignee != null || !"MANUAL".equals(row.get("assignedByRule"))) continue;
        Object dept = row.get("submitterDepartmentId");
        Long manager = dept instanceof Number n ? nearestManager(n.longValue()) : null;
        if (manager == null || manager != actor) continue;
      } else if (!(assignee instanceof Number n) || n.longValue() != actor) {
        continue;
      }
      if (delegationId != null) {
        Object delegatedFrom = row.get("delegatedFromUserId");
        Object started = row.get("startedAt");
        if (!(delegatedFrom instanceof Number from) || !(started instanceof OffsetDateTime startedAt)) continue;
        if (!activeDelegation(delegationId, actor, from.longValue(), startedAt.toLocalDate())) continue;
      }
      matched.add(row);
    }
    String[] bits = normalizeSort(sort, "submittedAt,desc").split(",");
    matched.sort((l, r) -> {
      int compared = compareValues(l.get(bits[0]), r.get(bits[0]), bits[1]);
      return compared != 0 ? compared : Long.compare(idOf(r.get("id")), idOf(l.get("id")));
    });
    int from = Math.min(page * size, matched.size());
    int to = Math.min(from + size, matched.size());
    List<Map<String, Object>> rows = frontendTicketRows(new ArrayList<>(matched.subList(from, to)));
    return pageResult(page, size, sort, "submittedAt,desc", rows, matched.size());
  }

  public PageResult<Map<String, Object>> department(long actor, int page, int size, String status, String q,
      String departmentIds, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    validateReportDepartments(actor, departmentIds, false);
    if (!hasPermission(actor, "TICKET_VIEW_DEPT"))
      throw error("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    List<Long> roots = parseIds(departmentIds);
    List<Long> managed = jpa.list(TicketQueryText.Q_23, Long.class, actor);
    Set<Long> scope = departmentTree(roots.isEmpty() ? managed : roots);
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_24;
    if (scope.isEmpty()) where += " and 1=0";
    else where += TicketQueryText.Q_25 + a.p(scope) + ")";
    where += commonTicketFilters(a, status, q, withoutKey(filters, "departmentId"), null);
    List<Map<String, Object>> data = ticketPageRows(where, a, orderClause(sort, "submittedAt,desc", "t"), page, size);
    data = frontendTicketRows(data);
    long total = jpa.count(TicketQueryText.Q_14 + where, a.values());
    return pageResult(page, size, sort, "submittedAt,desc", data, total);
  }

  /** Chữ ký cũ chỉ lọc theo một mẫu đơn — giữ cho các lời gọi nội bộ. */
  public PageResult<Map<String, Object>> queue(long actor, int page, int size, Long formId) {
    return queue(
        actor,
        page,
        size,
        Set.of(),
        formId == null ? Set.of() : Set.of(formId),
        false);
  }

  /** BE-118: trả đúng hợp đồng QueueRow của giao diện kèm meta.filters. */
  public PageResult<Map<String, Object>> queue(
      long actor,
      int page,
      int size,
      Collection<Long> departmentIds,
      Collection<Long> formIds,
      boolean nearDueOnly) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!hasPermission(actor, "TICKET_PROCESS"))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    Set<Long> roles = roleIds(actor);
    boolean active = isActiveUser(actor);
    Set<Long> selectedDepartments = departmentIds == null ? Set.of() : new HashSet<>(departmentIds);
    Set<Long> selectedForms = formIds == null ? Set.of() : new HashSet<>(formIds);
    Map<Long, List<Map<String, Object>>> fieldsByForm = new HashMap<>();
    Map<Long, Integer> candidateCountByRole = new HashMap<>();
    Map<Long, Map<String, Object>> queueForms = new LinkedHashMap<>();
    List<Map<String, Object>> data = new ArrayList<>();
    for (Map<String, Object> row :
        jpa.rows(TicketQueryText.Q_230 + TicketQueryText.Q_231 + TicketQueryText.Q_232
            + TicketQueryText.Q_233)) {
      Long roleId = jsonRoleId(row.get("assignmentValue"));
      if (!active || roleId == null || !roles.contains(roleId)) continue;
      Object departmentId = row.get("departmentId");
      if (!selectedDepartments.isEmpty()
          && !(departmentId instanceof Number dept && selectedDepartments.contains(dept.longValue())))
        continue;
      long formId = ((Number) row.get("formId")).longValue();
      if (!selectedForms.isEmpty() && !selectedForms.contains(formId)) continue;
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("ticketId", row.get("id"));
      item.put("ticketCode", row.get("ticketCode"));
      item.put("version", row.get("version"));
      item.put("formName", row.get("formName"));
      Object creator = person(row.get("submitterId"), row.get("creatorName"), row.get("creatorAvatar"));
      item.put("creator", creator == null ? Map.of() : creator);
      item.put("submittedAt", row.get("submittedAt"));
      Object enteredAt = row.get("startedAt");
      if (enteredAt == null) enteredAt = row.get("submittedAt");
      if (enteredAt == null) enteredAt = row.get("updatedAt");
      item.put("enteredAt", enteredAt);
      item.put("stepName", row.get("stepName"));
      item.put(
          "department",
          departmentId instanceof Number dept && row.get("departmentName") instanceof String name
              ? Map.of("id", dept.longValue(), "name", name)
              : null);
      item.put("summary", queueSummary(row.get("data"), formId, fieldsByForm));
      item.put("dueDate", row.get("dueDate"));
      String overdue = overdue(row.get("dueDate"), row.get("startedAt"));
      item.put("overdue", overdue);
      item.put("priority", priority(row.get("priority")));
      item.put(
          "candidateCount",
          candidateCountByRole.computeIfAbsent(
              roleId,
              id -> jpa.list(TicketQueryText.Q_149 + TicketQueryText.Q_150 + TicketQueryText.Q_151,
                  Long.class, id).size()));
      if (nearDueOnly && overdue == null) continue;
      data.add(item);
      queueForms.putIfAbsent(
          formId, Map.of("id", formId, "formName", Objects.toString(row.get("formName"), "")));
    }
    int from = Math.min(page * size, data.size());
    int to = Math.min(from + size, data.size());
    return PageResult.of(
        new ArrayList<>(data.subList(from, to)),
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(data.size())
            .totalPages((int) Math.ceil(data.size() / (double) size))
            .sort("dueDate,asc")
            .filters(queueFilters(roles, active, queueForms))
            .build());
  }

  private Map<String, Object> queueFilters(
      Set<Long> roles, boolean active, Map<Long, Map<String, Object>> forms) {
    Map<Long, Map<String, Object>> departments = new LinkedHashMap<>();
    boolean member = false;
    for (Map<String, Object> row : jpa.rows(TicketQueryText.Q_234)) {
      Long roleId = jsonRoleId(row.get("assignmentValue"));
      if (!active || roleId == null || !roles.contains(roleId)) continue;
      member = true;
      Object id = row.get("departmentId");
      if (id instanceof Number dept && row.get("departmentName") instanceof String name)
        departments.putIfAbsent(dept.longValue(), Map.of("id", dept.longValue(), "name", name));
    }
    return Map.of(
        "departments", new ArrayList<>(departments.values()),
        "forms", new ArrayList<>(forms.values()),
        "isQueueMember", member);
  }

  private String queueSummary(
      Object data, long formId, Map<Long, List<Map<String, Object>>> fieldsByForm) {
    Object values = decodeJson(data);
    if (!(values instanceof Map<?, ?> map)) return null;
    for (Map<String, Object> field : fieldsByForm.computeIfAbsent(formId, this::frontendFormFields)) {
      if (!Set.of("TEXT", "TEXTAREA").contains(Objects.toString(field.get("fieldType"), ""))) continue;
      Object value = map.get(field.get("fieldKey"));
      if (value instanceof String text && !text.isBlank()) return text;
    }
    return null;
  }

  @Transactional
  public Map<String, Object> claim(long ticketId, long actor) {
    if (!hasPermission(actor, "TICKET_PROCESS"))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    TicketStep step =
        jpa.lockedFirst(
            TicketQueryText.Q_30
                + TicketQueryText.Q_31,
            TicketStep.class,
            ticketId);
    if (step == null)
      throw error("MSG-32", "Không tìm thấy việc trong hàng đợi", HttpStatus.NOT_FOUND);
    Long workflowStepId = step.getWorkflowStepId();
    WorkflowStep definition = workflowStepId == null ? null : jpa.find(WorkflowStep.class, workflowStepId);
    // SQL cũ join workflow_steps: thiếu định nghĩa bước thì không có row, trả MSG-32.
    if (definition == null)
      throw error("MSG-32", "Không tìm thấy việc trong hàng đợi", HttpStatus.NOT_FOUND);
    String strategy = definition.getAssignmentStrategy();
    if (step.getAssigneeUserId() != null
        || !"QUEUE".equals(strategy)
        || !eligibleQueueCandidate(definition, actor))
      throw error(
          "MSG-97", "Việc đã được nhận hoặc bạn không thuộc nhóm ứng viên", HttpStatus.CONFLICT);
    step.setAssigneeUserId(actor);
    step.setStartedAt(OffsetDateTime.now());
    notifyUser(actor, "TICKET_ASSIGNED", "bạn đã nhận việc từ hàng đợi", ticketId);
    return detail(ticketId, actor, false);
  }

  @Transactional
  public Map<String, Object> release(long ticketId, long actor) {
    TicketStep step =
        jpa.lockedFirst(
            TicketQueryText.Q_32
                + TicketQueryText.Q_33,
            TicketStep.class,
            ticketId,
            actor);
    if (step == null)
      throw error("MSG-30", "Bạn không giữ việc đang chờ này", HttpStatus.FORBIDDEN);
    WorkflowStep definition =
        step.getWorkflowStepId() == null ? null : jpa.find(WorkflowStep.class, step.getWorkflowStepId());
    // SQL cũ join workflow_steps: thiếu định nghĩa bước thì không có row, trả MSG-30.
    if (definition == null)
      throw error("MSG-30", "Bạn không giữ việc đang chờ này", HttpStatus.FORBIDDEN);
    if (!"QUEUE".equals(definition.getAssignmentStrategy()))
      throw error("MSG-34", "Chỉ có thể trả bước hàng đợi về nhóm", HttpStatus.CONFLICT);
    if (step.getActionAt() != null)
      throw error("MSG-96", "Không thể trả việc sau khi đã xử lý", HttpStatus.CONFLICT);
    step.setAssigneeUserId(null);
    step.setStartedAt(null);
    return detail(ticketId, actor, false);
  }

  private boolean eligibleQueueCandidate(Map<String, Object> step, long actor) {
    if (!"ROLE".equals(step.get("assignment_type"))) return false;
    Long roleId = jsonRoleId(step.get("assignment_value"));
    return roleId != null && isActiveUser(actor) && roleIds(actor).contains(roleId);
  }

  private boolean eligibleQueueCandidate(WorkflowStep step, long actor) {
    if (!"ROLE".equals(step.getAssignmentType())) return false;
    Long roleId = jsonRoleId(step.getAssignmentValue());
    return roleId != null && isActiveUser(actor) && roleIds(actor).contains(roleId);
  }

  private Long jsonRoleId(Object raw) {
    Object decoded = raw;
    try {
      if (raw instanceof String s) decoded = mapper.readValue(s, Object.class);
    } catch (Exception ignored) {
    }
    if (decoded instanceof Map<?, ?> m) decoded = m.get("roleId");
    if (decoded instanceof Number n) return n.longValue();
    // Khớp cast ::bigint của SQL cũ: chấp nhận cả {"roleId":"5"} và assignment_value scalar "5".
    if (decoded instanceof String s) {
      try { return Long.valueOf(s.trim()); }
      catch (NumberFormatException ignored) { return null; }
    }
    return null;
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
        jpa.rows(
            TicketQueryText.Q_34
                + TicketQueryText.Q_35,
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
    // BE-88: validation_rules là jsonb trên PostgreSQL (đọc ra PGobject), decodeJson ép qua
    // toString nên vẫn ra Map; cấu hình của từng trường phải được áp dụng trước trần chung.
    Object rules = decodeJson(fields.getFirst().get("validation_rules"));
    if (rules instanceof Map<?, ?> m) {
      long configuredMax = configuredMaxSizeMb(m.get("maxSizeMb"));
      if (configuredMax > 0) maxBytes = Math.min(configuredMax, 100L * 1024 * 1024);
      Set<String> configured = configuredExtensions(m.get("allowedExtensions"));
      if (!configured.isEmpty() && !configured.contains(extension))
        throw error("MSG-84", "Đuôi tệp không nằm trong cấu hình trường", HttpStatus.BAD_REQUEST);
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
      TicketAttachment attachment =
          TicketAttachment.builder()
              .ticketId(ticketId)
              .fileName(name)
              .filePath(tenant + "/" + stored)
              .uploadedBy(actor)
              .uploadedAt(OffsetDateTime.now())
              .fileSize(file.getSize())
              .fieldKey(fieldKey)
              .build();
      jpa.saveAndFlush(attachment);
      return Map.of(
          "id",
          Objects.requireNonNull(attachment.getId()),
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
    TicketAttachment row = jpa.find(TicketAttachment.class, attachmentId);
    if (row == null || row.getTicketId() != ticketId)
      throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    return readAttachmentFile(row.getFilePath());
  }

  @Transactional
  public void deleteAttachment(long ticketId, long attachmentId, long actor) {
    Map<String, Object> t = owned(ticketId, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(t.get("status")))
      throw error("MSG-34", "Không thể gỡ tệp ở trạng thái hiện tại", HttpStatus.CONFLICT);
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    TicketAttachment row = jpa.find(TicketAttachment.class, attachmentId);
    if (row == null || row.getTicketId() != ticketId)
      throw error("MSG-32", "Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(row.getFilePath(), "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      Files.deleteIfExists(file);
    } catch (IOException ex) {
      throw error("MSG-58", "Không thể gỡ tệp", HttpStatus.INTERNAL_SERVER_ERROR);
    }
    jpa.delete(row);
  }

  private byte[] readAttachmentFile(String path) {
    Path base =
        Path.of(System.getenv().getOrDefault("SFLOW_FILE_STORAGE_PATH", "/var/lib/sflow/files"))
            .toAbsolutePath()
            .normalize();
    Path file = base.resolve(Objects.toString(path, "")).normalize();
    if (!file.startsWith(base)) throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    try {
      return Files.readAllBytes(file);
    } catch (IOException ex) {
      throw error("MSG-32", "Không tìm thấy tệp", HttpStatus.NOT_FOUND);
    }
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
    String like = q == null ? null : "%" + q.toLowerCase(Locale.ROOT) + "%";
    Set<Long> managers = managerChain(actor);
    Integer callerRank = jpa.scalar(
        TicketQueryText.Q_36, Integer.class, actor);
    Set<Long> processed = new HashSet<>(
        jpa.list(
            TicketQueryText.Q_37
                + " and s.assigneeUserId is not null",
            Long.class,
            ticketId));
    List<Map<String, Object>> users =
        jpa.rows(
            TicketQueryText.Q_38
                + "u.avatarUrl as avatarUrl,d.name as departmentName,p.name as positionName,"
                + TicketQueryText.Q_39
                + TicketQueryText.Q_40
                + TicketQueryText.Q_41
                + TicketQueryText.Q_42
                + " p.rankLevel,u.fullName",
            actor);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : users) {
      long id = ((Number) row.get("id")).longValue();
      if (processed.contains(id)) continue;
      boolean superior = managers.contains(id);
      boolean eligible =
          "ESCALATE".equals(mode)
              ? superior
              : superior
                  || callerRank != null
                      && row.get("rankLevel") instanceof Number rank
                      && rank.intValue() <= callerRank;
      if (!eligible) continue;
      if (like != null
          && !containsIgnoreCase(row.get("fullName"), like)
          && !containsIgnoreCase(row.get("username"), like)) continue;
      row.remove("rankLevel");
      row.remove("username");
      result.add(row);
      if (result.size() == 100) break;
    }
    return result;
  }

  @Transactional
  public Map<String, Object> forward(long ticketId, long actor, Map<String, Object> request) {
    if (!hasPermission(actor, "TICKET_FORWARD"))
      throw error("MSG-30", "Thiếu quyền TICKET_FORWARD", HttpStatus.FORBIDDEN);
    Ticket ticket = jpa.findLocked(Ticket.class, ticketId);
    if (ticket == null) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    if (!"PENDING".equals(ticket.getStatus()))
      throw error("MSG-34", "Đơn không còn chờ xử lý", HttpStatus.CONFLICT);
    if (request.get("version") instanceof Number v
        && v.intValue() != ticket.getCurrentVersion())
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
    List<TicketStep> current = pendingSteps(ticketId, true);
    if (current.isEmpty())
      throw error("MSG-96", "Bước hiện tại đã được xử lý", HttpStatus.CONFLICT);
    TicketStep step = current.getFirst();
    int order = step.getStepOrder();
    Long stepCount = jpa.scalar(TicketQueryText.Q_43, Long.class, ticketId);
    if (stepCount != null && stepCount >= 7)
      throw error("MSG-90", "Quy trình đã đạt giới hạn 7 bước", HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep later : jpa.list(
        TicketQueryText.Q_44, TicketStep.class, ticketId, order)) {
      later.setStepOrder(later.getStepOrder() + 1);
    }
    String forwardName = Objects.toString(step.getStepName(), "Chuyển tiếp");
    String forwardType = Objects.toString(step.getStepType(), "APPROVAL");
    OffsetDateTime now = OffsetDateTime.now();
    step.setStatus("FORWARDED");
    step.setComment(reason);
    step.setActionAt(now);
    step.setCompletedAt(now);
    jpa.saveAndFlush(
        TicketStep.builder()
            .ticketId(ticketId)
            .workflowStepId(null)
            .assigneeUserId(target)
            .status("PENDING")
            .comment(reason)
            .stepOrder(order + 1)
            .startedAt(now)
            .stepName(forwardName)
            .stepType(forwardType)
            .assignedByRule("MANUAL")
            .createdFrom("MANUAL_FORWARD")
            .build());
    ticket.setCurrentVersion(ticket.getCurrentVersion() + 1);
    ticket.setUpdatedAt(now);
    logEvent(ticketId, step.getId(), forwardName, "FORWARD", actor, null, target, "PENDING", reason, "PENDING", forwardName);
    notifyUser(target, "TICKET_ASSIGNED", "bước chuyển tiếp được giao cho bạn", ticketId);
    Map<String, Object> result = detail(ticketId, actor, false);
    auditTicket(actor, "TICKET_FORWARD", ticketId, Map.of("toUserId", target, "reason", reason));
    return result;
  }

  private void assertCurrentAssignee(long ticketId, long actor) {
    List<TicketStep> steps = pendingSteps(ticketId, false);
    if (steps.isEmpty())
      throw error("MSG-32", "Không tìm thấy bước hiện tại", HttpStatus.NOT_FOUND);
    Long assignee = steps.getFirst().getAssigneeUserId();
    if (assignee == null || assignee != actor)
      throw error("MSG-30", "Bạn không phải người đang giữ bước", HttpStatus.FORBIDDEN);
  }

  public List<Map<String, Object>> reassignCandidates(long ticketId, long actor, String q) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    List<TicketStep> current = pendingSteps(ticketId, false);
    if (current.isEmpty())
      throw error("MSG-32", "Không tìm thấy bước đang xử lý", HttpStatus.NOT_FOUND);
    Object holder = current.getFirst().getAssigneeUserId();
    String like = q == null ? null : "%" + q.toLowerCase(Locale.ROOT) + "%";
    boolean admin = isSystemRoleHolder(actor);
    Set<Long> managed = departmentTree(jpa.list(TicketQueryText.Q_23, Long.class, actor));
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    // BE-99: bước chưa có người giữ vẫn phải cho quản trị ghi đè, nên bỏ điều kiện loại holder.
    String holderFilter =
        holder instanceof Number n
            ? TicketQueryText.Q_48 + a.p(n.longValue())
            : TicketQueryText.Q_48_NO_HOLDER;
    String hql =
        TicketQueryText.Q_45
            + "d.name as departmentName,p.name as positionName,"
            + TicketQueryText.Q_46
            + TicketQueryText.Q_47
            + holderFilter;
    if (!admin) {
      if (managed.isEmpty()) return List.of();
      hql += " and u.department.id in " + a.p(managed);
    }
    hql +=
        TicketQueryText.Q_49
            + TicketQueryText.Q_50
            + TicketQueryText.Q_51;
    if (like != null) {
      hql += " and (lower(u.fullName) like " + a.p(like) + " or lower(u.username) like " + a.p(like) + ")";
    }
    hql += TicketQueryText.Q_52
        + " and s.status='PENDING'),u.fullName";
    return jpa.rowsLimited(hql, 100, a.values());
  }

  @Transactional
  public Map<String, Object> reassign(long ticketId, long actor, Map<String, Object> request) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    long to = num(request.get("toUserId"), "toUserId");
    List<TicketStep> current = pendingSteps(ticketId, true);
    Ticket ticket = jpa.find(Ticket.class, ticketId);
    if (current.isEmpty() || ticket == null || !"PENDING".equals(ticket.getStatus()))
      throw error("MSG-34", "Đơn không có bước đang chờ phân công", HttpStatus.CONFLICT);
    TicketStep step = current.getFirst();
    if (reassignCandidates(ticketId, actor, null).stream()
        .noneMatch(c -> ((Number) c.get("id")).longValue() == to))
      throw error(
          "MSG-100", "Người nhận không đủ điều kiện ghi đè", HttpStatus.UNPROCESSABLE_ENTITY);
    Long old = step.getAssigneeUserId();
    step.setAssigneeUserId(to);
    step.setStartedAt(OffsetDateTime.now());
    ticket.setCurrentVersion(ticket.getCurrentVersion() + 1);
    ticket.setUpdatedAt(OffsetDateTime.now());
    if (old != null)
      notifyUser(old, "REQUEST_DECIDED", "bước xử lý đã được chuyển cho người khác", ticketId);
    String reason = Objects.toString(request.get("reason"), "Ghi đè người xử lý");
    logEvent(ticketId, step.getId(), null, "REASSIGN", actor, null, to, "PENDING", reason, "PENDING", null);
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
    OffsetDateTime now = OffsetDateTime.now();
    // SQL cũ dùng join lateral (... order by step_order,id limit 1): mỗi đơn chỉ tính bước PENDING
    // đầu tiên. Gom theo ticketId trong Java để giữ đúng ngữ nghĩa đó mà không cần native SQL.
    Map<Long, TicketStep> firstPendingByTicket = new LinkedHashMap<>();
    for (TicketStep step : jpa.list(
        TicketQueryText.Q_53,
        TicketStep.class)) {
      firstPendingByTicket.putIfAbsent(step.getTicketId(), step);
    }
    Map<Long, String> workflowStepNames = new HashMap<>();
    for (Map<String, Object> row : jpa.rows(
        TicketQueryText.Q_54)) {
      workflowStepNames.put(idOf(row.get("id")), Objects.toString(row.get("name"), ""));
    }
    List<Map<String, Object>> mineAll = new ArrayList<>();
    int pending = 0;
    int overdueCount = 0;
    for (Map<String, Object> row : jpa.rows(
        TicketQueryText.Q_55
            + "coalesce(f.name,'') as formName,coalesce(u.fullName,'') as creatorName,"
            + TicketQueryText.Q_56
            + TicketQueryText.Q_57
            + TicketQueryText.Q_58)) {
      long ticketId = idOf(row.get("ticketId"));
      TicketStep step = firstPendingByTicket.get(ticketId);
      if (step == null || step.getAssigneeUserId() == null || step.getAssigneeUserId() != actor) continue;
      pending++;
      OffsetDateTime due = step.getDueDate();
      boolean overdue = due != null && due.isBefore(now);
      if (overdue) overdueCount++;
      String stepName = step.getStepName();
      if ((stepName == null || stepName.isBlank()) && step.getWorkflowStepId() != null)
        stepName = workflowStepNames.get(step.getWorkflowStepId());
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("ticketId", ticketId);
      item.put("ticketCode", row.get("ticketCode"));
      item.put("formName", row.get("formName"));
      item.put("creatorName", row.get("creatorName"));
      item.put("stepName", stepName == null ? "" : stepName);
      item.put("dueDate", due);
      item.put(
          "deadline",
          overdue ? "OVERDUE" : due != null && due.isBefore(now.plusHours(24)) ? "NEAR" : null);
      item.put("__createdAt", row.get("createdAt"));
      mineAll.add(item);
    }
    mineAll.sort((l, r) -> {
      OffsetDateTime left = (OffsetDateTime) l.get("dueDate");
      OffsetDateTime right = (OffsetDateTime) r.get("dueDate");
      boolean leftOverdue = left != null && left.isBefore(now);
      boolean rightOverdue = right != null && right.isBefore(now);
      if (leftOverdue != rightOverdue) return rightOverdue ? 1 : -1;
      int compared = compareValues(left, right, "asc");
      if (compared != 0) return compared;
      compared = compareValues(l.get("__createdAt"), r.get("__createdAt"), "asc");
      if (compared != 0) return compared;
      return Long.compare(idOf(l.get("ticketId")), idOf(r.get("ticketId")));
    });
    List<Map<String, Object>> mineItems = new ArrayList<>();
    for (Map<String, Object> item : mineAll.subList(0, Math.min(5, mineAll.size()))) {
      Map<String, Object> copy = new LinkedHashMap<>(item);
      copy.remove("__createdAt");
      mineItems.add(copy);
    }
    Map<String, Object> mine = new LinkedHashMap<>();
    mine.put("pendingCount", pending);
    mine.put("overdueCount", overdueCount);
    mine.put("items", mineItems);

    Map<String, Object> dashboard = new LinkedHashMap<>();
    dashboard.put("mine", mine);
    if (canViewOwn) {
      Long running = jpa.scalar(
          TicketQueryText.Q_59,
          Long.class, actor);
      Long revisions = jpa.scalar(
          TicketQueryText.Q_60,
          Long.class, actor);
      Long submitted = jpa.scalar(
          TicketQueryText.Q_61, Long.class, actor);
      List<Map<String, Object>> recent = jpa.rows(
          TicketQueryText.Q_55
              + "coalesce(f.name,'') as formName,t.status as status,"
              + "coalesce(t.submittedAt,t.createdAt) as submittedAt,"
              + "case when coalesce(t.revisionCount,0)>=3 then 0"
              + " else 3-coalesce(t.revisionCount,0) end as revisionsLeft,"
              + TicketQueryText.Q_62
              + TicketQueryText.Q_63
              + TicketQueryText.Q_64
              + TicketQueryText.Q_65
              + TicketQueryText.Q_66,
          actor);
      if (recent.size() > 5) recent = new ArrayList<>(recent.subList(0, 5));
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
    List<Map<String,Object>> managed =
        jpa.rows(
            TicketQueryText.Q_67
                + TicketQueryText.Q_68,
            actor);
    if (managed.isEmpty()) {
      if (selected != null) throw error("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
      return null;
    }
    long selectedId = selected == null ? ((Number) managed.getFirst().get("id")).longValue() : selected;
    Set<Long> allowedTree = departmentTree(jpa.list(TicketQueryText.Q_23, Long.class, actor));
    if (!allowedTree.contains(selectedId)) throw error("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
    List<Map<String,Object>> departments = new ArrayList<>();
    for (Map<String,Object> root : managed) {
      long id = ((Number)root.get("id")).longValue();
      Set<Long> tree = departmentTree(List.of(id));
      Long members = tree.isEmpty() ? 0L : jpa.scalar(
          TicketQueryText.Q_69
              + " and u.status not in ('ANONYMIZED','INACTIVE')", Long.class, tree);
      departments.add(Map.of("id", id, "name", root.get("name"), "memberCount", members == null ? 0 : members));
    }
    Set<Long> tree = departmentTree(List.of(selectedId));
    if (tree.isEmpty()) tree = Set.of(selectedId);
    OffsetDateTime now = OffsetDateTime.now();
    OffsetDateTime monthStart = monthStartUtc();
    Long running = jpa.scalar(
        TicketQueryText.Q_70
            + " and t.status in ('PENDING','REVISION_REQUESTED')", Long.class, tree);
    Long overdue = jpa.scalar(
        TicketQueryText.Q_70
            + TicketQueryText.Q_71
            + TicketQueryText.Q_72
            + TicketQueryText.Q_73, Long.class, tree, now);
    Long completed = jpa.scalar(
        TicketQueryText.Q_70
            + " and t.completedAt>=?2 and t.completedAt<?3", Long.class, tree, monthStart, monthStart.plusMonths(1));
    List<Map<String,Object>> overdueTickets = jpa.rowsLimited(
        TicketQueryText.Q_55
            + TicketQueryText.Q_74
            + TicketQueryText.Q_75
            + TicketQueryText.Q_76
            + " and s.ticketId=t.id and s.status='PENDING' and s.dueDate<?2"
            + TicketQueryText.Q_77
            + TicketQueryText.Q_78,
        5,
        tree, now);
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("departments", departments);
    result.put("selectedId", selectedId);
    result.put("runningCount", running == null ? 0 : running);
    result.put("overdueCount", overdue == null ? 0 : overdue);
    result.put("completedThisMonth", completed == null ? 0 : completed);
    result.put("overdueTickets", overdueTickets);
    return result;
  }

  private Map<String,Object> dashboardTenant() {
    Map<String,Object> quota = ticketQuota();
    Map<String,Object> result = new LinkedHashMap<>();
    Long users = jpa.scalar(
        TicketQueryText.Q_79, Long.class);
    // Giới hạn lấy từ repository DB master; số người dùng đếm trong DB tenant.
    TenantPlan plan = tenantPlans.findByTenantCode(com.doan.sflow.tenancy.TenantContext.current());
    Map<String,Object> userMetric = new LinkedHashMap<>();
    userMetric.put("used", users == null ? 0 : users);
    userMetric.put("limit", plan.getMaxUsers());
    result.put("users", userMetric);
    result.put("departmentCount", jpa.scalar(TicketQueryText.Q_80, Long.class));
    Map<String,Object> ticketMetric = new LinkedHashMap<>();
    ticketMetric.put("used", quota.get("used"));
    ticketMetric.put("limit", quota.get("limit"));
    result.put("ticketsThisMonth", ticketMetric);
    result.put("publishedForms", jpa.scalar(TicketQueryText.Q_81, Long.class));
    return result;
  }

  private Map<String,Object> dashboardConfigWarnings(long actor) {
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("unresolvedTickets", jpa.rowsLimited(
        TicketQueryText.Q_55
            + TicketQueryText.Q_82
            + TicketQueryText.Q_83
            + TicketQueryText.Q_84
            + TicketQueryText.Q_85,
        100,
        actor));
    result.put("workflowsMissingRule", jpa.rows(
        TicketQueryText.Q_86
            + TicketQueryText.Q_87
            + " and s.assignmentType in ('ROLE','DEPARTMENT_HEAD','DIRECT_MANAGER','SUBMITTER_DEPT_HEAD')"
            + TicketQueryText.Q_88));
    Map<String,Object> quota = ticketQuota(); Object limit = quota.get("limit"); long used = ((Number)quota.get("used")).longValue();
    List<Map<String,Object>> exceeded = limit instanceof Number n && used > n.longValue()
        ? List.of(Map.<String,Object>of("key","maxTicketsPerMonth","used",used,"limit",n.longValue()))
        : List.of();
    result.put("quotaExceeded", exceeded);
    result.put("setup", List.of(
        Map.of("key","levels","done",jpa.count(TicketQueryText.Q_89) > 1),
        Map.of("key","departments","done",jpa.count(TicketQueryText.Q_80) > 1),
        Map.of("key","positions","done",jpa.count(TicketQueryText.Q_90) > 0),
        Map.of("key","forms","done",jpa.count(TicketQueryText.Q_81) > 0),
        Map.of("key","workflows","done",jpa.count(TicketQueryText.Q_91) > 0),
        Map.of("key","users","done",jpa.count(TicketQueryText.Q_79) > 1)));
    return result;
  }

  private boolean reportModuleEnabled() {
    return tenantPlans.findByTenantCode(com.doan.sflow.tenancy.TenantContext.current()).isReportEnabled();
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
    List<Map<String, Object>> rows = reportRows(actor, filters, all);
    Map<String, Object> byStatus = new LinkedHashMap<>();
    for (String s : List.of("PENDING", "REVISION_REQUESTED", "APPROVED", "REJECTED", "CANCELLED", "RECALLED")) byStatus.put(s, 0L);
    Map<Long, Map<String, Object>> deptGroups = new LinkedHashMap<>();
    Map<Long, Map<String, Object>> categoryGroups = new LinkedHashMap<>();
    Map<String, Map<String, Object>> formGroups = new LinkedHashMap<>();
    for (Map<String, Object> row : rows) {
      String status = Objects.toString(row.get("status"), "");
      if (byStatus.containsKey(status)) byStatus.put(status, ((Number) byStatus.get(status)).longValue() + 1);
      accumulateGroup(deptGroups, row.get("departmentId"), "name", row.get("departmentName"));
      accumulateGroup(categoryGroups, row.get("categoryId"), "name", row.get("categoryName"));
      String formKey = String.valueOf(row.get("formId")) + "|" + String.valueOf(row.get("formCode"));
      Map<String, Object> form = formGroups.computeIfAbsent(formKey, k -> {
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("formCode", row.get("formCode"));
        g.put("formName", row.get("formName"));
        g.put("formId", row.get("formId"));
        g.put("categoryName", row.get("categoryName"));
        g.put("total", 0L); g.put("approved", 0L); g.put("running", 0L); g.put("rejected", 0L);
        g.put("hourSum", 0.0); g.put("hourCount", 0L);
        return g;
      });
      putCount(form, "total", 1);
      if ("APPROVED".equals(status)) putCount(form, "approved", 1);
      if (Set.of("PENDING", "REVISION_REQUESTED").contains(status)) putCount(form, "running", 1);
      if ("REJECTED".equals(status)) putCount(form, "rejected", 1);
      if (row.get("submittedAt") instanceof OffsetDateTime submitted
          && row.get("completedAt") instanceof OffsetDateTime completed) {
        form.put("hourSum", ((Number) form.get("hourSum")).doubleValue()
            + java.time.Duration.between(submitted, completed).toMinutes() / 60.0);
        putCount(form, "hourCount", 1);
      }
    }
    List<Map<String, Object>> byDepartment = finishGroups(deptGroups, "id", "name");
    List<Map<String, Object>> byCategory = finishGroups(categoryGroups, "id", "name");
    List<Map<String, Object>> byForm = new ArrayList<>();
    for (Map<String, Object> form : formGroups.values()) {
      long rejected = ((Number) form.get("rejected")).longValue();
      long decided = rejected + ((Number) form.get("approved")).longValue();
      long total = ((Number) form.get("total")).longValue();
      long hourCount = ((Number) form.get("hourCount")).longValue();
      form.put("rejectRate", decided == 0 ? null : round1(100.0 * rejected / decided));
      form.put("avgHours", hourCount == 0 ? null : round1(((Number) form.get("hourSum")).doubleValue() / hourCount));
      form.remove("hourSum");
      form.remove("hourCount");
      byForm.add(form);
    }
    byForm.sort((l, r) -> {
      int c = Long.compare(((Number) r.get("total")).longValue(), ((Number) l.get("total")).longValue());
      return c != 0 ? c : Objects.toString(l.get("formName"), "").compareTo(Objects.toString(r.get("formName"), ""));
    });
    List<Map<String,Object>> categories = jpa.rows(
        TicketQueryText.Q_92);
    List<Map<String,Object>> forms = jpa.rows(
        TicketQueryText.Q_93
            + TicketQueryText.Q_94);
    return Map.of("scope", all ? "ALL" : "DEPARTMENT", "total", (long) rows.size(),
        "byStatus", byStatus, "byDepartment", byDepartment, "byCategory", byCategory,
        "byForm", byForm, "options", Map.of("categories", categories, "forms", forms));
  }

  private List<Map<String, Object>> reportRows(long actor, Map<String, String> filters, boolean all) {
    Set<Long> managed = departmentTree(jpa.list(TicketQueryText.Q_23, Long.class, actor));
    if (!all && managed.isEmpty()) return List.of();
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_95;
    if (!all) {
      if (managed.isEmpty()) return List.of();
      where += " and u.department.id in " + a.p(managed);
    }
    String departmentIds = filters.get("departmentId");
    if (departmentIds != null && !departmentIds.isBlank()) {
      Set<Long> scope = departmentTree(parseIds(departmentIds));
      if (scope.isEmpty()) return List.of();
      where += " and u.department.id in " + a.p(scope);
    }
    if (filters.get("status") != null && !filters.get("status").isBlank())
      where += " and t.status in " + a.p(statusList(filters.get("status")));
    if (filters.get("from") != null)
      where += " and t.submittedAt>=" + a.p(vnStart(LocalDate.parse(filters.get("from"))));
    if (filters.get("to") != null)
      where += " and t.submittedAt<" + a.p(vnEndExclusive(LocalDate.parse(filters.get("to"))));
    if (filters.get("categoryId") != null && !filters.get("categoryId").isBlank())
      where += " and f.category.id in " + a.p(parseIds(filters.get("categoryId")));
    if (filters.get("formCode") != null && !filters.get("formCode").isBlank())
      where += " and f.formCode in " + a.p(Arrays.asList(filters.get("formCode").split(",")));
    return jpa.rows(
        TicketQueryText.Q_96
            + "t.submittedAt as submittedAt,t.completedAt as completedAt,"
            + "d.id as departmentId,d.name as departmentName,u.fullName as submitterName,"
            + "f.id as formId,f.formCode as formCode,"
            + "f.name as formName,c.id as categoryId,c.name as categoryName)"
            + TicketQueryText.Q_97
            + TicketQueryText.Q_98
            + TicketQueryText.Q_99
            + TicketQueryText.Q_100 + where
            + TicketQueryText.Q_101,
        a.values());
  }

  private void accumulateGroup(Map<Long, Map<String, Object>> groups, Object id, String nameKey, Object name) {
    if (!(id instanceof Number n)) return;
    Map<String, Object> group = groups.computeIfAbsent(n.longValue(), k -> {
      Map<String, Object> value = new LinkedHashMap<>();
      value.put("id", n.longValue());
      value.put(nameKey, name);
      value.put("count", 0L);
      return value;
    });
    putCount(group, "count", 1);
  }

  private void putCount(Map<String, Object> row, String key, long delta) {
    row.put(key, ((Number) row.get(key)).longValue() + delta);
  }

  private List<Map<String, Object>> finishGroups(Map<Long, Map<String, Object>> groups, String idKey, String nameKey) {
    List<Map<String, Object>> result = new ArrayList<>(groups.values());
    result.sort((l, r) -> {
      int c = Long.compare(((Number) r.get("count")).longValue(), ((Number) l.get("count")).longValue());
      return c != 0 ? c : Objects.toString(l.get(nameKey), "").compareTo(Objects.toString(r.get(nameKey), ""));
    });
    return result;
  }

  private static Double round1(double value) {
    return Math.round(value * 10.0) / 10.0;
  }

  public byte[] exportTicketReport(long actor, Map<String, String> filters) {
    Map<String, Object> report = reportTickets(actor, filters, false);
    List<Map<String, Object>> rows = reportRows(actor, filters, hasPermission(actor, "TICKET_VIEW_ALL"));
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
    List<Long> parsed = parseIds(ids);
    if (parsed.isEmpty()) return;
    if (all) return;
    Set<Long> managed = departmentTree(jpa.list(TicketQueryText.Q_23, Long.class, actor));
    if (!managed.containsAll(parsed)) throw error("MSG-30", "Không được xem một hoặc nhiều đơn vị đã chọn", HttpStatus.FORBIDDEN);
  }

  private void requireReportScope(long actor, boolean requireView) {
    if (requireView && !hasPermission(actor, "REPORT_VIEW"))
      throw error("MSG-30", "Thiếu quyền REPORT_VIEW", HttpStatus.FORBIDDEN);
    if (!hasPermission(actor, "REPORT_EXPORT") && !requireView)
      throw error("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    if (!hasPermission(actor, "TICKET_VIEW_ALL") && !hasPermission(actor, "TICKET_VIEW_DEPT"))
      throw error("MSG-30", "Cần quyền xem toàn bộ đơn hoặc đơn vị", HttpStatus.FORBIDDEN);
  }

  public List<Map<String, Object>> formCatalog(long actor, String query, Long categoryId) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String like = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
    String hql =
        TicketQueryText.Q_102
            + "f.category.id as categoryId,fc.name as categoryName,f.currentVersion as version,"
            + TicketQueryText.Q_103
            + TicketQueryText.Q_104
            + TicketQueryText.Q_105
            + " when 'CHECKBOX' then 0.2 when 'FILE' then 1.0 else 0 end),0)"
            + TicketQueryText.Q_106
            + TicketQueryText.Q_107
            + a.p(actor) + " and t.status<>'DRAFT') as myTicketCount)"
            + TicketQueryText.Q_108
            + TicketQueryText.Q_109
            + TicketQueryText.Q_110;
    if (like != null) {
      hql += " and (lower(f.name) like " + a.p(like) + " or lower(f.description) like " + a.p(like) + ")";
    }
    if (categoryId != null) hql += " and f.category.id=" + a.p(categoryId);
    hql += TicketQueryText.Q_111;
    List<Map<String, Object>> forms = jpa.rows(hql, a.values());
    for (Map<String, Object> form : forms) {
      Object estimate = form.get("estimatedMinutes");
      int minutes = estimate instanceof Number n ? (int) Math.ceil(n.doubleValue()) : 0;
      form.put("estimatedMinutes", Math.max(1, minutes));
    }
    Map<Object, Map<String, Object>> groups = new LinkedHashMap<>();
    for (Map<String, Object> form : forms) {
      Object id = form.remove("categoryId"), name = form.remove("categoryName");
      Map<String, Object> category = null;
      if (id != null) {
        category = new LinkedHashMap<>();
        category.put("id", id);
        category.put("categoryName", name);
        category.put("icon", null);
      }
      final Map<String, Object> categoryValue = category;
      String key = Objects.toString(id, "uncategorized");
      Map<String, Object> group = groups.computeIfAbsent(key, ignored -> {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("category", categoryValue);
        value.put("forms", new ArrayList<Map<String, Object>>());
        return value;
      });
      ((List<Map<String, Object>>) group.get("forms")).add(form);
    }
    return new ArrayList<>(groups.values());
  }

  public Map<String, Object> ticketQuota() {
    String tenantCode = com.doan.sflow.tenancy.TenantContext.current();
    // Gói và hạn mức lấy qua repository master; số vé dùng lấy trong DB tenant.
    TenantPlan plan = tenantPlans.findByTenantCode(tenantCode);
    long used = jpa.scalar(
        TicketQueryText.Q_112,
        Long.class,
        monthStartUtc());
    Map<String, Object> quota = new LinkedHashMap<>();
    quota.put("packageName", plan.getPackageName());
    quota.put("limit", plan.getMaxTicketsPerMonth());
    quota.put("used", used);
    quota.put("month", currentDate().format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM")));
    return quota;
  }

  public Map<String, Object> formCatalogDetail(long formId, long actor) {
    if (!hasPermission(actor, "TICKET_CREATE"))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    Map<String, Object> form =
        requireRow(
            jpa.firstRow(
                TicketQueryText.Q_113
                    + "f.description as description,f.currentVersion as version,"
                    + "f.category.id as categoryId,fc.name as categoryName)"
                    + TicketQueryText.Q_108
                    + TicketQueryText.Q_114
                    + TicketQueryText.Q_110,
                formId));
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put(
        "category",
        categoryId == null ? null : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("fields", frontendFormFields(formId));
    form.put("requester", requester(actor));
    return form;
  }

  private List<Map<String, Object>> frontendFormFields(long formId) {
    List<Map<String, Object>> fields = jpa.rows(
        TicketQueryText.Q_115
            + "f.fieldType as field_type,f.required as required,f.validationRules as validation_rules,"
            + TicketQueryText.Q_116,
        formId);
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
      if (rules instanceof Map<?, ?> values) values.forEach((key, value) -> {
        if (key != null && validation.containsKey(key.toString()) && !"isRequired".equals(key.toString()))
          validation.put(key.toString(), value);
      });
      result.put("validation", validation);
      field.clear();
      field.putAll(result);
    }
    return fields;
  }

  private Map<String, Object> requester(long actor) {
    return requireRow(
        jpa.firstRow(
            TicketQueryText.Q_45
                + TicketQueryText.Q_117
                + TicketQueryText.Q_118
                + TicketQueryText.Q_119,
            actor));
  }

  private Map<String, Object> requireRow(Map<String, Object> row) {
    // Repository proxy của Spring Data đổi null thành Map rỗng, nên phải kiểm tra cả hai.
    // Trả MSG-32/404 thay vì 200 với object thiếu khoá (RAG không parse được FormStructure).
    if (row == null || row.isEmpty())
      throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return row;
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
        jpa.rows(
            TicketQueryText.Q_2
                + "s.assignmentType as assignment_type,s.assignmentValue as assignment_value,"
                + TicketQueryText.Q_120
                + TicketQueryText.Q_31,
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
    Long acted = jpa.scalar(
        TicketQueryText.Q_121,
        Long.class, id);
    if (acted != null && acted > 0)
      throw error(
          "MSG-101",
          "Đơn đã có bước được xử lý; hãy gửi đề nghị huỷ",
          HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep step : currentSteps(id)) jpa.delete(step);
    jpa.flush();
    Ticket ticket = jpa.find(Ticket.class, id);
    ticket.setStatus("RECALLED");
    ticket.setCompletedAt(OffsetDateTime.now());
    ticket.setUpdatedAt(OffsetDateTime.now());
    logEvent(id, null, null, "RECALL", actor, null, null, "RECALLED", null, "PENDING", null);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> cancelRevision(long id, long actor) {
    Map<String, Object> t = owned(id, actor);
    if (!"REVISION_REQUESTED".equals(t.get("status")))
      throw error("MSG-104", "Đơn không còn ở trạng thái yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    jpa.execute(TicketQueryText.Q_122, id);
    Ticket ticket = jpa.find(Ticket.class, id);
    ticket.setStatus("CANCELLED");
    ticket.setUpdatedAt(OffsetDateTime.now());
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
    List<TicketStep> current = pendingSteps(id, true);
    if (current.isEmpty())
      throw error("MSG-104", "Không tìm thấy bước yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    Ticket ticket = jpa.find(Ticket.class, id);
    ticket.setData(json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", t.get("data"))));
    ticket.setStatus("PENDING");
    ticket.setSubmissionRound(ticket.getSubmissionRound() + 1);
    ticket.setCurrentVersion(ticket.getCurrentVersion() + 1);
    ticket.setUpdatedAt(OffsetDateTime.now());
    TicketStep step = current.getFirst();
    Long assignee = step.getAssigneeUserId();
    step.setActionAt(null);
    step.setComment(null);
    if (step.getStartedAt() == null) step.setStartedAt(OffsetDateTime.now());
    if (assignee != null)
      notifyUser(assignee, "TICKET_ASSIGNED", "đã được gửi lại sau hiệu chỉnh", id);
    logEvent(id, step.getId(), null, "RESUBMIT", actor, null, assignee, "PENDING", null, "REVISION_REQUESTED", null);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> action(long id, long actor, String action, String comment) {
    Ticket ticket = jpa.findLocked(Ticket.class, id);
    if (ticket == null) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    if (!"PENDING".equals(ticket.getStatus()))
      throw error("MSG-34", "Đơn không ở trạng thái chờ xử lý", HttpStatus.CONFLICT);
    List<TicketStep> current = pendingSteps(id, true);
    if (current.isEmpty()) throw error("MSG-34", "Không còn bước đang chờ", HttpStatus.CONFLICT);
    TicketStep step = current.getFirst();
    Long assigned = step.getAssigneeUserId();
    if (assigned == null || assigned != actor)
      throw error(
          "MSG-30",
          "Bạn không được giao bước này; hãy nhận việc trong hàng đợi trước",
          HttpStatus.FORBIDDEN);
    WorkflowStep definition =
        step.getWorkflowStepId() == null ? null : jpa.find(WorkflowStep.class, step.getWorkflowStepId());
    String stepType = definition == null ? null : definition.getStepType();
    String requiredPermission = isTaskStep(stepType) ? "TICKET_PROCESS" : "TICKET_APPROVE";
    if (!hasPermission(actor, requiredPermission))
      throw error("MSG-30", "Thiếu quyền " + requiredPermission, HttpStatus.FORBIDDEN);
    long stepId = step.getId();
    String stepName = Objects.toString(step.getStepName(), "Bước xử lý");
    OffsetDateTime now = OffsetDateTime.now();
    // BE-90: endpoint duyệt truyền "APPROVED", service/test cũ truyền "APPROVE".
    String normalizedAction = "APPROVE".equals(action) ? "APPROVED" : action;
    String ticketStatus;
    boolean revision = "REVISION_REQUESTED".equals(normalizedAction);
    int revisions = ticket.getRevisionCount();
    Long nextAssignee = null;
    if (revision && revisions >= 3) {
      ticketStatus = "REJECTED";
      completeStep(step, comment, now);
      skipOtherPending(id, stepId);
    } else if (revision) {
      Integer round = jpa.scalar(
          TicketQueryText.Q_123, Integer.class, id);
      Map<String, Object> previous =
          jpa.firstRow(
              TicketQueryText.Q_124,
              id);
      if (previous != null && round != null) {
        TicketSubmissionHistory.TicketSubmissionHistoryId key =
            new TicketSubmissionHistory.TicketSubmissionHistoryId(id, round.intValue());
        if (jpa.find(TicketSubmissionHistory.class, key) == null) {
          jpa.saveAndFlush(
              TicketSubmissionHistory.builder()
                  .id(key)
                  .submittedValues(Objects.toString(previous.get("data"), "{}"))
                  .createdAt(now)
                  .build());
        }
      }
      ticketStatus = "REVISION_REQUESTED";
      step.setComment(comment);
      step.setActionAt(now);
    } else if ("REJECTED".equals(normalizedAction)) {
      ticketStatus = "REJECTED";
      completeStep(step, comment, now);
      skipOtherPending(id, stepId);
    } else {
      completeStep(step, comment, now);
      List<TicketStep> next = jpa.list(
          TicketQueryText.Q_125
              + TicketQueryText.Q_126,
          TicketStep.class, id);
      if (next.isEmpty()) {
        ticketStatus = "APPROVED";
      } else {
        ticketStatus = "PENDING";
        TicketStep following = next.getFirst();
        // BE-74: bước sau chỉ được giải người khi nó trở thành bước hiện tại.
        activateNextStep(following, ticket.getSubmitterId(), id, now);
        nextAssignee = following.getAssigneeUserId();
      }
    }
    if (revision && revisions < 3) {
      ticket.setStatus(ticketStatus);
      ticket.setCompletedAt(null);
      ticket.setRevisionCount(ticket.getRevisionCount() + 1);
    } else {
      ticket.setStatus(ticketStatus);
      ticket.setCompletedAt(Set.of("APPROVED", "REJECTED", "CANCELLED").contains(ticketStatus) ? now : null);
    }
    ticket.setUpdatedAt(now);
    String logAction =
        switch (normalizedAction) {
          case "APPROVED" -> "APPROVE";
          case "REJECTED" -> "REJECT";
          case "REVISION_REQUESTED" -> "REQUEST_REVISION";
          default -> normalizedAction;
        };
    logEvent(id, stepId, stepName, logAction, actor, null, nextAssignee, ticketStatus, comment, "PENDING", stepName);
    long submitter = ticket.getSubmitterId();
    if (!"PENDING".equals(ticketStatus)) {
      String notificationType =
          "REVISION_REQUESTED".equals(ticketStatus) ? "TICKET_REVISION" : "TICKET_" + ticketStatus;
      notifyUser(submitter, notificationType, null, id);
    } else if (nextAssignee != null) {
      notifyUser(nextAssignee, "TICKET_ASSIGNED", "có bước tiếp theo chờ bạn xử lý", id);
    }
    return detail(id, actor, false);
  }

  /** Mở bước kế tiếp: giải người ở thời điểm tới lượt, áp uỷ quyền đang hiệu lực và tính SLA. */
  private void activateNextStep(
      TicketStep step, long submitter, long ticketId, OffsetDateTime now) {
    step.setStatus("PENDING");
    step.setStartedAt(now);
    Long workflowStepId = step.getWorkflowStepId();
    if (workflowStepId == null) {
      return;
    }
    WorkflowStep definition = jpa.find(WorkflowStep.class, workflowStepId);
    if (definition == null) {
      return;
    }
    String strategy = Objects.toString(definition.getAssignmentStrategy(), "");
    if (step.getAssigneeUserId() == null && !Set.of("QUEUE", "MANUAL").contains(strategy)) {
      Long assignee =
          resolveAssignee(
              workflowDefinitionMap(definition), submitter, ticketId, strategy);
      String createdFrom = "RULE";
      // BE-99: vẫn dùng quản trị doanh nghiệp làm phương án cuối khi không có ứng viên hợp lệ.
      if (assignee == null) {
        Long admin = jpa.scalar(TicketQueryText.Q_229, Long.class);
        if (admin != null && admin != submitter) {
          assignee = admin;
          createdFrom = "ADMIN_FALLBACK";
        }
      }
      if (assignee != null) {
        Long delegate = activeDelegate(assignee);
        step.setAssigneeUserId(delegate == null ? assignee : delegate);
        // BE-75: delegatedFrom là assignee gốc, không phải người nhận uỷ quyền.
        step.setDelegatedFromUserId(delegate == null ? null : assignee);
        step.setCreatedFrom(createdFrom);
      }
    }
    Integer sla = definition.getSlaHours();
    // BE-124: bước hàng đợi chung / chờ giao tay cũng có hạn; nhận / trả việc không đổi hạn.
    step.setDueDate(sla == null ? null : now.plusHours(sla));
  }

  private void completeStep(TicketStep step, String comment, OffsetDateTime now) {
    step.setStatus("COMPLETED");
    step.setComment(comment);
    step.setActionAt(now);
    step.setCompletedAt(now);
  }

  private void skipOtherPending(long ticketId, long stepId) {
    jpa.execute(
        TicketQueryText.Q_127
            + " and s.status in ('PENDING','WAITING') and s.id<>?2",
        ticketId,
        stepId);
  }

  public List<Map<String, Object>> timeline(long id, long actor) {
    Map<String, Object> ticket = detail(id, actor, false);
    List<Map<String, Object>> rows =
        jpa.rows(
            TicketQueryText.Q_128
                + "u.avatarUrl as actor_avatar,l.stepId as step_id,l.stepCode as step_code,"
                + "l.comment as comment,l.createdAt as created_at,s.delegatedFromUserId as delegated_from_user_id,"
                + "d.fullName as delegate_name,d.avatarUrl as delegate_avatar,"
                + "l.targetId as target_id,target.fullName as target_name,target.avatarUrl as target_avatar)"
                + TicketQueryText.Q_129
                + TicketQueryText.Q_130
                + TicketQueryText.Q_131
                + TicketQueryText.Q_132
                + TicketQueryText.Q_133,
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
    Ticket ticketEntity = jpa.find(Ticket.class, id);
    if (ticketEntity != null && ticketEntity.getSubmittedAt() != null) {
      User creator = jpa.find(User.class, ticketEntity.getSubmitterId());
      if (creator == null) throw new EmptyResultDataAccessException(1);
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", 1);
      item.put("action", "SUBMIT");
      item.put("actor", person(creator == null ? null : creator.getId(),
          creator == null ? null : creator.getFullName(), creator == null ? null : creator.getAvatarUrl()));
      item.put("onBehalfOf", null);
      item.put("target", null);
      item.put("comment", null);
      item.put("actionDate", ticketEntity.getSubmittedAt());
      item.put("ticketStepId", null);
      item.put("stepName", null);
      item.put("submissionRound", round);
      result.add(item);
    }
    List<Map<String, Object>> steps =
        jpa.rows(
            TicketQueryText.Q_134
                + "s.actionAt as action_at,s.status as status,s.assigneeUserId as assignee_user_id,"
                + "s.delegatedFromUserId as delegated_from_user_id,"
                + "u.fullName as actor_name,u.avatarUrl as actor_avatar,"
                + "d.fullName as delegate_name,d.avatarUrl as delegate_avatar)"
                + TicketQueryText.Q_135
                + TicketQueryText.Q_131
                + TicketQueryText.Q_136,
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
    Ticket ticket = jpa.find(Ticket.class, id);
    if (ticket == null || ticket.getSubmitterId() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return ticketRow(ticket, false);
  }

  private Map<String, Object> ticketRow(Ticket ticket, boolean full) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", ticket.getId());
    row.put("ticket_code", ticket.getTicketCode());
    row.put("form_id", ticket.getFormId());
    row.put("form_version_id", ticket.getFormVersionId());
    row.put("submitter_id", ticket.getSubmitterId());
    row.put("status", ticket.getStatus());
    row.put("data", ticket.getData());
    row.put("current_version", ticket.getCurrentVersion());
    row.put("priority", ticket.getPriority());
    if (full) {
      row.put("submitted_at", ticket.getSubmittedAt());
      row.put("completed_at", ticket.getCompletedAt());
      row.put("created_at", ticket.getCreatedAt());
      row.put("updated_at", ticket.getUpdatedAt());
      row.put("revision_count", ticket.getRevisionCount());
      row.put("submission_round", ticket.getSubmissionRound());
    }
    return row;
  }

  private Long firstWorkflow(long form) {
    // BE-73: form_templates.workflow_id là liên kết authoritative.
    return jpa.scalar(
        TicketQueryText.Q_137
            + TicketQueryText.Q_138,
        Long.class,
        form);
  }

  private int currentPublishedVersion(long form) {
    Integer version = jpa.scalar(
        TicketQueryText.Q_139,
        Integer.class,
        form);
    return version == null ? 0 : version;
  }

  /**
   * BE-74: giải nhóm ứng viên rồi loại người gửi, người bị khoá và người đã xử lý đơn. Chỉ được
   * gọi khi bước thực sự tới lượt; bước chưa tới lượt giữ `WAITING` và chưa có người giữ.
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
          jpa.scalar(
              TicketQueryText.Q_140
                  + TicketQueryText.Q_141
                  + TicketQueryText.Q_142,
              Boolean.class,
              ticketId,
              OffsetDateTime.now(),
              candidate);
      if (Boolean.TRUE.equals(ok)) eligible.add(candidate);
    }
    if (eligible.isEmpty()) {
      Object fallback = step.get("fallback_user_id");
      return fallback instanceof Number n && n.longValue() != submitter ? n.longValue() : null;
    }
    if ("ROUND_ROBIN".equals(strategy)) {
      Object cursor = step.get("id");
      if (cursor instanceof Number stepId) {
        WorkflowStep definition = jpa.findLocked(WorkflowStep.class, stepId.longValue());
        Long last = definition == null ? null : definition.getLastAssignedUser() == null
            ? null : definition.getLastAssignedUser().getId();
        int index = last == null ? 0 : Math.max(0, eligible.indexOf(last) + 1);
        Long chosen = eligible.get(index % eligible.size());
        if (definition != null) definition.setLastAssignedUser(jpa.find(User.class, chosen));
        return chosen;
      }
    }
    if ("LOAD_BALANCING".equals(strategy)) {
      Long chosen = null;
      int fewest = Integer.MAX_VALUE;
      for (Long candidate : eligible) {
        Long open = jpa.scalar(
            TicketQueryText.Q_143,
            Long.class,
            candidate);
        if (open != null && open < fewest) {
          fewest = open.intValue();
          chosen = candidate;
        }
      }
      return chosen == null ? eligible.getFirst() : chosen;
    }
    return eligible.getFirst();
  }

  private Map<String, Object> workflowDefinitionMap(WorkflowStep s) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", s.getId());
    row.put("assignment_type", s.getAssignmentType());
    row.put("assignment_value", s.getAssignmentValue());
    row.put("assignment_strategy", s.getAssignmentStrategy());
    row.put("fallback_user_id", s.getFallbackUser() == null ? null : s.getFallbackUser().getId());
    return row;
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
    switch (type) {
      case "USER" -> {
        Object id = data.get("userId");
        if (id == null && value instanceof Number n) id = n;
        return id instanceof Number n ? List.of(n.longValue()) : List.of();
      }
      case "ROLE" -> {
        Object arg = data.get("roleId");
        if (!(arg instanceof Number n)) return List.of();
        return new ArrayList<>(usersWithRole(n.longValue()));
      }
      case "DEPARTMENT_POOL" -> {
        Object arg = data.get("departmentId");
        return arg instanceof Number n
            ? jpa.list(TicketQueryText.Q_144, Long.class, n.longValue())
            : List.of();
      }
      case "RANK_THRESHOLD" -> {
        Object arg = data.get("rankLevel");
        return arg instanceof Number n
            ? jpa.list(TicketQueryText.Q_145,
                Long.class, n.intValue())
            : List.of();
      }
      case "DIRECT_MANAGER" -> {
        List<Long> ids = jpa.list(
            TicketQueryText.Q_146,
            Long.class, submitter);
        return ids;
      }
      case "DEPARTMENT_HEAD", "SUBMITTER_DEPT_HEAD" -> {
        Long dept = jpa.scalar(
            TicketQueryText.Q_147,
            Long.class, submitter);
        if (dept == null) return List.of();
        for (int i = 0; i < 5 && dept > 0; i++) {
          Map<String, Object> manager = jpa.firstRow(
              TicketQueryText.Q_148,
              dept);
          if (manager == null) return List.of();
          if (manager.get("manager") instanceof Number n) return List.of(n.longValue());
          dept = manager.get("parent") instanceof Number n ? n.longValue() : 0L;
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
      if (!(role instanceof Number n)) return null;
      List<Long> users = jpa.list(
          TicketQueryText.Q_149
              + TicketQueryText.Q_150
              + TicketQueryText.Q_151,
          Long.class,
          n.longValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("DEPARTMENT_POOL".equals(type)) {
      Object department = data.get("departmentId");
      if (!(department instanceof Number n)) return null;
      List<Long> users = jpa.list(
          TicketQueryText.Q_152,
          Long.class, n.longValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("RANK_THRESHOLD".equals(type)) {
      Object rank = data.get("rankLevel");
      if (!(rank instanceof Number n)) return null;
      List<Long> users = jpa.list(
          TicketQueryText.Q_153
              + TicketQueryText.Q_154,
          Long.class, n.intValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("DIRECT_MANAGER".equals(type)) {
      List<Long> ids = jpa.list(
          TicketQueryText.Q_146,
          Long.class, submitter);
      return ids.isEmpty() ? null : ids.getFirst();
    }
    if ("DEPARTMENT_HEAD".equals(type) || "SUBMITTER_DEPT_HEAD".equals(type)) {
      Long dept = jpa.scalar(
          TicketQueryText.Q_147,
          Long.class, submitter);
      if (dept == null) return null;
      for (int i = 0; i < 5 && dept > 0; i++) {
        Map<String, Object> m = jpa.firstRow(
            TicketQueryText.Q_155,
            dept);
        if (m == null) return null;
        if (m.get("manager") instanceof Number n) return n.longValue();
        dept = m.get("parent") instanceof Number n ? n.longValue() : 0L;
      }
      return null;
    }
    return null;
  }

  public Map<String, Object> detail(long id, long actor, boolean enforceOwner) {
    Ticket ticket = jpa.find(Ticket.class, id);
    if (ticket == null) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> row = ticketRow(ticket, true);
    if (enforceOwner && ticket.getSubmitterId() != actor)
      throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> t = new LinkedHashMap<>();
    t.put("id", ticket.getId());
    t.put("ticketCode", ticket.getTicketCode());
    t.put("formId", ticket.getFormId());
    t.put("formVersionId", ticket.getFormVersionId());
    t.put("submitterId", ticket.getSubmitterId());
    t.put("status", ticket.getStatus());
    t.put("version", ticket.getCurrentVersion());
    t.put("revisionCount", ticket.getRevisionCount());
    t.put("submissionRound", ticket.getSubmissionRound());
    t.put("createdAt", ticket.getCreatedAt());
    t.put("updatedAt", ticket.getUpdatedAt());
    t.put("submittedAt", ticket.getSubmittedAt());
    t.put("completedAt", ticket.getCompletedAt());
    t.put("steps", frontendSteps(id));
    t.put("attachments", frontendAttachments(id));
    addFrontendDetail(t, row, actor);
    return t;
  }

  List<Map<String, Object>> frontendSteps(long ticketId) {
    List<Map<String, Object>> rows = jpa.rows(
        TicketQueryText.Q_156
            + "s.assigneeUserId as assignee_user_id,s.delegatedFromUserId as delegated_from_user_id,"
            + "s.status as status,s.comment as comment,s.actionAt as action_at,s.startedAt as started_at,"
            + "s.completedAt as completed_at,s.dueDate as due_date,s.stepName as step_name,"
            + "s.stepType as step_type,s.assignedByRule as assigned_by_rule,"
            + "s.createdFrom as created_from,s.stepOrder as step_order,"
            + "u.fullName as assignee_name,u.avatarUrl as assignee_avatar,"
            + "d.fullName as delegated_name,d.avatarUrl as delegated_avatar)"
            + TicketQueryText.Q_135
            + TicketQueryText.Q_131
            + TicketQueryText.Q_157,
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
    return jpa.rows(
        TicketQueryText.Q_158
            + "a.fieldKey as fieldKey,a.uploadedAt as uploadedAt,a.uploadedBy as userId,"
            + TicketQueryText.Q_159
            + TicketQueryText.Q_160,
        ticketId).stream().map(row -> {
          Map<String, Object> attachment = new LinkedHashMap<>(row);
          attachment.put("uploadedBy", person(row.remove("userId"), row.remove("fullName"), row.remove("avatarUrl")));
          return attachment;
        }).toList();
  }

  private void addFrontendDetail(Map<String, Object> t, Map<String, Object> row, long actor) {
    long formId = ((Number) row.get("form_id")).longValue();
    long userId = ((Number) row.get("submitter_id")).longValue();
    Map<String, Object> form = new LinkedHashMap<>(requireRow(jpa.firstRow(
        TicketQueryText.Q_113
            + "t.formVersionId as version,f.category.id as categoryId,fc.name as categoryName)"
            + TicketQueryText.Q_161
            + TicketQueryText.Q_162,
        formId, row.get("id"))));
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put("category", categoryId == null ? null : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("archiveReason", null);
    t.put("form", form);
    t.put("creator", requester(userId));
    t.put("priority", priority(row.get("priority")));
    t.put("values", decodeJson(row.get("data")));
    Long round = ((Number) row.get("submission_round")).longValue();
    // BE-123: đơn mới nộp một vòng không có dữ liệu vòng trước — trả null (không phải {}),
    // để giao diện không đánh dấu "Đã đổi" cho mọi ô.
    if (round <= 1) {
      t.put("previousValues", null);
    } else {
      String previous = jpa.scalar(
          TicketQueryText.Q_163
              + TicketQueryText.Q_164,
          String.class,
          row.get("id"),
          Math.max(0, round.intValue() - 1));
      t.put("previousValues", decodeJson(previous));
    }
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
    result.put("id", id);
    result.put("fullName", name);
    result.put("avatarUrl", avatar);
    return result;
  }

  private Object decodeJson(Object raw) {
    if (raw == null) return Map.of();
    if (raw instanceof Map<?, ?> || raw instanceof List<?>) return raw;
    // BE-88: jsonb columns may arrive as PGobject; toString() is usually the JSON value,
    // but handle getValue() explicitly to avoid silent parse failures that drop field rules.
    if (raw.getClass().getName().equals("org.postgresql.util.PGobject")) {
      try {
        Object value = raw.getClass().getMethod("getValue").invoke(raw);
        raw = value == null ? "" : value;
      } catch (Exception ignored) {
        // fall through to toString()
      }
    }
    String text = raw instanceof String s ? s : raw.toString();
    try { return mapper.readValue(text, Object.class); }
    catch (Exception ignored) { return Map.of(); }
  }

  private long configuredMaxSizeMb(Object raw) {
    if (raw instanceof Number n) return n.longValue() * 1024 * 1024;
    if (raw instanceof String s) {
      try {
        long mb = Long.parseLong(s.trim());
        return mb > 0 ? mb * 1024 * 1024 : 0;
      } catch (NumberFormatException ignored) {
      }
    }
    return 0;
  }

  private Set<String> configuredExtensions(Object raw) {
    Set<String> result = new HashSet<>();
    if (raw instanceof List<?> list) {
      list.forEach(x -> addExtension(result, Objects.toString(x, "")));
    } else if (raw instanceof String s) {
      for (String part : s.split(",")) addExtension(result, part);
    }
    return result;
  }

  private void addExtension(Set<String> target, String raw) {
    String value = raw.trim().replaceFirst("^\\.", "").toLowerCase(Locale.ROOT);
    if (!value.isEmpty()) target.add(value);
  }

  /** workflow-service lưu bước "thực hiện" là INFO, còn luồng đơn chuẩn hoá thành TASK. */
  private boolean isTaskStep(Object stepType) {
    return "TASK".equals(stepType) || "INFO".equals(stepType);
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
    boolean owner = ((Number) t.get("submitterId")).longValue() == actor;
    long ticketId = ((Number) t.get("id")).longValue();
    if ("PENDING".equals(status)) {
      // BE-107: khớp recall() — chỉ người gửi, và chỉ khi chưa bước nào được xử lý.
      if (owner && noStepActed(ticketId)) actions.add("RECALL");
      if (current != null) {
        Object assignee = current.get("assignee");
        boolean holder =
            assignee instanceof Map<?, ?> assigneeMap
                && assigneeMap.get("id") instanceof Number assignedTo
                && assignedTo.longValue() == actor;
        if (holder) {
          String permission =
              isTaskStep(current.get("stepType")) ? "TICKET_PROCESS" : "TICKET_APPROVE";
          if (hasPermission(actor, permission))
            actions.addAll(List.of("APPROVE", "REJECT", "REQUEST_REVISION"));
          if (hasPermission(actor, "TICKET_FORWARD")) actions.add("FORWARD");
          if (canRelease(current, actor)) actions.add("RELEASE");
        } else if (assignee == null && canClaim(current, actor)) {
          actions.add("CLAIM");
        }
        // BE-115: quyền ghi đè người xử lý không phụ thuộc vào việc người này đang giữ bước.
        if (hasPermission(actor, "TICKET_REASSIGN")) actions.add("REASSIGN");
      }
    }
    // BE-107: resubmit() chỉ chấp nhận người gửi và chỉ ở trạng thái yêu cầu hiệu chỉnh.
    if ("REVISION_REQUESTED".equals(status) && owner) actions.add("RESUBMIT");
    // attach() cho phép DRAFT/REVISION_REQUESTED/RECALLED và kiểm TICKET_CREATE.
    if (Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(status)
        && owner
        && hasPermission(actor, "TICKET_CREATE")) {
      actions.add("ADD_ATTACHMENT");
    }
    return actions.stream().distinct().toList();
  }

  private boolean noStepActed(long ticketId) {
    Long acted = jpa.scalar(TicketQueryText.Q_121, Long.class, ticketId);
    return acted == null || acted == 0;
  }

  private TicketStep stepOf(Map<String, Object> current) {
    Object id = current.get("id");
    return id instanceof Number n ? jpa.find(TicketStep.class, n.longValue()) : null;
  }

  private boolean canClaim(Map<String, Object> current, long actor) {
    if (!hasPermission(actor, "TICKET_PROCESS")) return false;
    TicketStep step = stepOf(current);
    if (step == null || step.getAssigneeUserId() != null || step.getWorkflowStepId() == null)
      return false;
    WorkflowStep definition = jpa.find(WorkflowStep.class, step.getWorkflowStepId());
    return definition != null
        && "QUEUE".equals(definition.getAssignmentStrategy())
        && eligibleQueueCandidate(definition, actor);
  }

  private boolean canRelease(Map<String, Object> current, long actor) {
    TicketStep step = stepOf(current);
    if (step == null || step.getWorkflowStepId() == null || step.getActionAt() != null)
      return false;
    WorkflowStep definition = jpa.find(WorkflowStep.class, step.getWorkflowStepId());
    return definition != null && "QUEUE".equals(definition.getAssignmentStrategy());
  }

  public Map<String, Object> get(long id, long actor) {
    Map<String, Object> t = detail(id, actor, false);
    boolean owner = ((Number) t.get("submitterId")).longValue() == actor;
    Long assigned = jpa.scalar(
        TicketQueryText.Q_165,
        Long.class, id, actor);
    // BE-119: người trong nhóm ứng viên của bước hàng đợi chưa bị giao việc vẫn phải mở
    // được đơn để quyết định nhận — cùng điều kiện với danh sách hàng đợi/allowedActions.
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) t.get("steps");
    Map<String, Object> current = steps == null ? null : steps.stream()
        .filter(step -> "IN_PROGRESS".equals(step.get("status")))
        .findFirst().orElse(null);
    boolean visible =
        owner && hasPermission(actor, "TICKET_VIEW_OWN")
            || assigned != null
                && assigned > 0
                && (hasPermission(actor, "TICKET_APPROVE")
                    || hasPermission(actor, "TICKET_PROCESS"))
            || hasPermission(actor, "TICKET_VIEW_ALL")
            || current != null && canClaim(current, actor);
    if (!visible && hasPermission(actor, "TICKET_VIEW_DEPT")) {
      Long dept = jpa.scalar(
          TicketQueryText.Q_166,
          Long.class, id);
      List<Long> managedRoots =
          jpa.list(TicketQueryText.Q_23, Long.class, actor);
      Set<Long> managed = managedRoots.isEmpty() ? Set.of() : departmentTree(managedRoots);
      visible = dept != null && managed.contains(dept);
    }
    if (!visible) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return t;
  }

  public PageResult<Map<String, Object>> notifications(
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
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_167 + a.p(actor);
    if (read != null) where += " and n.isRead=" + a.p(read);
    if (types != null && !types.isEmpty()) where += " and n.type in " + a.p(types);
    String select =
        TicketQueryText.Q_168
            + "case when n.referenceType='TICKET' then case when n.type='TICKET_REVISION'"
            + " then '/tickets/'||n.referenceId||'/revise' else '/tickets/'||n.referenceId end"
            + " else null end as link,n.isRead as isRead,n.createdAt as createdAt)"
            + TicketQueryText.Q_169 + where;
    List<Map<String, Object>> rows =
        pageRows(select + TicketQueryText.Q_170, a.values(), page, size);
    long total = jpa.count(TicketQueryText.Q_171 + where, a.values());
    return PageResult.of(
        rows,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort("createdAt,desc")
            .build());
  }

  public long unreadCount(long actor) {
    Long n = jpa.scalar(
        TicketQueryText.Q_172, Long.class, actor);
    return n == null ? 0 : n;
  }

  @Transactional
  public Map<String, Object> markNotificationRead(long id, long actor) {
    jpa.execute(
        TicketQueryText.Q_173, id, actor);
    Map<String, Object> row = jpa.firstRow(
        TicketQueryText.Q_168
            + "case when n.referenceType='TICKET' then '/tickets/'||n.referenceId else null end as link,"
            + TicketQueryText.Q_174
            + TicketQueryText.Q_175,
        id,
        actor);
    if (row == null) throw error("MSG-32", "Không tìm thấy thông báo", HttpStatus.NOT_FOUND);
    return row;
  }

  @Transactional
  public int markAllNotificationsRead(long actor) {
    return jpa.execute(
        TicketQueryText.Q_176, actor);
  }

  private PageResult<Map<String, Object>> pageQuery(int page, int size, String status, String q, String sort, Map<String,String> filters, Long actor) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    if (status != null) {
      for (String value : status.split(","))
        if (!TICKET_STATUSES.contains(value))
          throw error("MSG-58", "Trạng thái đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    TicketJpaSupport.HqlParams a = new TicketJpaSupport.HqlParams();
    String where = TicketQueryText.Q_24;
    if (actor != null) where += " and t.submitterId=" + a.p(actor);
    where += commonTicketFilters(a, status, q, filters, null);
    List<Map<String, Object>> data = ticketPageRows(where, a, orderClause(sort, "createdAt,desc", "t"), page, size);
    long total = jpa.count(TicketQueryText.Q_14 + where, a.values());
    data = frontendTicketRows(data);
    return pageResult(page, size, sort, "createdAt,desc", data, total);
  }

  private String commonTicketFilters(TicketJpaSupport.HqlParams a, String status, String q,
      Map<String, String> filters, Set<Long> forcedDepartments) {
    StringBuilder where = new StringBuilder();
    where.append(statusFilter(a, status));
    where.append(searchFilter(a, q, true));
    if (forcedDepartments != null) {
      if (forcedDepartments.isEmpty()) where.append(" and 1=0");
      else where.append(TicketQueryText.Q_25)
          .append(a.p(forcedDepartments)).append(")");
    }
    Map<String, String> f = filters == null ? Map.of() : filters;
    if (f.get("categoryId") != null && !f.get("categoryId").isBlank())
      where.append(TicketQueryText.Q_177)
          .append(a.p(parseIds(f.get("categoryId")))).append(")");
    if (f.get("formId") != null && !f.get("formId").isBlank())
      where.append(" and t.formId in ").append(a.p(parseIds(f.get("formId"))));
    if (f.get("submittedFrom") != null)
      where.append(" and t.submittedAt>=").append(a.p(vnStart(LocalDate.parse(f.get("submittedFrom")))));
    if (f.get("submittedTo") != null)
      where.append(" and t.submittedAt<").append(a.p(vnEndExclusive(LocalDate.parse(f.get("submittedTo")))));
    if ("true".equalsIgnoreCase(f.get("overdueOnly")))
      where.append(TicketQueryText.Q_178
          + " and ox.status='PENDING' and ox.dueDate<").append(a.p(OffsetDateTime.now()))
          .append(TicketQueryText.Q_179
          + " and os.status='PENDING'))");
    if (f.get("completedFrom") != null)
      where.append(" and t.completedAt>=").append(a.p(vnStart(LocalDate.parse(f.get("completedFrom")))));
    if (f.get("completedTo") != null)
      where.append(" and t.completedAt<").append(a.p(vnEndExclusive(LocalDate.parse(f.get("completedTo")))));
    if (f.get("departmentId") != null && !f.get("departmentId").isBlank()) {
      Set<Long> depts = departmentTree(parseIds(f.get("departmentId")));
      if (depts.isEmpty()) where.append(" and 1=0");
      else where.append(TicketQueryText.Q_25)
          .append(a.p(depts)).append(")");
    }
    return where.toString();
  }

  private String statusFilter(TicketJpaSupport.HqlParams a, String status) {
    if (status == null || status.isBlank()) return "";
    return " and t.status in " + a.p(statusList(status));
  }

  private String searchFilter(TicketJpaSupport.HqlParams a, String q, boolean includeData) {
    if (q == null || q.isBlank()) return "";
    String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
    // BE-108: Hibernate 7 phát ra `concat` dưới dạng toán tử `||`, nên `jsonb || ''` lỗi
    // 22P02 trên PostgreSQL (H2 dùng cột VARCHAR nên không bắt được). Cast sang string
    // cho cả hai CSDL trước khi áp lower()/like.
    String clause = " and (lower(coalesce(t.ticketCode,'')) like " + a.p(like)
        + " or cast(t.id as string) like " + a.p(like);
    if (includeData) clause += " or lower(cast(t.data as string)) like " + a.p(like);
    return clause + ")";
  }

  private List<Map<String, Object>> ticketPageRows(String where, TicketJpaSupport.HqlParams a,
      String order, int page, int size) {
    return pageRows(
        TicketQueryText.Q_16
            + "t.formVersionId as formVersionId,t.submitterId as submitterId,t.status as status,"
            + TicketQueryText.Q_180
            + where + order,
        a.values(),
        page,
        size);
  }

  private List<Map<String, Object>> pageRows(String hql, Object[] args, int page, int size) {
    return jpa.mapsPaged(hql, size, page * size, args);
  }

  private PageResult<Map<String, Object>> pageResult(int page, int size, String sort, String fallback,
      List<Map<String, Object>> data, long total) {
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort(normalizeSort(sort, fallback))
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
    String property = switch (bits[0]) {
      case "id" -> "id";
      case "ticketCode" -> "ticketCode";
      case "status" -> "status";
      case "priority" -> "priority";
      case "submittedAt" -> "submittedAt";
      case "createdAt" -> "createdAt";
      case "updatedAt" -> "updatedAt";
      case "completedAt" -> "completedAt";
      default -> throw new IllegalStateException("validated sort missing mapping");
    };
    String expression = alias + "." + property;
    return TicketQueryText.Q_181 + expression + " is null then 1 else 0 end,"
        + expression + " " + bits[1] + "," + alias + ".id desc";
  }

  private void validateListFilters(Map<String,String> f) {
    try {
      for (String key : List.of("categoryId","formId","departmentId")) if (f.get(key)!=null) for (String item : f.get(key).split(",")) Long.parseLong(item.trim());
      if (f.get("delegationId")!=null) Long.parseLong(f.get("delegationId"));
      if (f.get("status")!=null) for (String status : f.get("status").split(",")) if (!TICKET_STATUSES.contains(status)) throw new IllegalArgumentException();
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
      String comment = jpa.scalar(
          TicketQueryText.Q_182
              + TicketQueryText.Q_183
              + " s.actionAt desc,s.id desc",
          String.class,
          id);
      row.put("lastRevisionComment", "REVISION_REQUESTED".equals(detail.get("status")) ? comment : null);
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
    Boolean allowed = jpa.scalar(
        TicketQueryText.Q_184
            + TicketQueryText.Q_185
            + TicketQueryText.Q_186
            + " and u.position.id=pr.position.id and u.id=?2))",
        Boolean.class,
        permission,
        actor);
    return Boolean.TRUE.equals(allowed);
  }

  /** Quản trị doanh nghiệp theo vai trò — `TENANT_ADMIN` không còn là mã quyền (BE-64). */
  private boolean hasRole(long actor, String roleName) {
    Boolean allowed = jpa.scalar(
        TicketQueryText.Q_187
            + TicketQueryText.Q_188
            + TicketQueryText.Q_189
            + " and u.position.id=pr.position.id and u.id=?3))",
        Boolean.class,
        roleName,
        roleName,
        actor);
    return Boolean.TRUE.equals(allowed);
  }

  /** Quản trị doanh nghiệp giữ một vai trò hệ thống — được ghi đè ở mọi đơn vị (BE-75). */
  private boolean isSystemRoleHolder(long actor) {
    Boolean allowed = jpa.scalar(
        TicketQueryText.Q_190
            + TicketQueryText.Q_191
            + TicketQueryText.Q_189
            + " and u.position.id=pr.position.id and u.id=?1))",
        Boolean.class,
        actor);
    return Boolean.TRUE.equals(allowed);
  }

  private boolean isActiveUser(long actor) {
    Boolean active = jpa.scalar(TicketQueryText.Q_192, Boolean.class, actor);
    return Boolean.TRUE.equals(active);
  }

  private Set<Long> roleIds(long user) {
    Set<Long> result = new HashSet<>(jpa.list(
        TicketQueryText.Q_193, Long.class, user));
    result.addAll(jpa.list(
        TicketQueryText.Q_194,
        Long.class,
        user));
    return result;
  }

  /** BE-76: thông báo luôn nêu mã đơn và trạng thái bằng lời, không để mã thô như `REJECTED`. */
  private void notifyUser(long userId, String type, String title, long ticketId) {
    Ticket ticket = jpa.find(Ticket.class, ticketId);
    String code = ticket == null || ticket.getTicketCode() == null ? "#" + ticketId : ticket.getTicketCode();
    String status = ticket == null ? "" : Objects.toString(ticket.getStatus(), "");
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
    jpa.saveAndFlush(
        Notification.builder()
            .userId(userId)
            .type(type)
            .title(message)
            .body(message)
            .referenceType("TICKET")
            .referenceId(ticketId)
            .isRead(false)
            .createdAt(OffsetDateTime.now())
            .build());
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

  private List<TicketStep> currentSteps(long ticketId) {
    return jpa.list(
        TicketQueryText.Q_195,
        TicketStep.class,
        ticketId);
  }

  private List<TicketStep> pendingSteps(long ticketId, boolean locked) {
    String hql = TicketQueryText.Q_30
        + TicketQueryText.Q_126;
    return locked ? jpa.locked(hql, TicketStep.class, ticketId) : jpa.list(hql, TicketStep.class, ticketId);
  }

  private Set<Long> departmentTree(Collection<Long> roots) {
    Set<Long> result = new LinkedHashSet<>();
    ArrayDeque<Long> queue = new ArrayDeque<>();
    for (Long root : roots) if (root != null && result.add(root)) queue.addLast(root);
    while (!queue.isEmpty()) {
      Long current = queue.removeFirst();
      for (Long child : jpa.list(TicketQueryText.Q_196, Long.class, current)) {
        if (child != null && result.add(child)) queue.addLast(child);
      }
      if (result.size() > 10000) break;
    }
    return result;
  }

  private Long nearestManager(long submitterId) {
    Long dept = jpa.scalar(TicketQueryText.Q_197, Long.class, submitterId);
    Set<Long> seen = new HashSet<>();
    while (dept != null && dept > 0 && seen.add(dept)) {
      Map<String, Object> row = jpa.firstRow(
          TicketQueryText.Q_155,
          dept);
      if (row == null) return null;
      if (row.get("manager") instanceof Number n) return n.longValue();
      dept = row.get("parent") instanceof Number n ? n.longValue() : null;
    }
    return null;
  }

  private Set<Long> managerChain(long actor) {
    Set<Long> result = new LinkedHashSet<>();
    Long current = jpa.scalar(TicketQueryText.Q_198, Long.class, actor);
    while (current != null && result.add(current)) {
      current = jpa.scalar(TicketQueryText.Q_198, Long.class, current);
    }
    return result;
  }

  private boolean activeDelegation(long delegationId, long delegate, long delegator, LocalDate day) {
    Boolean ok = jpa.scalar(
        TicketQueryText.Q_199
            + " and d.startDate<=?4 and d.endDate>=?4",
        Boolean.class,
        delegationId,
        delegate,
        delegator,
        day);
    return Boolean.TRUE.equals(ok);
  }

  private Set<Long> usersWithRole(long roleId) {
    Set<Long> ids = new LinkedHashSet<>();
    ids.addAll(jpa.list(
        TicketQueryText.Q_200,
        Long.class,
        roleId));
    ids.addAll(jpa.list(
        TicketQueryText.Q_201
            + TicketQueryText.Q_202,
        Long.class,
        roleId));
    return ids;
  }

  private List<Long> parseIds(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    return Arrays.stream(raw.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(Long::valueOf)
        .distinct()
        .toList();
  }

  private List<String> statusList(String raw) {
    return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  private Map<String, String> withoutKey(Map<String, String> source, String key) {
    Map<String, String> copy = new LinkedHashMap<>(source);
    copy.remove(key);
    return copy;
  }

  private boolean containsIgnoreCase(Object value, String lowerLike) {
    return value != null && lowerLike != null && Objects.toString(value).toLowerCase(Locale.ROOT).contains(lowerLike.substring(1, lowerLike.length() - 1));
  }

  private long idOf(Object value) {
    return value instanceof Number n ? n.longValue() : 0L;
  }

  private int compareValues(Object left, Object right, String direction) {
    // SQL cũ dùng orderClause: null luôn xếp cuối, kể cả khi sort desc.
    if (left == null && right == null) return 0;
    if (left == null) return 1;
    if (right == null) return -1;
    int result;
    if (left instanceof Comparable<?> l && right instanceof Comparable<?> r) {
      result = ((Comparable<Object>) l).compareTo((Object) r);
    } else result = Objects.toString(left).compareTo(Objects.toString(right));
    return "desc".equals(direction) ? -result : result;
  }

  private OffsetDateTime startUtc(LocalDate date) {
    return date.atStartOfDay().atOffset(ZoneOffset.UTC);
  }

  private OffsetDateTime vnStart(LocalDate date) {
    return date.atStartOfDay().atOffset(VN_OFFSET);
  }

  private OffsetDateTime vnEndExclusive(LocalDate date) {
    return date.plusDays(1).atStartOfDay().atOffset(VN_OFFSET);
  }

  private LocalDate currentDate() {
    // Nhiều câu SQL cũ dùng current_date của CSDL tenant; repository giữ nguyên ngữ nghĩa đó.
    return jpa.currentDate();
  }

  private OffsetDateTime monthStartUtc() {
    // SQL cũ dùng date_trunc('month',current_date).
    return currentDate().withDayOfMonth(1).atStartOfDay().atOffset(VN_OFFSET);
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }

  /** Ghi các thao tác xử lý quan trọng vào nhật ký doanh nghiệp (BE-89). */
  private void auditTicket(long actor, String action, long ticketId, Object detail) {
    try {
      jpa.saveAndFlush(
          TenantAuditLog.builder()
              .actorUserId(actor)
              .action(action)
              .entityType("TICKET")
              .targetId(Long.toString(ticketId))
              .detail(mapper.writeValueAsString(detail))
              .ipAddress(null)
              .createdAt(OffsetDateTime.now())
              .build());
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} ticket={}", action, ticketId, ex);
    }
  }
}

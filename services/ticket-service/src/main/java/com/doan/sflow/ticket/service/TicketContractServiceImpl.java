package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.ticket.repository.CodeSequenceRepository;
import com.doan.sflow.ticket.repository.TenantAuditLogRepository;
import com.doan.sflow.ticket.repository.TicketApprovalLogRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketQueueContractRepository;
import com.doan.sflow.ticket.repository.TicketSubmissionHistoryRepository;
import com.doan.sflow.ticket.repository.UserRepository;
import com.doan.sflow.ticket.repository.WorkflowStepRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class TicketContractServiceImpl implements TicketContractService {
  private static final Logger log = LoggerFactory.getLogger(TicketContractService.class);

  private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

  private final TicketQueueAccess queueAccess;
  private final NotificationContractService notifications;
  private final TicketContractRepository ticketRepository;
  private final TicketQueueContractRepository stepRepository;
  private final WorkflowStepRepository workflowSteps;
  private final UserRepository users;
  private final TenantAuditLogRepository auditLogs;
  private final TicketApprovalLogRepository approvalLogs;
  private final TicketSubmissionHistoryRepository submissions;
  private final CodeSequenceRepository codeSequences;
  private final TicketCatalogContractService catalog;

  private final ObjectMapper mapper;
  private final org.springframework.beans.factory.ObjectProvider<RagStorageClient> ragStorageClient;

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
    ticketRepository.saveAndFlush(ticket);
    return detail(ticket.getId(), actor, true);
  }

  /** Tổng dung lượng tệp tri thức do rag-service lưu (hợp đồng §6.2.3); trả 0 khi rag-service chưa triển khai. */
  public long internalKnowledgeFileStorage() {
    var client = ragStorageClient.getIfAvailable();
    Map<String, Object> response = client == null ? null : client.fetchKnowledgeStorageBytes();
    if (response == null) return 0L;
    Object totalBytes = response.get("totalBytes");
    return totalBytes instanceof Number number ? number.longValue() : 0L;
  }

  @Transactional
  public Map<String, Object> update(long id, long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> t = requireOwnedTicket(id, actor);
    if (!Set.of("DRAFT", "REVISION_REQUESTED", "RECALLED").contains(t.get("status")))
      throw error(
          "MSG-34",
          "Chỉ có thể sửa bản nháp, đơn đang hiệu chỉnh hoặc đã thu hồi",
          HttpStatus.CONFLICT);
    Object expectedVersion = req.get("version");
    if (expectedVersion instanceof Number n
        && n.intValue() != ((Number) t.get("current_version")).intValue())
      throw error("MSG-34", "Đơn đã được cập nhật ở nơi khác; hãy tải lại trước khi lưu", HttpStatus.CONFLICT);
    Ticket ticket = ticketRepository.findById(id).orElse(null);
    ticket.setData(json(req.containsKey("values") ? req.get("values") : req.getOrDefault("data", t.get("data"))));
    ticket.setPriority(priority(req.getOrDefault("priority", t.get("priority"))));
    ticket.setCurrentVersion(ticket.getCurrentVersion() + 1);
    ticket.setUpdatedAt(OffsetDateTime.now());
    return detail(id, actor, true);
  }

  @Transactional
  public void delete(long id, long actor) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> t = requireOwnedTicket(id, actor);
    if (!"DRAFT".equals(t.get("status")))
      throw error("MSG-34", "Chỉ xóa được đơn nháp", HttpStatus.CONFLICT);
    ticketRepository.deleteById(id);
  }

  @Transactional
  public Map<String, Object> submit(long id, long actor, Map<String, Object> req) {
    require(actor, "TICKET_CREATE");
    Map<String, Object> ticket = requireOwnedTicket(id, actor);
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
    Ticket ticketEntity = ticketRepository.findById(id).orElse(null);
    ticketEntity.setData(json(values));
    long formId = ((Number) ticket.get("form_id")).longValue();
    Long workflowId = firstWorkflow(formId);
    if (workflowId == null)
      throw error(
          "MSG-82", "Mẫu đơn chưa gán quy trình đang hoạt động", HttpStatus.UNPROCESSABLE_ENTITY);
    List<Map<String, Object>> steps =
        ticketRepository.findWorkflowSteps(workflowId);
    if (steps.isEmpty())
      throw error("MSG-82", "Quy trình chưa có bước", HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep old : currentSteps(id)) stepRepository.delete(old);
    stepRepository.flush();
    OffsetDateTime now = OffsetDateTime.now();
    boolean first = true;
    Long firstAssignee = null;
    Long firstDelegate = null;
    for (Map<String, Object> step : steps) {
      String strategy = Objects.toString(step.get("assignment_strategy"), "");
      Long assignee = null;
      Long delegate = null;
      String createdFrom = "RULE";
      if (first) {
        assignee = resolveAssignee(step, actor, id, strategy);
        if (assignee == null && !Set.of("QUEUE", "MANUAL").contains(strategy)) {
          Long admin = ticketRepository.findTenantAdminId();
          if (admin != null && admin != actor) {
            assignee = admin;
            createdFrom = "ADMIN_FALLBACK";
          }
        }
        delegate = assignee == null ? null : activeDelegate(assignee);
      }
      String status = first ? "PENDING" : "WAITING";
      Integer sla = step.get("sla_hours") instanceof Number n ? n.intValue() : null;
      boolean noDue = !first;
      TicketStep created =
          TicketStep.builder()
              .ticketId(id)
              .workflowStepId(((Number) step.get("id")).longValue())
              .assigneeUserId(delegate == null ? assignee : delegate)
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
      stepRepository.saveAndFlush(created);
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
    if (firstAssignee != null)
      notifications.notifyUser(
          firstDelegate == null ? firstAssignee : firstDelegate,
          "TICKET_ASSIGNED",
          "có bước mới chờ bạn xử lý",
          id);
    String submitAction = "RECALLED".equals(ticket.get("status")) ? "RESUBMIT" : "SUBMIT";
    logEvent(id, null, null, submitAction, actor, null, null, "PENDING", null, null, null);
    return detail(id, actor, true);
  }

  private String nextTicketCode(long formId) {
    String formCode = ticketRepository.findFormCode(formId);
    if (formCode == null) throw error("MSG-32", "Không tìm thấy mẫu đơn", HttpStatus.NOT_FOUND);
    String code = formCode.trim();
    String month = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
    String key = code + "-" + month;
    if (!codeSequences.existsBySeqKey(key)) codeSequences.ensure(key);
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
    String actorName = ticketRepository.findUserName(actor);
    approvalLogs.saveAndFlush(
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
    List<Map<String, Object>> fields = ticketRepository.findValidationFields(formId);
    Set<String> knownKeys = new HashSet<>();
    List<String> invalid = new ArrayList<>();
    for (Map<String, Object> field : fields) {
      String key = Objects.toString(field.get("field_key"));
      knownKeys.add(key);
      Object value = values.get(key);
      Object rawOptions = decodeJson(mapper, field.get("options"));
      List<?> options = rawOptions instanceof List<?> list ? list : List.of();
      Object rawRules = decodeJson(mapper, field.get("validation_rules"));
      Map<?, ?> rules = rawRules instanceof Map<?, ?> map ? map : Map.of();
      boolean blank = value == null || value instanceof String s && s.isBlank() || value instanceof List<?> list && list.isEmpty();
      if ("FILE".equals(field.get("field_type"))) {
        Long files =
            ticketRepository.countFieldAttachments(ticketId, key);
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
    return ticketRepository.findActiveDelegate(delegator, currentDate());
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
    Integer callerRank = ticketRepository.findPositionRank(actor);
    Set<Long> processed = new HashSet<>(
        ticketRepository.findPriorAssignees(ticketId));
    List<Map<String, Object>> users =
        ticketRepository.findForwardCandidates(actor);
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
    Ticket ticket = ticketRepository.findLockedById(ticketId);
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
    Long stepCount = ticketRepository.countSteps(ticketId);
    if (stepCount != null && stepCount >= 7)
      throw error("MSG-90", "Quy trình đã đạt giới hạn 7 bước", HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep later : ticketRepository.findLaterSteps(ticketId, order)) {
      later.setStepOrder(later.getStepOrder() + 1);
    }
    String forwardName = Objects.toString(step.getStepName(), "Chuyển tiếp");
    String forwardType = Objects.toString(step.getStepType(), "APPROVAL");
    OffsetDateTime now = OffsetDateTime.now();
    step.setStatus("FORWARDED");
    step.setComment(reason);
    step.setActionAt(now);
    step.setCompletedAt(now);
    stepRepository.saveAndFlush(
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
    notifications.notifyUser(target, "TICKET_ASSIGNED", "bước chuyển tiếp được giao cho bạn", ticketId);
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
    Long holder = current.getFirst().getAssigneeUserId();
    String like = q == null ? null : "%" + q.toLowerCase(Locale.ROOT) + "%";
    boolean admin = isSystemRoleHolder(actor);
    Set<Long> managed = departmentTree(ticketRepository.findManagedDepartmentIds(actor));
    return ticketRepository.findReassignmentCandidates(holder, like, admin, managed);
  }

  @Transactional
  public Map<String, Object> reassign(long ticketId, long actor, Map<String, Object> request) {
    if (!hasPermission(actor, "TICKET_REASSIGN"))
      throw error("MSG-30", "Thiếu quyền TICKET_REASSIGN", HttpStatus.FORBIDDEN);
    long to = num(request.get("toUserId"), "toUserId");
    List<TicketStep> current = pendingSteps(ticketId, true);
    Ticket ticket = ticketRepository.findById(ticketId).orElse(null);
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
      notifications.notifyUser(old, "REQUEST_DECIDED", "bước xử lý đã được chuyển cho người khác", ticketId);
    String reason = Objects.toString(request.get("reason"), "Ghi đè người xử lý");
    logEvent(ticketId, step.getId(), null, "REASSIGN", actor, null, to, "PENDING", reason, "PENDING", null);
    notifications.notifyUser(to, "TICKET_ASSIGNED", "bước xử lý được giao cho bạn", ticketId);
    Map<String, Object> result = detail(ticketId, actor, false);
    auditTicket(actor, "TICKET_REASSIGN", ticketId, Map.of("toUserId", to, "reason", reason));
    return result;
  }

  private long num(Object value, String field) {
    if (value instanceof Number n) return n.longValue();
    throw error("MSG-58", field + " bắt buộc là số", HttpStatus.BAD_REQUEST);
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
        ticketRepository.findPreviewSteps(workflow);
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
    Map<String, Object> t = requireOwnedTicket(id, actor);
    if (!"PENDING".equals(t.get("status")))
      throw error("MSG-34", "Chỉ thu hồi được đơn đang xử lý", HttpStatus.CONFLICT);
    Long acted = ticketRepository.countActedSteps(id);
    if (acted != null && acted > 0)
      throw error(
          "MSG-101",
          "Đơn đã có bước được xử lý; hãy gửi đề nghị huỷ",
          HttpStatus.UNPROCESSABLE_ENTITY);
    for (TicketStep step : currentSteps(id)) stepRepository.delete(step);
    stepRepository.flush();
    Ticket ticket = ticketRepository.findById(id).orElse(null);
    ticket.setStatus("RECALLED");
    ticket.setCompletedAt(OffsetDateTime.now());
    ticket.setUpdatedAt(OffsetDateTime.now());
    logEvent(id, null, null, "RECALL", actor, null, null, "RECALLED", null, "PENDING", null);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> cancelRevision(long id, long actor) {
    Map<String, Object> t = requireOwnedTicket(id, actor);
    if (!"REVISION_REQUESTED".equals(t.get("status")))
      throw error("MSG-104", "Đơn không còn ở trạng thái yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    ticketRepository.cancelRevisionSteps(id);
    Ticket ticket = ticketRepository.findById(id).orElse(null);
    ticket.setStatus("CANCELLED");
    ticket.setUpdatedAt(OffsetDateTime.now());
    notifications.notifyUser(
        ((Number) t.get("submitter_id")).longValue(),
        "TICKET_CANCELLED",
        "yêu cầu hiệu chỉnh trước đó",
        id);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> resubmit(long id, long actor, Map<String, Object> req) {
    Map<String, Object> t = requireOwnedTicket(id, actor);
    if (!"REVISION_REQUESTED".equals(t.get("status")))
      throw error("MSG-104", "Đơn không còn ở trạng thái yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    Object expectedVersion = req.get("version");
    if (expectedVersion instanceof Number n
        && n.intValue() != ((Number) t.get("current_version")).intValue())
      throw error("MSG-34", "Đơn đã được cập nhật ở nơi khác; hãy tải lại trước khi gửi lại", HttpStatus.CONFLICT);
    List<TicketStep> current = pendingSteps(id, true);
    if (current.isEmpty())
      throw error("MSG-104", "Không tìm thấy bước yêu cầu hiệu chỉnh", HttpStatus.CONFLICT);
    Ticket ticket = ticketRepository.findById(id).orElse(null);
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
      notifications.notifyUser(assignee, "TICKET_ASSIGNED", "đã được gửi lại sau hiệu chỉnh", id);
    logEvent(id, step.getId(), null, "RESUBMIT", actor, null, assignee, "PENDING", null, "REVISION_REQUESTED", null);
    return detail(id, actor, true);
  }

  @Transactional
  public Map<String, Object> action(long id, long actor, String action, String comment) {
    Ticket ticket = ticketRepository.findLockedById(id);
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
        step.getWorkflowStepId() == null ? null : workflowSteps.findById(step.getWorkflowStepId()).orElse(null);
    String stepType = definition == null ? null : definition.getStepType();
    String requiredPermission = isTaskStep(stepType) ? "TICKET_PROCESS" : "TICKET_APPROVE";
    if (!hasPermission(actor, requiredPermission))
      throw error("MSG-30", "Thiếu quyền " + requiredPermission, HttpStatus.FORBIDDEN);
    long stepId = step.getId();
    String stepName = Objects.toString(step.getStepName(), "Bước xử lý");
    OffsetDateTime now = OffsetDateTime.now();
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
      Integer round = ticketRepository.findSubmissionRound(id);
      Map<String, Object> previous =
          ticketRepository.findSubmissionData(id);
      if (previous != null && round != null) {
        TicketSubmissionHistory.TicketSubmissionHistoryId key =
            new TicketSubmissionHistory.TicketSubmissionHistoryId(id, round.intValue());
        if (submissions.findById(key).orElse(null) == null) {
          submissions.saveAndFlush(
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
      List<TicketStep> next = ticketRepository.findOpenSteps(id);
      if (next.isEmpty()) {
        ticketStatus = "APPROVED";
      } else {
        ticketStatus = "PENDING";
        TicketStep following = next.getFirst();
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
      notifications.notifyUser(submitter, notificationType, null, id);
    } else if (nextAssignee != null) {
      notifications.notifyUser(nextAssignee, "TICKET_ASSIGNED", "có bước tiếp theo chờ bạn xử lý", id);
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
    WorkflowStep definition = workflowSteps.findById(workflowStepId).orElse(null);
    if (definition == null) {
      return;
    }
    String strategy = Objects.toString(definition.getAssignmentStrategy(), "");
    if (step.getAssigneeUserId() == null && !Set.of("QUEUE", "MANUAL").contains(strategy)) {
      Long assignee =
          resolveAssignee(
              workflowDefinitionMap(definition), submitter, ticketId, strategy);
      String createdFrom = "RULE";
      if (assignee == null) {
        Long admin = ticketRepository.findTenantAdminId();
        if (admin != null && admin != submitter) {
          assignee = admin;
          createdFrom = "ADMIN_FALLBACK";
        }
      }
      if (assignee != null) {
        Long delegate = activeDelegate(assignee);
        step.setAssigneeUserId(delegate == null ? assignee : delegate);
        step.setDelegatedFromUserId(delegate == null ? null : assignee);
        step.setCreatedFrom(createdFrom);
      }
    }
    Integer sla = definition.getSlaHours();
    step.setDueDate(sla == null ? null : now.plusHours(sla));
  }

  private void completeStep(TicketStep step, String comment, OffsetDateTime now) {
    step.setStatus("COMPLETED");
    step.setComment(comment);
    step.setActionAt(now);
    step.setCompletedAt(now);
  }

  private void skipOtherPending(long ticketId, long stepId) {
    ticketRepository.skipOtherSteps(ticketId, stepId);
  }

  public Map<String, Object> requireOwnedTicket(long id, long actor) {
    Ticket ticket = ticketRepository.findById(id).orElse(null);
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
    return ticketRepository.findFirstWorkflow(form);
  }

  private int currentPublishedVersion(long form) {
    Integer version = ticketRepository.findPublishedVersion(form);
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
          ticketRepository.isAvailableAssignee(ticketId, OffsetDateTime.now(), candidate);
      if (Boolean.TRUE.equals(ok)) eligible.add(candidate);
    }
    if (eligible.isEmpty()) {
      Object fallback = step.get("fallback_user_id");
      return fallback instanceof Number n && n.longValue() != submitter ? n.longValue() : null;
    }
    if ("ROUND_ROBIN".equals(strategy)) {
      Object cursor = step.get("id");
      if (cursor instanceof Number stepId) {
        WorkflowStep definition = workflowSteps.findLockedById(stepId.longValue());
        Long last = definition == null ? null : definition.getLastAssignedUser() == null
            ? null : definition.getLastAssignedUser().getId();
        int index = last == null ? 0 : Math.max(0, eligible.indexOf(last) + 1);
        Long chosen = eligible.get(index % eligible.size());
        if (definition != null) definition.setLastAssignedUser(users.findById(chosen).orElse(null));
        return chosen;
      }
    }
    if ("LOAD_BALANCING".equals(strategy)) {
      Long chosen = null;
      int fewest = Integer.MAX_VALUE;
      for (Long candidate : eligible) {
        Long open = ticketRepository.countPendingAssignments(candidate);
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
            ? ticketRepository.findDepartmentUsers(n.longValue())
            : List.of();
      }
      case "RANK_THRESHOLD" -> {
        Object arg = data.get("rankLevel");
        return arg instanceof Number n
            ? ticketRepository.findUsersByRank(n.intValue())
            : List.of();
      }
      case "DIRECT_MANAGER" -> {
        List<Long> ids = ticketRepository.findDirectManagers(submitter);
        return ids;
      }
      case "DEPARTMENT_HEAD", "SUBMITTER_DEPT_HEAD" -> {
        Long dept = ticketRepository.findDepartmentId(submitter);
        if (dept == null) return List.of();
        for (int i = 0; i < 5 && dept > 0; i++) {
          Map<String, Object> manager = ticketRepository.findDepartmentManager(dept);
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
      List<Long> users = ticketRepository.findActiveRoleMembers(n.longValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("DEPARTMENT_POOL".equals(type)) {
      Object department = data.get("departmentId");
      if (!(department instanceof Number n)) return null;
      List<Long> users = ticketRepository.findActiveDepartmentUsers(n.longValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("RANK_THRESHOLD".equals(type)) {
      Object rank = data.get("rankLevel");
      if (!(rank instanceof Number n)) return null;
      List<Long> users = ticketRepository.findActiveUsersByRank(n.intValue());
      return users.isEmpty() ? null : users.getFirst();
    }
    if ("DIRECT_MANAGER".equals(type)) {
      List<Long> ids = ticketRepository.findDirectManagers(submitter);
      return ids.isEmpty() ? null : ids.getFirst();
    }
    if ("DEPARTMENT_HEAD".equals(type) || "SUBMITTER_DEPT_HEAD".equals(type)) {
      Long dept = ticketRepository.findDepartmentId(submitter);
      if (dept == null) return null;
      for (int i = 0; i < 5 && dept > 0; i++) {
        Map<String, Object> m = ticketRepository.findManagerAndParent(dept);
        if (m == null) return null;
        if (m.get("manager") instanceof Number n) return n.longValue();
        dept = m.get("parent") instanceof Number n ? n.longValue() : 0L;
      }
      return null;
    }
    return null;
  }

  public Map<String, Object> detail(long id, long actor, boolean enforceOwner) {
    Ticket ticket = ticketRepository.findById(id).orElse(null);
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
    List<Map<String, Object>> rows = ticketRepository.findTicketSteps(ticketId);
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
    return ticketRepository.findAttachments(ticketId).stream().map(row -> {
          Map<String, Object> attachment = new LinkedHashMap<>(row);
          attachment.put("uploadedBy", person(row.remove("userId"), row.remove("fullName"), row.remove("avatarUrl")));
          return attachment;
        }).toList();
  }

  private void addFrontendDetail(Map<String, Object> t, Map<String, Object> row, long actor) {
    long formId = ((Number) row.get("form_id")).longValue();
    long userId = ((Number) row.get("submitter_id")).longValue();
    Map<String, Object> form = new LinkedHashMap<>(requireRow(ticketRepository.findTicketForm(formId, row.get("id"))));
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put("category", categoryId == null ? null : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("archiveReason", null);
    t.put("form", form);
    t.put("creator", catalog.requester(userId));
    t.put("priority", priority(row.get("priority")));
    t.put("values", decodeJson(mapper, row.get("data")));
    Long round = ((Number) row.get("submission_round")).longValue();
    if (round <= 1) {
      t.put("previousValues", null);
    } else {
      String previous = ticketRepository.findRevisionComment(row.get("id"), Math.max(0, round.intValue() - 1));
      t.put("previousValues", decodeJson(mapper, previous));
    }
    t.put("fields", catalog.frontendFormFields(formId));
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) t.get("steps");
    Map<String, Object> current = steps.stream().filter(s -> "IN_PROGRESS".equals(s.get("status"))).findFirst().orElse(null);
    t.put("currentStepId", current == null ? null : current.get("id"));
    t.put("allowedActions", allowedActions(t, current, actor));
  }

  /** workflow-service lưu bước "thực hiện" là INFO, còn luồng đơn chuẩn hoá thành TASK. */
  private boolean isTaskStep(Object stepType) {
    return "TASK".equals(stepType) || "INFO".equals(stepType);
  }

  private List<String> allowedActions(Map<String, Object> t, Map<String, Object> current, long actor) {
    List<String> actions = new ArrayList<>();
    String status = Objects.toString(t.get("status"), "");
    boolean owner = ((Number) t.get("submitterId")).longValue() == actor;
    long ticketId = ((Number) t.get("id")).longValue();
    if ("PENDING".equals(status)) {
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
        if (hasPermission(actor, "TICKET_REASSIGN")) actions.add("REASSIGN");
      }
    }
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
    Long acted = ticketRepository.countActedSteps(ticketId);
    return acted == null || acted == 0;
  }

  private TicketStep stepOf(Map<String, Object> current) {
    Object id = current.get("id");
    return id instanceof Number n ? stepRepository.findById(n.longValue()).orElse(null) : null;
  }

  private boolean canClaim(Map<String, Object> current, long actor) {
    if (!hasPermission(actor, "TICKET_PROCESS")) return false;
    TicketStep step = stepOf(current);
    if (step == null || step.getAssigneeUserId() != null || step.getWorkflowStepId() == null)
      return false;
    WorkflowStep definition = workflowSteps.findById(step.getWorkflowStepId()).orElse(null);
    return definition != null
        && "QUEUE".equals(definition.getAssignmentStrategy())
        && queueAccess.eligibleQueueCandidate(definition, actor);
  }

  private boolean canRelease(Map<String, Object> current, long actor) {
    TicketStep step = stepOf(current);
    if (step == null || step.getWorkflowStepId() == null || step.getActionAt() != null)
      return false;
    WorkflowStep definition = workflowSteps.findById(step.getWorkflowStepId()).orElse(null);
    return definition != null && "QUEUE".equals(definition.getAssignmentStrategy());
  }

  public Map<String, Object> get(long id, long actor) {
    Map<String, Object> t = detail(id, actor, false);
    boolean owner = ((Number) t.get("submitterId")).longValue() == actor;
    Long assigned = ticketRepository.countAssignedSteps(id, actor);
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
      Long dept = ticketRepository.findSubmitterDepartment(id);
      List<Long> managedRoots =
          ticketRepository.findManagedDepartmentIds(actor);
      Set<Long> managed = managedRoots.isEmpty() ? Set.of() : departmentTree(managedRoots);
      visible = dept != null && managed.contains(dept);
    }
    if (!visible) throw error("MSG-32", "Không tìm thấy đơn", HttpStatus.NOT_FOUND);
    return t;
  }

  private void require(long actor, String permission) {
    if (!hasPermission(actor, permission))
      throw error("MSG-30", "Thiếu quyền " + permission, HttpStatus.FORBIDDEN);
  }

  private boolean hasPermission(long actor, String permission) {
    Boolean allowed = ticketRepository.hasPermission(permission, actor);
    return Boolean.TRUE.equals(allowed);
  }

  /** Quản trị doanh nghiệp giữ một vai trò hệ thống — được ghi đè ở mọi đơn vị (BE-75). */
  private boolean isSystemRoleHolder(long actor) {
    Boolean allowed = ticketRepository.hasSystemRole(actor);
    return Boolean.TRUE.equals(allowed);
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
    return ticketRepository.findCurrentSteps(ticketId);
  }

  private List<TicketStep> pendingSteps(long ticketId, boolean locked) {
    return locked ? ticketRepository.lockPendingSteps(ticketId) : ticketRepository.findPendingStepsForTicket(ticketId);
  }

  private Set<Long> departmentTree(Collection<Long> roots) {
    return ticketRepository.departmentTree(roots);
  }

  private Set<Long> managerChain(long actor) {
    Set<Long> result = new LinkedHashSet<>();
    Long current = ticketRepository.findManagerId(actor);
    while (current != null && result.add(current)) {
      current = ticketRepository.findManagerId(current);
    }
    return result;
  }

  private Set<Long> usersWithRole(long roleId) {
    Set<Long> ids = new LinkedHashSet<>();
    ids.addAll(ticketRepository.findDirectRoleMembers(roleId));
    ids.addAll(ticketRepository.findPositionRoleMembers(roleId));
    return ids;
  }

  private List<String> statusList(String raw) {
    return Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  private boolean containsIgnoreCase(Object value, String lowerLike) {
    return value != null && lowerLike != null && Objects.toString(value).toLowerCase(Locale.ROOT).contains(lowerLike.substring(1, lowerLike.length() - 1));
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
    return ticketRepository.currentDate();
  }

  /** Ghi các thao tác xử lý quan trọng vào nhật ký doanh nghiệp (BE-89). */
  private void auditTicket(long actor, String action, long ticketId, Object detail) {
    try {
      auditLogs.saveAndFlush(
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

  public void validateDepartmentScope(long actor, String ids) {
    if (ids == null || ids.isBlank()) return;
    List<Long> parsed = parseIds(ids);
    if (parsed.isEmpty()) return;
    Set<Long> managed = departmentTree(ticketRepository.findManagedDepartmentIds(actor));
    if (!managed.containsAll(parsed)) throw error("MSG-30", "Không được xem một hoặc nhiều đơn vị đã chọn", HttpStatus.FORBIDDEN);
  }
}

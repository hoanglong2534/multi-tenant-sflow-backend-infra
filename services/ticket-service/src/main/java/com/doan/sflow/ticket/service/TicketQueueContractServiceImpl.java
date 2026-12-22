package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.WorkflowStepRepository;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class TicketQueueContractServiceImpl implements TicketQueueContractService {
  private final TicketQueueContractRepository queueRepository;
  private final TicketContractRepository ticketRepository;
  private final WorkflowStepRepository workflowSteps;
  private final ObjectMapper mapper;
  private final TicketContractService tickets;
  private final TicketQueueAccess queueAccess;
  private final TicketCatalogContractService catalog;
  private final NotificationContractService notifications;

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

  public PageResult<Map<String, Object>> queue(
      long actor,
      int page,
      int size,
      Collection<Long> departmentIds,
      Collection<Long> formIds,
      boolean nearDueOnly) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_PROCESS", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    Set<Long> roles = queueAccess.roleIds(actor);
    boolean active = queueAccess.isActiveUser(actor);
    Set<Long> selectedDepartments = departmentIds == null ? Set.of() : new HashSet<>(departmentIds);
    Set<Long> selectedForms = formIds == null ? Set.of() : new HashSet<>(formIds);
    Map<Long, List<Map<String, Object>>> fieldsByForm = new HashMap<>();
    Map<Long, Integer> candidateCountByRole = new HashMap<>();
    Map<Long, Map<String, Object>> queueForms = new LinkedHashMap<>();
    List<Map<String, Object>> data = new ArrayList<>();
    for (Map<String, Object> row :
        queueRepository.findQueueTickets()) {
      Long roleId = queueAccess.jsonRoleId(row.get("assignmentValue"));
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
              id -> ticketRepository.findActiveRoleMembers(id).size()));
      if (nearDueOnly && overdue == null) continue;
      data.add(item);
      queueForms.putIfAbsent(
          formId, Map.of("id", formId, "formName", Objects.toString(row.get("formName"), "")));
    }
    int from = Math.min(page * size, data.size());
    int to = Math.min(from + size, data.size());
    return PageResult.of(
        new ArrayList<>(data.subList(from, to)),
        PageMeta.forPage(page, size, data.size())
            .sort("dueDate,asc")
            .filters(queueFilters(roles, active, queueForms))
            .build());
  }

  private Map<String, Object> queueFilters(
      Set<Long> roles, boolean active, Map<Long, Map<String, Object>> forms) {
    Map<Long, Map<String, Object>> departments = new LinkedHashMap<>();
    boolean member = false;
    for (Map<String, Object> row : queueRepository.findQueueDepartments()) {
      Long roleId = queueAccess.jsonRoleId(row.get("assignmentValue"));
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
    Object values = decodeJson(mapper, data);
    if (!(values instanceof Map<?, ?> map)) return null;
    for (Map<String, Object> field : fieldsByForm.computeIfAbsent(formId, catalog::frontendFormFields)) {
      if (!Set.of("TEXT", "TEXTAREA").contains(Objects.toString(field.get("fieldType"), ""))) continue;
      Object value = map.get(field.get("fieldKey"));
      if (value instanceof String text && !text.isBlank()) return text;
    }
    return null;
  }

  @Transactional
  public Map<String, Object> claim(long ticketId, long actor) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_PROCESS", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_PROCESS", HttpStatus.FORBIDDEN);
    TicketStep step =
        queueRepository.lockClaimableStep(ticketId);
    if (step == null)
      throw error("MSG-32", "Không tìm thấy việc trong hàng đợi", HttpStatus.NOT_FOUND);
    Long workflowStepId = step.getWorkflowStepId();
    WorkflowStep definition = workflowStepId == null ? null : workflowSteps.findById(workflowStepId).orElse(null);
    if (definition == null)
      throw error("MSG-32", "Không tìm thấy việc trong hàng đợi", HttpStatus.NOT_FOUND);
    String strategy = definition.getAssignmentStrategy();
    if (step.getAssigneeUserId() != null
        || !"QUEUE".equals(strategy)
        || !queueAccess.eligibleQueueCandidate(definition, actor))
      throw error(
          "MSG-97", "Việc đã được nhận hoặc bạn không thuộc nhóm ứng viên", HttpStatus.CONFLICT);
    step.setAssigneeUserId(actor);
    step.setStartedAt(OffsetDateTime.now());
    notifications.notifyUser(actor, "TICKET_ASSIGNED", "bạn đã nhận việc từ hàng đợi", ticketId);
    return tickets.detail(ticketId, actor, false);
  }

  @Transactional
  public Map<String, Object> release(long ticketId, long actor) {
    TicketStep step =
        queueRepository.lockReleasableStep(ticketId, actor);
    if (step == null)
      throw error("MSG-30", "Bạn không giữ việc đang chờ này", HttpStatus.FORBIDDEN);
    WorkflowStep definition =
        step.getWorkflowStepId() == null ? null : workflowSteps.findById(step.getWorkflowStepId()).orElse(null);
    if (definition == null)
      throw error("MSG-30", "Bạn không giữ việc đang chờ này", HttpStatus.FORBIDDEN);
    if (!"QUEUE".equals(definition.getAssignmentStrategy()))
      throw error("MSG-34", "Chỉ có thể trả bước hàng đợi về nhóm", HttpStatus.CONFLICT);
    if (step.getActionAt() != null)
      throw error("MSG-96", "Không thể trả việc sau khi đã xử lý", HttpStatus.CONFLICT);
    step.setAssigneeUserId(null);
    step.setStartedAt(null);
    return tickets.detail(ticketId, actor, false);
  }
}

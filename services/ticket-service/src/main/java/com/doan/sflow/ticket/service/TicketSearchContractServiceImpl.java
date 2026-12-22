package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketSearchContractRepository;
import com.doan.sflow.ticket.repository.UserRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;

@Service
@RequiredArgsConstructor
public class TicketSearchContractServiceImpl implements TicketSearchContractService {
  private static final Set<String> TICKET_STATUSES =
      Set.of("DRAFT", "PENDING", "REVISION_REQUESTED", "APPROVED", "REJECTED", "CANCELLED", "RECALLED");

  private final TicketContractService tickets;
  private final TicketSearchContractRepository searchRepository;
  private final TicketContractRepository ticketRepository;
  private final UserRepository users;

  public PageResult<Map<String, Object>> list(int page, int size, String status, String q, String sort, Map<String,String> filters, long actor) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền TICKET_VIEW_ALL", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, null);
  }

  public PageResult<Map<String, Object>> mine(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_OWN", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền TICKET_VIEW_OWN", HttpStatus.FORBIDDEN);
    return pageQuery(page, size, status, q, sort, filters, actor);
  }

  public PageResult<Map<String, Object>> related(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    var result = findPage(actor, true, null, page, size, status, q, sort, filters);
    return PageResult.of(frontendTicketRows(result.getData()), result.getMeta());
  }

  public Map<String, Object> export(long actor, String status, String q) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("REPORT_EXPORT", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    boolean all = Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor));
    if (!all && !Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_OWN", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền xem đơn", HttpStatus.FORBIDDEN);
    List<Map<String, Object>> rows = searchRepository.findTicketsForExport(actor, all,
        status == null || status.isBlank(), TicketContractRepository.statusList(Objects.toString(status, "")), pattern(q));
    return Map.of("items", rows, "count", rows.size());
  }

  @SuppressWarnings("unchecked")
  public byte[] exportTickets(
      long actor, String scope, String statuses, String q, String sort, Map<String, String> filters) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("REPORT_EXPORT", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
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
      Map<String, Object> d = tickets.detail(((Number) row.get("id")).longValue(), 0, false);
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
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    var criteria = criteria(status, q, filters, null);
    List<Map<String, Object>> candidates = searchRepository.findAssignmentCandidates(
        criteria.allStatuses(), criteria.statuses(), criteria.pattern(), criteria.allCategories(),
        criteria.categories(), criteria.allForms(), criteria.forms(), criteria.allDepartments(),
        criteria.departments(), criteria.submittedFrom(), criteria.submittedTo(), criteria.completedFrom(),
        criteria.completedTo(), criteria.overdue(), OffsetDateTime.now());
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
    List<Map<String, Object>> rows = frontendTicketRows(matched.subList(from, to).stream().map(row -> idOf(row.get("id"))).toList());
    return PageResult.of(rows, PageMeta.forPage(page, size, matched.size()).sort(String.join(",", bits)).build());
  }

  public PageResult<Map<String, Object>> department(long actor, int page, int size, String status, String q,
      String departmentIds, String sort, Map<String,String> filters) {
    if (page < 0 || size < 1 || size > 100)
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    tickets.validateDepartmentScope(actor, departmentIds);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_DEPT", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    List<Long> roots = parseIds(departmentIds);
    List<Long> managed = ticketRepository.findManagedDepartmentIds(actor);
    Set<Long> scope = ticketRepository.departmentTree(roots.isEmpty() ? managed : roots);
    var result = findPage(null, false, scope, page, size, status, q, sort, withoutKey(filters, "departmentId"));
    return PageResult.of(frontendTicketRows(result.getData()), result.getMeta());
  }

  public List<Map<String, Object>> timeline(long id, long actor) {
    Map<String, Object> ticket = tickets.detail(id, actor, false);
    List<Map<String, Object>> rows =
        searchRepository.findTimelineEvents(id);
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
    Ticket ticketEntity = ticketRepository.findById(id).orElse(null);
    if (ticketEntity != null && ticketEntity.getSubmittedAt() != null) {
      User creator = users.findById(ticketEntity.getSubmitterId()).orElse(null);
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
        searchRepository.findTimelineSteps(id);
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

  private PageResult<Map<String, Object>> pageQuery(int page, int size, String status, String q, String sort, Map<String,String> filters, Long actor) {
    if (page < 0 || size < 1 || size > 100)
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    validateListFilters(filters);
    if (status != null) {
      for (String value : status.split(","))
        if (!TICKET_STATUSES.contains(value))
          throw new BusinessException("MSG-58", "Trạng thái đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    var result = findPage(actor, false, null, page, size, status, q, sort, filters);
    return PageResult.of(frontendTicketRows(result.getData()), result.getMeta());
  }

  private void validateListFilters(Map<String,String> f) {
    try {
      for (String key : List.of("categoryId","formId","departmentId")) if (f.get(key)!=null) for (String item : f.get(key).split(",")) Long.parseLong(item.trim());
      if (f.get("delegationId")!=null) Long.parseLong(f.get("delegationId"));
      if (f.get("status")!=null) for (String status : f.get("status").split(",")) if (!TICKET_STATUSES.contains(status)) throw new IllegalArgumentException();
      for (String key : List.of("submittedFrom","submittedTo","completedFrom","completedTo")) if (f.get(key)!=null) java.time.LocalDate.parse(f.get(key));
      if (f.get("overdueOnly")!=null && !Set.of("true","false").contains(f.get("overdueOnly").toLowerCase(Locale.ROOT))) throw new IllegalArgumentException();
      if (f.get("awaitingMyAssignment")!=null && !Set.of("true","false").contains(f.get("awaitingMyAssignment").toLowerCase(Locale.ROOT))) throw new IllegalArgumentException();
    } catch (Exception ex) { throw new BusinessException("MSG-58", "Bộ lọc đơn không hợp lệ", HttpStatus.BAD_REQUEST); }
  }

  private List<Map<String, Object>> frontendTicketRows(List<Long> ids) {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Long id : ids) {
      Map<String, Object> detail = tickets.detail(id, 0, false);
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
      String comment = searchRepository.findLatestComment(id);
      row.put("lastRevisionComment", "REVISION_REQUESTED".equals(detail.get("status")) ? comment : null);
      rows.add(row);
    }
    return rows;
  }

  private Long nearestManager(long submitterId) {
    Long dept = searchRepository.findSubmitterDepartmentId(submitterId);
    Set<Long> seen = new HashSet<>();
    while (dept != null && dept > 0 && seen.add(dept)) {
      Map<String, Object> row = ticketRepository.findManagerAndParent(dept);
      if (row == null) return null;
      if (row.get("manager") instanceof Number n) return n.longValue();
      dept = row.get("parent") instanceof Number n ? n.longValue() : null;
    }
    return null;
  }

  private boolean activeDelegation(long delegationId, long delegate, long delegator, LocalDate day) {
    Boolean ok = searchRepository.hasActiveDelegation(delegationId, delegate, delegator, day);
    return Boolean.TRUE.equals(ok);
  }

  private Map<String, String> withoutKey(Map<String, String> source, String key) {
    Map<String, String> copy = new LinkedHashMap<>(source);
    copy.remove(key);
    return copy;
  }

  private record Filters(boolean allStatuses, List<String> statuses, String pattern,
      boolean allCategories, List<Long> categories, boolean allForms, List<Long> forms,
      boolean allDepartments, Set<Long> departments, OffsetDateTime submittedFrom, OffsetDateTime submittedTo,
      OffsetDateTime completedFrom, OffsetDateTime completedTo, boolean overdue) {}

  private Filters criteria(String status, String q, Map<String, String> filters, Set<Long> scope) {
    String departments = filters.getOrDefault("departmentId", "");
    if (!departments.isBlank())
      scope = ticketRepository.departmentTree(TicketContractRepository.parseIds(departments));
    String categories = filters.getOrDefault("categoryId", "");
    String forms = filters.getOrDefault("formId", "");
    return new Filters(status == null || status.isBlank(), TicketContractRepository.statusList(Objects.toString(status, "")),
        pattern(q), categories.isBlank(), TicketContractRepository.parseIds(categories),
        forms.isBlank(), TicketContractRepository.parseIds(forms), scope == null, scope == null ? Set.of() : scope,
        start(filters.get("submittedFrom")), end(filters.get("submittedTo")),
        start(filters.get("completedFrom")), end(filters.get("completedTo")),
        Boolean.parseBoolean(filters.get("overdueOnly")));
  }

  private String pattern(String q) {
    return q == null || q.isBlank() ? "" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
  }

  private OffsetDateTime start(String date) {
    return date == null ? null : TicketContractRepository.vnStart(LocalDate.parse(date));
  }

  private OffsetDateTime end(String date) {
    return date == null ? null : TicketContractRepository.vnEndExclusive(LocalDate.parse(date));
  }

  private PageResult<Long> findPage(Long actor, boolean related, Set<Long> scope, int page, int size,
      String status, String q, String sort, Map<String, String> filters) {
    var criteria = criteria(status, q, filters, scope);
    String normalized = normalizeSort(sort, scope == null ? "createdAt,desc" : "submittedAt,desc");
    String[] parts = normalized.split(",");
    var order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]).and(Sort.by("id").descending());
    var result = searchRepository.findVisibleIds(actor, related, parts[0],
        criteria.allStatuses(), criteria.statuses(), criteria.pattern(), criteria.allCategories(),
        criteria.categories(), criteria.allForms(), criteria.forms(), criteria.allDepartments(),
        criteria.departments(), criteria.submittedFrom(), criteria.submittedTo(), criteria.completedFrom(),
        criteria.completedTo(), criteria.overdue(), OffsetDateTime.now(), PageRequest.of(page, size, order));
    return PageResult.of(result.getContent(), PageMeta.forPage(page, size, result.getTotalElements()).sort(normalized).build());
  }

  private String normalizeSort(String raw, String fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    String[] bits = raw.split(",", -1);
    if (bits.length != 2 || !Set.of("asc", "desc").contains(bits[1].toLowerCase(Locale.ROOT)))
      throw new BusinessException("MSG-58", "Tham số sort không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!Set.of("id", "ticketCode", "status", "priority", "submittedAt", "createdAt", "updatedAt", "completedAt").contains(bits[0]))
      throw new BusinessException("MSG-58", "Trường sort không được hỗ trợ", HttpStatus.BAD_REQUEST);
    return bits[0] + "," + bits[1].toLowerCase(Locale.ROOT);
  }

}

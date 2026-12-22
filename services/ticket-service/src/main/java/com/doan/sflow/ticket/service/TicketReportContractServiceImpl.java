package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketReportContractRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;

@Service
@RequiredArgsConstructor
public class TicketReportContractServiceImpl implements TicketReportContractService {
  private final TicketContractService tickets;
  private final TicketReportContractRepository reportRepository;
  private final TicketCatalogContractService catalog;
  private final TicketContractRepository ticketRepository;

  private final TenantPlanRepository tenantPlans;

  public Map<String, Object> reportDashboard(long actor) {
    return reportDashboard(actor, null);
  }

  public Map<String, Object> reportDashboard(long actor, Long selectedDepartmentId) {
    boolean canViewOwn = Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_OWN", actor));
    OffsetDateTime now = OffsetDateTime.now();
    Map<Long, TicketStep> firstPendingByTicket = new LinkedHashMap<>();
    for (TicketStep step : reportRepository.findPendingSteps()) {
      firstPendingByTicket.putIfAbsent(step.getTicketId(), step);
    }
    Map<Long, String> workflowStepNames = new HashMap<>();
    for (Map<String, Object> row : reportRepository.findWorkflowStepNames()) {
      workflowStepNames.put(idOf(row.get("id")), Objects.toString(row.get("name"), ""));
    }
    List<Map<String, Object>> mineAll = new ArrayList<>();
    int pending = 0;
    int overdueCount = 0;
    for (Map<String, Object> row : reportRepository.findDashboardTickets()) {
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
      Long running = reportRepository.countPendingSubmissions(actor);
      Long revisions = reportRepository.countRevisionRequests(actor);
      Long submitted = reportRepository.countSubmittedTickets(actor);
      List<Map<String, Object>> recent = reportRepository.findRecentSubmissions(actor);
      if (recent.size() > 5) recent = new ArrayList<>(recent.subList(0, 5));
      Map<String, Object> myTickets = new LinkedHashMap<>();
      myTickets.put("runningCount", running == null ? 0 : running);
      myTickets.put("revisionCount", revisions == null ? 0 : revisions);
      myTickets.put("submittedTotal", submitted == null ? 0 : submitted);
      myTickets.put("items", recent);
      dashboard.put("myTickets", myTickets);
    }
    if (Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_DEPT", actor))) {
      Map<String,Object> block = dashboardDepartment(actor, selectedDepartmentId);
      if (block != null) dashboard.put("department", block);
    } else if (selectedDepartmentId != null) throw new BusinessException("MSG-30", "Thiếu quyền TICKET_VIEW_DEPT", HttpStatus.FORBIDDEN);
    if (Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor))) dashboard.put("tenant", dashboardTenant());
    if (hasRole(actor, "TENANT_ADMIN")) {
      dashboard.put("configWarnings", dashboardConfigWarnings(actor));
    }
    if (Boolean.TRUE.equals(ticketRepository.hasPermission("REPORT_VIEW", actor)) && reportModuleEnabled()) dashboard.put("reportLinks", true);
    return dashboard;
  }

  private Map<String,Object> dashboardDepartment(long actor, Long selected) {
    List<Map<String,Object>> managed =
        reportRepository.findManagedDepartments(actor);
    if (managed.isEmpty()) {
      if (selected != null) throw new BusinessException("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
      return null;
    }
    long selectedId = selected == null ? ((Number) managed.getFirst().get("id")).longValue() : selected;
    Set<Long> allowedTree = ticketRepository.departmentTree(ticketRepository.findManagedDepartmentIds(actor));
    if (!allowedTree.contains(selectedId)) throw new BusinessException("MSG-30", "Bạn không quản lý đơn vị này", HttpStatus.FORBIDDEN);
    List<Map<String,Object>> departments = new ArrayList<>();
    for (Map<String,Object> root : managed) {
      long id = ((Number)root.get("id")).longValue();
      Set<Long> tree = ticketRepository.departmentTree(List.of(id));
      Long members = tree.isEmpty() ? 0L : reportRepository.countDepartmentUsers(tree);
      departments.add(Map.of("id", id, "name", root.get("name"), "memberCount", members == null ? 0 : members));
    }
    Set<Long> tree = ticketRepository.departmentTree(List.of(selectedId));
    if (tree.isEmpty()) tree = Set.of(selectedId);
    OffsetDateTime now = OffsetDateTime.now();
    OffsetDateTime monthStart = ticketRepository.currentDate().withDayOfMonth(1).atStartOfDay().atOffset(ZoneOffset.ofHours(7));
    Long running = reportRepository.countPendingDepartmentTickets(tree);
    Long overdue = reportRepository.countOverdueDepartmentTickets(tree, now);
    Long completed = reportRepository.countCompletedDepartmentTickets(tree, monthStart, monthStart.plusMonths(1));
    List<Map<String,Object>> overdueTickets = reportRepository.findOverdueDepartmentTickets(tree, now);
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
    Map<String,Object> quota = catalog.ticketQuota();
    Map<String,Object> result = new LinkedHashMap<>();
    Long users = reportRepository.countActiveUsers();
    // Giới hạn lấy từ repository DB master; số người dùng đếm trong DB tenant.
    TenantPlan plan = tenantPlans.findByTenantCode(com.doan.sflow.tenancy.TenantContext.current());
    Map<String,Object> userMetric = new LinkedHashMap<>();
    userMetric.put("used", users == null ? 0 : users);
    userMetric.put("limit", plan.getMaxUsers());
    result.put("users", userMetric);
    result.put("departmentCount", reportRepository.countDepartments());
    Map<String,Object> ticketMetric = new LinkedHashMap<>();
    ticketMetric.put("used", quota.get("used"));
    ticketMetric.put("limit", quota.get("limit"));
    result.put("ticketsThisMonth", ticketMetric);
    result.put("publishedForms", reportRepository.countPublishedForms());
    return result;
  }

  private Map<String,Object> dashboardConfigWarnings(long actor) {
    Map<String,Object> result = new LinkedHashMap<>();
    result.put("unresolvedTickets", reportRepository.findConfigurationWarnings(actor));
    result.put("workflowsMissingRule", reportRepository.findUnassignedSteps());
    Map<String,Object> quota = catalog.ticketQuota(); Object limit = quota.get("limit"); long used = ((Number)quota.get("used")).longValue();
    List<Map<String,Object>> exceeded = limit instanceof Number n && used > n.longValue()
        ? List.of(Map.<String,Object>of("key","maxTicketsPerMonth","used",used,"limit",n.longValue()))
        : List.of();
    result.put("quotaExceeded", exceeded);
    result.put("setup", List.of(
        Map.of("key","levels","done",reportRepository.countOrgLevels() > 1),
        Map.of("key","departments","done",reportRepository.countAllDepartments() > 1),
        Map.of("key","positions","done",reportRepository.countPositions() > 0),
        Map.of("key","forms","done",reportRepository.countAllPublishedForms() > 0),
        Map.of("key","workflows","done",reportRepository.countPublishedWorkflows() > 0),
        Map.of("key","users","done",reportRepository.countAllActiveUsers() > 1)));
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
    if (!reportModuleEnabled()) throw new BusinessException("MSG-30", "Gói dịch vụ chưa bật mô-đun báo cáo", HttpStatus.FORBIDDEN);
    validateReportDates(filters);
    boolean all = Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor));
    String departmentIds = filters.get("departmentId");
    if (!all) tickets.validateDepartmentScope(actor, departmentIds);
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
    List<Map<String,Object>> categories = reportRepository.findReportCategories();
    List<Map<String,Object>> forms = reportRepository.findReportForms();
    return Map.of("scope", all ? "ALL" : "DEPARTMENT", "total", (long) rows.size(),
        "byStatus", byStatus, "byDepartment", byDepartment, "byCategory", byCategory,
        "byForm", byForm, "options", Map.of("categories", categories, "forms", forms));
  }

  private List<Map<String, Object>> reportRows(long actor, Map<String, String> filters, boolean all) {
    Set<Long> managed = ticketRepository.departmentTree(ticketRepository.findManagedDepartmentIds(actor));
    if (!all && managed.isEmpty()) return List.of();
    var departmentIds = TicketContractRepository.parseIds(filters.get("departmentId"));
    if (!filters.getOrDefault("departmentId", "").isBlank()) {
      var scope = ticketRepository.departmentTree(departmentIds);
      if (!all) scope.retainAll(managed);
      if (scope.isEmpty()) return List.of();
      managed = scope;
      all = false;
    }
    var statuses = TicketContractRepository.statusList(filters.getOrDefault("status", ""));
    var categories = TicketContractRepository.parseIds(filters.get("categoryId"));
    String codes = filters.get("formCode");
    List<String> forms = codes == null || codes.isBlank() ? List.of() : Arrays.asList(codes.split(","));
    String from = filters.get("from");
    String to = filters.get("to");
    return reportRepository.findReportRows(all, managed, filters.getOrDefault("status", "").isBlank(), statuses,
        from == null ? null : TicketContractRepository.vnStart(LocalDate.parse(from)),
        to == null ? null : TicketContractRepository.vnEndExclusive(LocalDate.parse(to)),
        filters.getOrDefault("categoryId", "").isBlank(), categories, codes == null || codes.isBlank(), forms);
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
    List<Map<String, Object>> rows = reportRows(actor, filters, Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor)));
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

  private void validateReportDates(Map<String, String> filters) {
    try {
      java.time.LocalDate from = java.time.LocalDate.parse(filters.get("from"));
      java.time.LocalDate to = java.time.LocalDate.parse(filters.get("to"));
      if (to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 366)
        throw new IllegalArgumentException();
    } catch (Exception ex) {
      throw new BusinessException("MSG-58", "Khoảng ngày báo cáo không hợp lệ (tối đa 12 tháng)", HttpStatus.BAD_REQUEST);
    }
  }

  private void requireReportScope(long actor, boolean requireView) {
    if (requireView && !Boolean.TRUE.equals(ticketRepository.hasPermission("REPORT_VIEW", actor)))
      throw new BusinessException("MSG-30", "Thiếu quyền REPORT_VIEW", HttpStatus.FORBIDDEN);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("REPORT_EXPORT", actor)) && !requireView)
      throw new BusinessException("MSG-30", "Thiếu quyền REPORT_EXPORT", HttpStatus.FORBIDDEN);
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_ALL", actor)) && !Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_VIEW_DEPT", actor)))
      throw new BusinessException("MSG-30", "Cần quyền xem toàn bộ đơn hoặc đơn vị", HttpStatus.FORBIDDEN);
  }

  private boolean hasRole(long actor, String roleName) {
    Boolean allowed = ticketRepository.hasRole(roleName, actor);
    return Boolean.TRUE.equals(allowed);
  }
}

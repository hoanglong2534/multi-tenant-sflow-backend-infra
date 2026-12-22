package com.doan.sflow.ticket.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.ticket.service.TicketReportContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class TicketReportContractController {
  private final TicketReportContractService service;

  @GetMapping("/api/reports/dashboard")
  @Operation(
      operationId = "ep_10_06",
      summary = "Bảng điều khiển tenant — khối cộng dồn theo quyền",
      description =
          "EP-10-06 · Quyền: AUTH · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`,"
              + " `TICKET_VIEW_ALL`, `REPORT_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> reportDashboard(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    String rawDepartment = queryParameters.getFirst("departmentId");
    Long departmentId = null;
    if (rawDepartment != null) {
      try { departmentId = Long.valueOf(rawDepartment); }
      catch (NumberFormatException ex) { throw new BusinessException("MSG-58", "departmentId không hợp lệ", HttpStatus.BAD_REQUEST); }
    }
    return ApiResponse.ok(service.reportDashboard(TicketRequestParams.currentUser(), departmentId));
  }

  @GetMapping("/api/reports/tickets")
  @Operation(
      operationId = "ep_10_07",
      summary = "Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái",
      description =
          "EP-10-07 · Quyền: `REPORT_VIEW` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> reportTickets(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.reportTickets(TicketRequestParams.currentUser(), reportFilters(queryParameters)));
  }

  @GetMapping("/api/reports/tickets/export")
  @Operation(
      operationId = "ep_10_08",
      summary = "Xuất báo cáo đơn — 4 trang tính",
      description =
          "EP-10-08 · Quyền: `REPORT_EXPORT` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> exportTicketReport(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes = service.exportTicketReport(TicketRequestParams.currentUser(), reportFilters(queryParameters));
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ticket-report.xlsx\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(bytes);
  }

  private Map<String, String> reportFilters(MultiValueMap<String, String> params) {
    Map<String, String> filters = new java.util.LinkedHashMap<>();
    for (String key : List.of("from", "to", "status", "departmentId", "categoryId", "formCode")) {
      String value = TicketRequestParams.joined(params, key);
      if (value != null) filters.put(key, value);
    }
    return filters;
  }
}

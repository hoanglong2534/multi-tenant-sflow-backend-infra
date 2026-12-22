package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.service.TicketContractService;
import com.doan.sflow.ticket.service.TicketSearchContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
public class TicketSearchContractController {
  private final TicketSearchContractService service;
  private final TicketContractService tickets;

  @GetMapping("/api/tickets/mine")
  @Operation(
      operationId = "ep_08_09",
      summary = "Đơn tôi gửi, kể cả nháp",
      description = "EP-08-09 · Quyền: `TICKET_VIEW_OWN` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> mine(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = TicketRequestParams.parseInt(queryParameters, "page", 0), size = TicketRequestParams.parseInt(queryParameters, "size", 20);
    PageResult<Map<String, Object>> result =
        service.mine(
            Long.parseLong(jwt.getSubject()),
            page,
            size,
            TicketRequestParams.joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @GetMapping("/api/tickets/assigned")
  @Operation(
      operationId = "ep_08_10",
      summary = "Việc chờ tôi xử lý",
      description = "EP-08-10 · Quyền: AUTH ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> assigned(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = TicketRequestParams.parseInt(queryParameters, "page", 0), size = TicketRequestParams.parseInt(queryParameters, "size", 20);
    PageResult<Map<String, Object>> result =
        service.assigned(
            TicketRequestParams.currentUser(),
            page,
            size,
            TicketRequestParams.joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @GetMapping("/api/tickets/related")
  @Operation(
      operationId = "ep_08_11",
      summary = "Đơn liên quan tới tôi — tôi gửi hoặc từng xử lý",
      description = "EP-08-11 · Quyền: AUTH ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> related(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = TicketRequestParams.parseInt(queryParameters, "page", 0), size = TicketRequestParams.parseInt(queryParameters, "size", 20);
    PageResult<Map<String, Object>> result =
        service.related(
            TicketRequestParams.currentUser(),
            page,
            size,
            TicketRequestParams.joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @GetMapping("/api/tickets/department")
  @Operation(
      operationId = "ep_08_12",
      summary = "Đơn của đơn vị tôi phụ trách",
      description = "EP-08-12 · Quyền: `TICKET_VIEW_DEPT` ⚙ DEPT_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> department(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    PageResult<Map<String, Object>> result =
        service.department(
            TicketRequestParams.currentUser(),
            TicketRequestParams.parseInt(queryParameters, "page", 0),
            TicketRequestParams.parseInt(queryParameters, "size", 20),
            TicketRequestParams.joined(queryParameters, "status"),
            queryParameters.getFirst("q"), TicketRequestParams.joined(queryParameters, "departmentId"),
            queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @GetMapping("/api/tickets/export")
  @Operation(
      operationId = "ep_08_13",
      summary = "Xuất danh sách đơn đúng tab và bộ lọc",
      description =
          "EP-08-13 · Quyền: `REPORT_EXPORT` · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`,"
              + " `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> exportTickets(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes =
        service.exportTickets(
            TicketRequestParams.currentUser(),
            queryParameters.getFirst("scope"),
            TicketRequestParams.joined(queryParameters, "status"),
            queryParameters.getFirst("q"),
            queryParameters.getFirst("sort"),
            ticketFilters(queryParameters, true));
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"don-tu.xlsx\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(bytes);
  }

  @GetMapping("/api/tickets/{id}")
  @Operation(
      operationId = "ep_08_14",
      summary = "Chi tiết đơn — dữ liệu, bước, tệp, hành động được phép",
      description =
          "EP-08-14 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> get(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(tickets.get(Long.parseLong(id), Long.parseLong(jwt.getSubject())));
  }

  @GetMapping("/api/tickets/{id}/timeline")
  @Operation(
      operationId = "ep_08_15",
      summary = "Dòng thời gian theo vòng nộp",
      description =
          "EP-08-15 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> timeline(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.timeline(Long.parseLong(id), Long.parseLong(jwt.getSubject())));
  }

  private Map<String,String> ticketFilters(MultiValueMap<String,String> params, boolean includeDepartment) {
    Map<String,String> filters = new java.util.LinkedHashMap<>();
    for (String key : List.of("categoryId","formId","submittedFrom","submittedTo","overdueOnly","completedFrom","completedTo","delegationId","awaitingMyAssignment")) {
      String value = TicketRequestParams.joined(params, key); if (value != null) filters.put(key, value);
    }
    if (includeDepartment && TicketRequestParams.joined(params,"departmentId") != null) filters.put("departmentId", TicketRequestParams.joined(params,"departmentId"));
    return filters;
  }
}

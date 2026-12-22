package com.doan.sflow.ticket.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.service.TicketQueueContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class TicketQueueContractController {
  private final TicketQueueContractService service;

  @GetMapping("/api/tickets/queue")
  @Operation(
      operationId = "ep_08_28",
      summary = "Hàng đợi việc chung tôi thuộc nhóm ứng viên",
      description = "EP-08-28 · Quyền: `TICKET_PROCESS` ⚙ CANDIDATE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> queue(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    String nearDue = queryParameters.getFirst("nearDueOnly");
    if (nearDue != null && !Set.of("true", "false").contains(nearDue.toLowerCase(Locale.ROOT)))
      throw new BusinessException(
          "MSG-58", "Bộ lọc nearDueOnly chỉ nhận true hoặc false", HttpStatus.BAD_REQUEST);
    PageResult<Map<String, Object>> result =
        service.queue(
            TicketRequestParams.currentUser(),
            TicketRequestParams.parseInt(queryParameters, "page", 0),
            TicketRequestParams.parseInt(queryParameters, "size", 20),
            parseIds(queryParameters, "departmentId"),
            parseIds(queryParameters, "formId"),
            Boolean.parseBoolean(nearDue));
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @PostMapping("/api/tickets/{id}/claim")
  @Operation(
      operationId = "ep_08_29",
      summary = "Nhận việc từ hàng đợi chung — khoá dòng",
      description = "EP-08-29 · Quyền: `TICKET_PROCESS` ⚙ CANDIDATE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> claim(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.claim(Long.parseLong(id), TicketRequestParams.currentUser()));
  }

  @PostMapping("/api/tickets/{id}/release")
  @Operation(
      operationId = "ep_08_30",
      summary = "Trả việc về hàng đợi khi chưa xử lý",
      description = "EP-08-30 · Quyền: `TICKET_PROCESS` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> release(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.release(Long.parseLong(id), TicketRequestParams.currentUser()));
  }

  private Set<Long> parseIds(MultiValueMap<String, String> params, String key) {
    String joined = TicketRequestParams.joined(params, key);
    if (joined == null) return Set.of();
    Set<Long> ids = new LinkedHashSet<>();
    try {
      for (String value : joined.split(",")) {
        String trimmed = value.trim();
        if (!trimmed.isEmpty()) ids.add(Long.valueOf(trimmed));
      }
    } catch (NumberFormatException ex) {
      throw new BusinessException(
          "MSG-58", "Tham số " + key + " không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    return ids;
  }
}

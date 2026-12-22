package com.doan.sflow.ticket.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.service.NotificationContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class NotificationContractController {
  private final NotificationContractService service;

  @GetMapping("/api/notifications")
  @Operation(
      operationId = "ep_09_01",
      summary = "Danh sách thông báo của chính mình",
      description = "EP-09-01 · Quyền: AUTH ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Trang thông báo của người gọi")
  public ApiResponse<List<Map<String, Object>>> notifications(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = TicketRequestParams.parseInt(queryParameters, "page", 0), size = TicketRequestParams.parseInt(queryParameters, "size", 20);
    Boolean read = parseOptionalBoolean(queryParameters.getFirst("read"));
    PageResult<Map<String, Object>> result =
        service.notifications(TicketRequestParams.currentUser(), page, size, queryParameters.get("type"), read);
    return ApiResponse.ok(result.getData(), result.getMeta());
  }

  @GetMapping("/api/notifications/unread-count")
  @Operation(
      operationId = "ep_09_02",
      summary = "Số thông báo chưa đọc — trình duyệt hỏi mỗi 60 giây",
      description = "EP-09-02 · Quyền: AUTH ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Số thông báo chưa đọc")
  public ApiResponse<Map<String, Object>> unreadCount(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("unread", service.unreadCount(TicketRequestParams.currentUser())));
  }

  @PatchMapping("/api/notifications/{id}/read")
  @Operation(
      operationId = "ep_09_03",
      summary = "Đánh dấu một thông báo đã đọc",
      description = "EP-09-03 · Quyền: AUTH ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Thông báo đã đọc")
  public ApiResponse<Map<String, Object>> markNotificationRead(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.markNotificationRead(Long.parseLong(id), TicketRequestParams.currentUser()));
  }

  @PostMapping("/api/notifications/read-all")
  @Operation(
      operationId = "ep_09_04",
      summary = "Đánh dấu tất cả đã đọc",
      description = "EP-09-04 · Quyền: AUTH ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Số thông báo vừa được cập nhật")
  public ApiResponse<Map<String, Object>> markAllNotificationsRead(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(Map.of("updated", service.markAllNotificationsRead(TicketRequestParams.currentUser())));
  }

  private Boolean parseOptionalBoolean(String value) {
    if (value == null) return null;
    if ("true".equalsIgnoreCase(value)) return true;
    if ("false".equalsIgnoreCase(value)) return false;
    throw new BusinessException(
        "MSG-58", "Bộ lọc read chỉ nhận true hoặc false", HttpStatus.BAD_REQUEST);
  }
}

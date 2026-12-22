package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.ticket.service.TicketContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class TicketActionContractController {
  private final TicketContractService service;

  @PostMapping("/api/tickets")
  @Operation(
      operationId = "ep_08_03",
      summary = "Lưu nháp đơn mới — không kiểm ràng buộc đầy đủ",
      description = "EP-08-03 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public org.springframework.http.ResponseEntity<ApiResponse<Map<String, Object>>> create(
      @AuthenticationPrincipal Jwt jwt,
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> created =
        service.create(Long.parseLong(jwt.getSubject()), request == null ? Map.of() : request);
    return org.springframework.http.ResponseEntity.created(
            java.net.URI.create("/api/tickets/" + created.get("id")))
        .body(ApiResponse.ok(created));
  }

  @PutMapping("/api/tickets/{id}")
  @Operation(
      operationId = "ep_08_04",
      summary = "Sửa nháp, hoặc lưu nháp khi đang hiệu chỉnh",
      description = "EP-08-04 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> update(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.update(Long.parseLong(id), Long.parseLong(jwt.getSubject()), request));
  }

  @DeleteMapping("/api/tickets/{id}")
  @Operation(
      operationId = "ep_08_05",
      summary = "Xoá đơn nháp",
      description = "EP-08-05 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> delete(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    service.delete(Long.parseLong(id), Long.parseLong(jwt.getSubject()));
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/tickets/{id}/submit")
  @Operation(
      operationId = "ep_08_07",
      summary = "Gửi đơn — mã đơn, danh sách bước, phân công bước đầu",
      description = "EP-08-07 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> submit(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.submit(Long.parseLong(id), Long.parseLong(jwt.getSubject()), request == null ? Map.of() : request));
  }

  @PostMapping("/api/tickets/{id}/approve")
  @Operation(
      operationId = "ep_08_16",
      summary = "Duyệt hoặc hoàn tất bước, chuyển bước kế",
      description = "EP-08-16 · Quyền: `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> approve(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.action(
            Long.parseLong(id),
            Long.parseLong(jwt.getSubject()),
            "APPROVED",
            request == null ? null : (String) request.get("comment")));
  }

  @PostMapping("/api/tickets/{id}/reject")
  @Operation(
      operationId = "ep_08_17",
      summary = "Từ chối — kết thúc đơn ngay",
      description = "EP-08-17 · Quyền: `TICKET_APPROVE` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> reject(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.action(
            Long.parseLong(id),
            Long.parseLong(jwt.getSubject()),
            "REJECTED",
            request == null ? null : (String) request.get("comment")));
  }

  @PostMapping("/api/tickets/{id}/request-revision")
  @Operation(
      operationId = "ep_08_18",
      summary = "Yêu cầu hiệu chỉnh — lần thứ 4 tự chuyển Bị từ chối",
      description = "EP-08-18 · Quyền: `TICKET_APPROVE` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> requestRevision(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.action(
            Long.parseLong(id),
            Long.parseLong(jwt.getSubject()),
            "REVISION_REQUESTED",
            request == null ? null : (String) request.get("comment")));
  }

  @GetMapping("/api/tickets/{id}/forward-candidates")
  @Operation(
      operationId = "ep_08_19",
      summary = "Người nhận chuyển tiếp thoả cả ba ràng buộc",
      description = "EP-08-19 · Quyền: `TICKET_FORWARD` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> forwardCandidates(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        service.forwardCandidates(
            Long.parseLong(id),
            TicketRequestParams.currentUser(),
            Objects.toString(queryParameters.getFirst("mode"), "ANY"),
            queryParameters.getFirst("q")));
  }

  @PostMapping("/api/tickets/{id}/forward")
  @Operation(
      operationId = "ep_08_20",
      summary = "Chuyển tiếp hoặc trình cấp trên — chèn bước mới",
      description = "EP-08-20 · Quyền: `TICKET_FORWARD` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> forward(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.forward(Long.parseLong(id), TicketRequestParams.currentUser(), request == null ? Map.of() : request));
  }

  @GetMapping("/api/tickets/{id}/reassign-candidates")
  @Operation(
      operationId = "ep_08_21",
      summary = "Người nhận ghi đè — trong đơn vị mình phụ trách, kèm số việc đang tồn",
      description = "EP-08-21 · Quyền: `TICKET_REASSIGN` ⚙ HOLDER_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> reassignCandidates(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        service.reassignCandidates(
            Long.parseLong(id), TicketRequestParams.currentUser(), queryParameters.getFirst("q")));
  }

  @PostMapping("/api/tickets/{id}/reassign")
  @Operation(
      operationId = "ep_08_22",
      summary = "Ghi đè người xử lý",
      description = "EP-08-22 · Quyền: `TICKET_REASSIGN` ⚙ HOLDER_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> reassign(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.reassign(Long.parseLong(id), TicketRequestParams.currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping("/api/tickets/{id}/recall")
  @Operation(
      operationId = "ep_08_23",
      summary = "Thu hồi đơn chưa bước nào được xử lý",
      description = "EP-08-23 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> recall(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.recall(Long.parseLong(id), TicketRequestParams.currentUser()));
  }

  @PostMapping("/api/tickets/{id}/resubmit")
  @Operation(
      operationId = "ep_08_27",
      summary = "Gửi lại sau hiệu chỉnh — quay đúng bước đã yêu cầu",
      description = "EP-08-27 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> resubmit(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.resubmit(Long.parseLong(id), TicketRequestParams.currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping("/api/tickets/{id}/cancel")
  @Operation(
      operationId = "ep_08_46",
      summary = "Người gửi tự huỷ đơn đang chờ hiệu chỉnh",
      description = "EP-08-46 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> cancelRevision(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.cancelRevision(Long.parseLong(id), TicketRequestParams.currentUser()));
  }
}

package com.doan.sflow.ticket.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.ticket.service.DelegationService;
import com.doan.sflow.ticket.service.TicketApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
public class AdditionalTicketContractController {
  private final TicketApplicationService service;
  private final DelegationService delegations;

  public AdditionalTicketContractController(
      TicketApplicationService service, DelegationService delegations) {
    this.service = service;
    this.delegations = delegations;
  }

  @GetMapping("/internal/storage/ticket-attachments")
  @Operation(operationId = "internal_ticket_attachment_storage", summary = "Dung lượng tệp đính kèm đơn")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> internalTicketAttachmentStorage() {
    return ApiResponse.ok(service.internalTicketAttachmentStorage());
  }

  @GetMapping("/api/notifications")
  @Operation(
      operationId = "ep_09_01",
      summary = "Danh sách thông báo của chính mình",
      description = "EP-09-01 · Quyền: AUTH ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Trang thông báo của người gọi")
  public ApiResponse<List<Map<String, Object>>> ep_09_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = parseInt(queryParameters, "page", 0), size = parseInt(queryParameters, "size", 20);
    Boolean read = parseOptionalBoolean(queryParameters.getFirst("read"));
    Map<String, Object> result =
        service.notifications(currentUser(), page, size, queryParameters.get("type"), read);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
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
  public ApiResponse<Map<String, Object>> ep_09_02(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("unread", service.unreadCount(currentUser())));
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
  public ApiResponse<Map<String, Object>> ep_09_03(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.markNotificationRead(Long.parseLong(id), currentUser()));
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
  public ApiResponse<Map<String, Object>> ep_09_04(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(Map.of("updated", service.markAllNotificationsRead(currentUser())));
  }

  @GetMapping("/api/tickets/form-catalog")
  @Operation(
      operationId = "ep_08_01",
      summary = "Mẫu đơn người dùng được gửi — phiên bản đã xuất bản mới nhất",
      description = "EP-08-01 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    List<Map<String, Object>> groups = service.formCatalog(
        currentUser(), queryParameters.getFirst("q"),
        queryParameters.getFirst("categoryId") == null ? null : Long.valueOf(queryParameters.getFirst("categoryId")));
    PageMeta meta = PageMeta.builder().page(0).size(groups.size()).totalElements(groups.size())
        .totalPages(groups.isEmpty() ? 0 : 1).quota(service.ticketQuota()).build();
    return ApiResponse.ok(groups, meta);
  }

  @GetMapping("/api/tickets/form-catalog/{formId}")
  @Operation(
      operationId = "ep_08_02",
      summary = "Cấu trúc mẫu đơn để soạn — trường và ràng buộc",
      description = "EP-08-02 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_02(
      @PathVariable("formId") String formId,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.formCatalogDetail(Long.parseLong(formId), currentUser()));
  }

  @PostMapping("/api/tickets")
  @Operation(
      operationId = "ep_08_03",
      summary = "Lưu nháp đơn mới — không kiểm ràng buộc đầy đủ",
      description = "EP-08-03 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public org.springframework.http.ResponseEntity<ApiResponse<Map<String, Object>>> ep_08_03(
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
  public ApiResponse<Map<String, Object>> ep_08_04(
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
  public ApiResponse<Map<String, Object>> ep_08_05(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    service.delete(Long.parseLong(id), Long.parseLong(jwt.getSubject()));
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/tickets/path-preview")
  @Operation(
      operationId = "ep_08_06",
      summary = "Xem trước các bước sẽ sinh với dữ liệu đang nhập — không ghi",
      description = "EP-08-06 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_06(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        Map.of("steps", service.pathPreview(currentUser(), request == null ? Map.of() : request)));
  }

  @PostMapping("/api/tickets/{id}/submit")
  @Operation(
      operationId = "ep_08_07",
      summary = "Gửi đơn — mã đơn, danh sách bước, phân công bước đầu",
      description = "EP-08-07 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_07(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.submit(Long.parseLong(id), Long.parseLong(jwt.getSubject()), request == null ? Map.of() : request));
  }

  @GetMapping("/api/tickets/mine")
  @Operation(
      operationId = "ep_08_09",
      summary = "Đơn tôi gửi, kể cả nháp",
      description = "EP-08-09 · Quyền: `TICKET_VIEW_OWN` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_09(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = parseInt(queryParameters, "page", 0), size = parseInt(queryParameters, "size", 20);
    Map<String, Object> result =
        service.mine(
            Long.parseLong(jwt.getSubject()),
            page,
            size,
            joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/tickets/assigned")
  @Operation(
      operationId = "ep_08_10",
      summary = "Việc chờ tôi xử lý",
      description = "EP-08-10 · Quyền: AUTH ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_10(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = parseInt(queryParameters, "page", 0), size = parseInt(queryParameters, "size", 20);
    Map<String, Object> result =
        service.assigned(
            currentUser(),
            page,
            size,
            joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/tickets/related")
  @Operation(
      operationId = "ep_08_11",
      summary = "Đơn liên quan tới tôi — tôi gửi hoặc từng xử lý",
      description = "EP-08-11 · Quyền: AUTH ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_11(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int page = parseInt(queryParameters, "page", 0), size = parseInt(queryParameters, "size", 20);
    Map<String, Object> result =
        service.related(
            currentUser(),
            page,
            size,
            joined(queryParameters, "status"),
            queryParameters.getFirst("q"), queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/tickets/department")
  @Operation(
      operationId = "ep_08_12",
      summary = "Đơn của đơn vị tôi phụ trách",
      description = "EP-08-12 · Quyền: `TICKET_VIEW_DEPT` ⚙ DEPT_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_12(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result =
        service.department(
            currentUser(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            joined(queryParameters, "status"),
            queryParameters.getFirst("q"), joined(queryParameters, "departmentId"),
            queryParameters.getFirst("sort"), ticketFilters(queryParameters, false));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/tickets/export")
  @Operation(
      operationId = "ep_08_13",
      summary = "Xuất danh sách đơn đúng tab và bộ lọc",
      description =
          "EP-08-13 · Quyền: `REPORT_EXPORT` · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`,"
              + " `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_13(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        service.export(
            currentUser(), joined(queryParameters, "status"), queryParameters.getFirst("q")));
  }

  @GetMapping("/api/tickets/{id}")
  @Operation(
      operationId = "ep_08_14",
      summary = "Chi tiết đơn — dữ liệu, bước, tệp, hành động được phép",
      description =
          "EP-08-14 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_14(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.get(Long.parseLong(id), Long.parseLong(jwt.getSubject())));
  }

  @GetMapping("/api/tickets/{id}/timeline")
  @Operation(
      operationId = "ep_08_15",
      summary = "Dòng thời gian theo vòng nộp",
      description =
          "EP-08-15 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_15(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of("timeline", service.timeline(Long.parseLong(id), Long.parseLong(jwt.getSubject()))));
  }

  @PostMapping("/api/tickets/{id}/approve")
  @Operation(
      operationId = "ep_08_16",
      summary = "Duyệt hoặc hoàn tất bước, chuyển bước kế",
      description = "EP-08-16 · Quyền: `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_16(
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
  public ApiResponse<Map<String, Object>> ep_08_17(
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
  public ApiResponse<Map<String, Object>> ep_08_18(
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
  public ApiResponse<Map<String, Object>> ep_08_19(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of(
            "candidates",
            service.forwardCandidates(
                Long.parseLong(id),
                currentUser(),
                Objects.toString(queryParameters.getFirst("mode"), "ANY"),
                queryParameters.getFirst("q"))));
  }

  @PostMapping("/api/tickets/{id}/forward")
  @Operation(
      operationId = "ep_08_20",
      summary = "Chuyển tiếp hoặc trình cấp trên — chèn bước mới",
      description = "EP-08-20 · Quyền: `TICKET_FORWARD` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_20(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.forward(Long.parseLong(id), currentUser(), request == null ? Map.of() : request));
  }

  @GetMapping("/api/tickets/{id}/reassign-candidates")
  @Operation(
      operationId = "ep_08_21",
      summary = "Người nhận ghi đè — trong đơn vị mình phụ trách, kèm số việc đang tồn",
      description = "EP-08-21 · Quyền: `TICKET_REASSIGN` ⚙ HOLDER_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_21(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of(
            "candidates",
            service.reassignCandidates(
                Long.parseLong(id), currentUser(), queryParameters.getFirst("q"))));
  }

  @PostMapping("/api/tickets/{id}/reassign")
  @Operation(
      operationId = "ep_08_22",
      summary = "Ghi đè người xử lý",
      description = "EP-08-22 · Quyền: `TICKET_REASSIGN` ⚙ HOLDER_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_22(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.reassign(Long.parseLong(id), currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping("/api/tickets/{id}/recall")
  @Operation(
      operationId = "ep_08_23",
      summary = "Thu hồi đơn chưa bước nào được xử lý",
      description = "EP-08-23 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_23(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.recall(Long.parseLong(id), currentUser()));
  }

  @PostMapping("/api/tickets/{id}/cancel-requests")
  @Operation(
      operationId = "ep_08_24",
      summary = "Đề nghị huỷ đơn đã qua ít nhất một bước",
      description = "EP-08-24 · Quyền: `TICKET_CANCEL` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_24(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.requestCancel(
            Long.parseLong(id),
            currentUser(),
            request == null ? null : (String) request.get("reason")));
  }

  @GetMapping("/api/tickets/{id}/transfer-candidates")
  @Operation(
      operationId = "ep_08_25",
      summary = "Người trong cùng đơn vị để đề xuất nhận việc",
      description = "EP-08-25 · Quyền: AUTH ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_25(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of(
            "candidates",
            service.transferCandidates(
                Long.parseLong(id), currentUser(), queryParameters.getFirst("q"))));
  }

  @PostMapping("/api/tickets/{id}/transfer-requests")
  @Operation(
      operationId = "ep_08_26",
      summary = "Xin chuyển việc được giao",
      description = "EP-08-26 · Quyền: AUTH ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_26(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    Object raw = request == null ? null : request.get("proposedUserId");
    Long target = raw instanceof Number n ? n.longValue() : null;
    return ApiResponse.ok(
        service.requestTransfer(
            Long.parseLong(id),
            currentUser(),
            target,
            request == null ? null : (String) request.get("reason")));
  }

  @PostMapping("/api/tickets/{id}/resubmit")
  @Operation(
      operationId = "ep_08_27",
      summary = "Gửi lại sau hiệu chỉnh — quay đúng bước đã yêu cầu",
      description = "EP-08-27 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_27(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.resubmit(Long.parseLong(id), currentUser(), request == null ? Map.of() : request));
  }

  @GetMapping("/api/tickets/queue")
  @Operation(
      operationId = "ep_08_28",
      summary = "Hàng đợi việc chung tôi thuộc nhóm ứng viên",
      description = "EP-08-28 · Quyền: `TICKET_PROCESS` ⚙ CANDIDATE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_28(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Long form =
        queryParameters.getFirst("formId") == null
            ? null
            : Long.parseLong(queryParameters.getFirst("formId"));
    Map<String, Object> result =
        service.queue(
            currentUser(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            form);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @PostMapping("/api/tickets/{id}/claim")
  @Operation(
      operationId = "ep_08_29",
      summary = "Nhận việc từ hàng đợi chung — khoá dòng",
      description = "EP-08-29 · Quyền: `TICKET_PROCESS` ⚙ CANDIDATE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_29(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.claim(Long.parseLong(id), currentUser()));
  }

  @PostMapping("/api/tickets/{id}/release")
  @Operation(
      operationId = "ep_08_30",
      summary = "Trả việc về hàng đợi khi chưa xử lý",
      description = "EP-08-30 · Quyền: `TICKET_PROCESS` ⚙ ASSIGNEE")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_30(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.release(Long.parseLong(id), currentUser()));
  }

  @GetMapping("/api/tickets/transfer-requests")
  @Operation(
      operationId = "ep_08_31",
      summary = "Đề nghị chuyển việc chờ tôi quyết định",
      description = "EP-08-31 · Quyền: `TICKET_REASSIGN` ⚙ DEPT_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_31(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    List<Map<String, Object>> rows = service.transferRequests(currentUser(), normalizeRequestStatus(queryParameters.getFirst("status")));
    return page(rows, queryParameters);
  }

  @PostMapping("/api/tickets/transfer-requests/{id}/approve")
  @Operation(
      operationId = "ep_08_32",
      summary = "Chấp thuận chuyển việc — một giao dịch",
      description = "EP-08-32 · Quyền: `TICKET_REASSIGN` ⚙ DEPT_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_32(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    Object raw = request == null ? null : request.get("toUserId");
    Long assigned = raw instanceof Number n ? n.longValue() : null;
    return ApiResponse.ok(
        service.decideTransfer(
            Long.parseLong(id),
            currentUser(),
            assigned,
            request == null ? null : (String) request.get("note"),
            true));
  }

  @PostMapping("/api/tickets/transfer-requests/{id}/reject")
  @Operation(
      operationId = "ep_08_33",
      summary = "Từ chối đề nghị chuyển việc kèm lý do",
      description = "EP-08-33 · Quyền: `TICKET_REASSIGN` ⚙ DEPT_MANAGER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_33(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.decideTransfer(
            Long.parseLong(id),
            currentUser(),
            null,
            request == null ? null : (String) request.get("reason"),
            false));
  }

  @GetMapping("/api/tickets/cancel-requests")
  @Operation(
      operationId = "ep_08_34",
      summary = "Đề nghị huỷ đơn chờ tôi quyết định",
      description = "EP-08-34 · Quyền: `TICKET_CANCEL` ⚙ HOLDER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_08_34(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    List<Map<String, Object>> rows = service.cancelRequests(currentUser(), normalizeRequestStatus(queryParameters.getFirst("status")));
    return page(rows, queryParameters);
  }

  @PostMapping("/api/tickets/cancel-requests/{id}/approve")
  @Operation(
      operationId = "ep_08_35",
      summary = "Chấp thuận huỷ đơn — các bước còn lại bỏ qua",
      description = "EP-08-35 · Quyền: `TICKET_CANCEL` ⚙ HOLDER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_35(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.decideCancel(
            Long.parseLong(id),
            currentUser(),
            true,
            request == null ? null : (String) request.get("note")));
  }

  @PostMapping("/api/tickets/cancel-requests/{id}/reject")
  @Operation(
      operationId = "ep_08_36",
      summary = "Từ chối đề nghị huỷ kèm lý do — đơn chạy tiếp",
      description = "EP-08-36 · Quyền: `TICKET_CANCEL` ⚙ HOLDER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_36(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.decideCancel(
            Long.parseLong(id),
            currentUser(),
            false,
            request == null ? null : (String) request.get("reason")));
  }

  @GetMapping("/api/tickets/delegations")
  @Operation(
      operationId = "ep_08_37",
      summary = "Uỷ quyền tôi đã khai",
      description = "EP-08-37 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Các ủy quyền của người gọi")
  public ApiResponse<Map<String, Object>> ep_08_37(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(delegations.overview(currentUser(), queryParameters.getFirst("state")));
  }

  @GetMapping("/api/tickets/delegations/candidates")
  @Operation(
      operationId = "ep_08_38",
      summary = "Người được uỷ quyền khả dĩ",
      description = "EP-08-38 · Quyền: `DELEGATION_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Người dùng có thể nhận ủy quyền")
  public ApiResponse<Map<String, Object>> ep_08_38(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of("candidates", delegations.candidates(currentUser(), queryParameters.getFirst("q"))));
  }

  @PostMapping("/api/tickets/delegations")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      operationId = "ep_08_39",
      summary = "Khai uỷ quyền — chặn tự uỷ quyền, chồng lấn, vòng",
      description = "EP-08-39 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Ủy quyền đã được tạo")
  public ApiResponse<Map<String, Object>> ep_08_39(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(delegations.create(currentUser(), request == null ? Map.of() : request));
  }

  @PutMapping("/api/tickets/delegations/{id}")
  @Operation(
      operationId = "ep_08_40",
      summary = "Sửa uỷ quyền sắp tới hoặc đang hiệu lực",
      description = "EP-08-40 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Ủy quyền đã được cập nhật")
  public ApiResponse<Map<String, Object>> ep_08_40(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        delegations.update(
            Long.parseLong(id), currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping("/api/tickets/delegations/{id}/cancel")
  @Operation(
      operationId = "ep_08_41",
      summary = "Huỷ sớm uỷ quyền đang hiệu lực",
      description = "EP-08-41 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Ủy quyền đã được hủy")
  public ApiResponse<Map<String, Object>> ep_08_41(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(delegations.cancel(Long.parseLong(id), currentUser()));
  }

  @DeleteMapping("/api/tickets/delegations/{id}")
  @Operation(
      operationId = "ep_08_42",
      summary = "Xoá uỷ quyền sắp tới chưa phát sinh bước",
      description = "EP-08-42 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Ủy quyền đã được xóa")
  public ApiResponse<Map<String, Object>> ep_08_42(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    delegations.delete(Long.parseLong(id), currentUser());
    return ApiResponse.ok(null);
  }

  @PostMapping(
      value = "/api/tickets/{id}/attachments",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_08_43",
      summary = "Đính kèm tệp — kiểm đuôi, kiểu thật, dung lượng, hạn mức",
      description = "EP-08-43 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_08_43(
      @PathVariable("id") String id,
      @RequestParam("fieldKey") String fieldKey,
      @RequestPart("file") MultipartFile file) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(service.attach(Long.parseLong(id), currentUser(), fieldKey, file)));
  }

  @GetMapping("/api/tickets/{id}/attachments/{attachmentId}")
  @Operation(
      operationId = "ep_08_44",
      summary = "Tải tệp đính kèm qua điểm cuối có kiểm quyền",
      description =
          "EP-08-44 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_08_44(
      @PathVariable("id") String id,
      @PathVariable("attachmentId") String attachmentId,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes =
        service.attachment(Long.parseLong(id), Long.parseLong(attachmentId), currentUser());
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"attachment-" + attachmentId + "\"")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(bytes);
  }

  @DeleteMapping("/api/tickets/{id}/attachments/{attachmentId}")
  @Operation(
      operationId = "ep_08_45",
      summary = "Gỡ tệp khi đơn còn nháp, đang hiệu chỉnh hoặc đã thu hồi",
      description = "EP-08-45 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_45(
      @PathVariable("id") String id,
      @PathVariable("attachmentId") String attachmentId,
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteAttachment(Long.parseLong(id), Long.parseLong(attachmentId), currentUser());
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/tickets/{id}/cancel")
  @Operation(
      operationId = "ep_08_46",
      summary = "Người gửi tự huỷ đơn đang chờ hiệu chỉnh",
      description = "EP-08-46 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_08_46(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.cancelRevision(Long.parseLong(id), currentUser()));
  }

  @GetMapping("/api/reports/dashboard")
  @Operation(
      operationId = "ep_10_06",
      summary = "Bảng điều khiển tenant — khối cộng dồn theo quyền",
      description =
          "EP-10-06 · Quyền: AUTH · lọc theo `TICKET_VIEW_OWN`, `TICKET_VIEW_DEPT`,"
              + " `TICKET_VIEW_ALL`, `REPORT_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_06(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    String rawDepartment = queryParameters.getFirst("departmentId");
    Long departmentId = null;
    if (rawDepartment != null) {
      try { departmentId = Long.valueOf(rawDepartment); }
      catch (NumberFormatException ex) { throw new BusinessException("MSG-58", "departmentId không hợp lệ", HttpStatus.BAD_REQUEST); }
    }
    return ApiResponse.ok(service.reportDashboard(currentUser(), departmentId));
  }

  @GetMapping("/api/reports/tickets")
  @Operation(
      operationId = "ep_10_07",
      summary = "Báo cáo đơn theo đơn vị, lĩnh vực, trạng thái",
      description =
          "EP-10-07 · Quyền: `REPORT_VIEW` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_07(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.reportTickets(currentUser(), reportFilters(queryParameters)));
  }

  @GetMapping("/api/reports/tickets/export")
  @Operation(
      operationId = "ep_10_08",
      summary = "Xuất báo cáo đơn — 4 trang tính",
      description =
          "EP-10-08 · Quyền: `REPORT_EXPORT` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_10_08(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes = service.exportTicketReport(currentUser(), reportFilters(queryParameters));
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ticket-report.xlsx\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(bytes);
  }

  @GetMapping("/api/reports/processing-time")
  @Operation(
      operationId = "ep_10_09",
      summary = "Báo cáo thời gian xử lý theo người và theo tổng thời gian đơn",
      description =
          "EP-10-09 · Quyền: `REPORT_VIEW` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_09(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        service.reportProcessingTime(currentUser(), reportFilters(queryParameters)));
  }

  @GetMapping("/api/reports/processing-time/export")
  @Operation(
      operationId = "ep_10_10",
      summary = "Xuất báo cáo thời gian xử lý — 3 trang tính",
      description =
          "EP-10-10 · Quyền: `REPORT_EXPORT` · lọc theo `TICKET_VIEW_DEPT`, `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_10_10(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes =
        service.exportProcessingReport(currentUser(), reportFilters(queryParameters));
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"processing-time-report.xlsx\"")
        .contentType(
            MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(bytes);
  }

  private int parseInt(MultiValueMap<String, String> params, String key, int fallback) {
    try {
      return params.getFirst(key) == null ? fallback : Integer.parseInt(params.getFirst(key));
    } catch (NumberFormatException ex) {
      throw new BusinessException(
          "MSG-58", "Tham số " + key + " không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private String joined(MultiValueMap<String, String> params, String key) {
    List<String> values = params.get(key);
    return values == null || values.isEmpty() ? null : String.join(",", values);
  }

  private Map<String, String> reportFilters(MultiValueMap<String, String> params) {
    Map<String, String> filters = new java.util.LinkedHashMap<>();
    for (String key : List.of("from", "to", "status", "departmentId", "categoryId", "formCode")) {
      String value = joined(params, key);
      if (value != null) filters.put(key, value);
    }
    return filters;
  }

  private Map<String,String> ticketFilters(MultiValueMap<String,String> params, boolean includeDepartment) {
    Map<String,String> filters = new java.util.LinkedHashMap<>();
    for (String key : List.of("categoryId","formId","submittedFrom","submittedTo","overdueOnly","handledBy","handledFrom","handledTo","completedFrom","completedTo","duration","delegationId","awaitingMyAssignment")) {
      String value = joined(params, key); if (value != null) filters.put(key, value);
    }
    if (includeDepartment && joined(params,"departmentId") != null) filters.put("departmentId", joined(params,"departmentId"));
    return filters;
  }

  private ApiResponse<List<Map<String, Object>>> page(List<Map<String, Object>> rows,
      MultiValueMap<String, String> params) {
    int page = parseInt(params, "page", 0), size = parseInt(params, "size", 20);
    if (page < 0 || size < 1 || size > 100)
      throw new BusinessException("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    int start = Math.min(page * size, rows.size()), end = Math.min(start + size, rows.size());
    PageMeta meta = PageMeta.builder().page(page).size(size).totalElements(rows.size())
        .totalPages((int) Math.ceil(rows.size() / (double) size)).sort("createdAt,desc").build();
    return ApiResponse.ok(rows.subList(start, end), meta);
  }

  private String normalizeRequestStatus(String status) {
    return "DECIDED".equals(status) ? "APPROVED,REJECTED,CANCELLED" : status;
  }

  private long currentUser() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token) return Long.parseLong(token.getToken().getSubject());
    throw new BusinessException("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }

  private Boolean parseOptionalBoolean(String value) {
    if (value == null) return null;
    if ("true".equalsIgnoreCase(value)) return true;
    if ("false".equalsIgnoreCase(value)) return false;
    throw new BusinessException(
        "MSG-58", "Bộ lọc read chỉ nhận true hoặc false", HttpStatus.BAD_REQUEST);
  }
}

package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.ticket.service.TicketAttachmentContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class TicketAttachmentContractController {
  private final TicketAttachmentContractService service;

  @GetMapping("/internal/storage/ticket-attachments")
  @Operation(operationId = "internal_ticket_attachment_storage", summary = "Dung lượng tệp đính kèm đơn")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> internalTicketAttachmentStorage() {
    return ApiResponse.ok(service.internalTicketAttachmentStorage());
  }

  @PostMapping(
      value = "/api/tickets/{id}/attachments",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_08_43",
      summary = "Đính kèm tệp — kiểm đuôi, kiểu thật, dung lượng, hạn mức",
      description = "EP-08-43 · Quyền: `TICKET_CREATE` ⚙ OWNER")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> attach(
      @PathVariable("id") String id,
      @RequestParam("fieldKey") String fieldKey,
      @RequestPart("file") MultipartFile file) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(service.attach(Long.parseLong(id), TicketRequestParams.currentUser(), fieldKey, file)));
  }

  @GetMapping("/api/tickets/{id}/attachments/{attachmentId}")
  @Operation(
      operationId = "ep_08_44",
      summary = "Tải tệp đính kèm qua điểm cuối có kiểm quyền",
      description =
          "EP-08-44 · Quyền: `TICKET_VIEW_OWN` hoặc `TICKET_VIEW_DEPT` hoặc `TICKET_VIEW_ALL` hoặc"
              + " `TICKET_APPROVE` hoặc `TICKET_PROCESS` ⚙ VIEWER")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> attachment(
      @PathVariable("id") String id,
      @PathVariable("attachmentId") String attachmentId,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes =
        service.attachment(Long.parseLong(id), Long.parseLong(attachmentId), TicketRequestParams.currentUser());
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
  public ApiResponse<Map<String, Object>> deleteAttachment(
      @PathVariable("id") String id,
      @PathVariable("attachmentId") String attachmentId,
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteAttachment(Long.parseLong(id), Long.parseLong(attachmentId), TicketRequestParams.currentUser());
    return ApiResponse.ok(null);
  }
}

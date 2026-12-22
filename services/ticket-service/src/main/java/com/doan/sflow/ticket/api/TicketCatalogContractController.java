package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.ticket.service.TicketCatalogContractService;
import com.doan.sflow.ticket.service.TicketContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Đơn từ và báo cáo",
    description = "MOD-08/09/10: xử lý đơn, thông báo tenant và báo cáo đơn.")
@RequiredArgsConstructor
public class TicketCatalogContractController {
  private final TicketContractService tickets;
  private final TicketCatalogContractService service;

  @GetMapping("/api/tickets/form-catalog")
  @Operation(
      operationId = "ep_08_01",
      summary = "Mẫu đơn người dùng được gửi — phiên bản đã xuất bản mới nhất",
      description = "EP-08-01 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> formCatalog(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    List<Map<String, Object>> groups = service.formCatalog(
        TicketRequestParams.currentUser(), queryParameters.getFirst("q"),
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
  public ApiResponse<Map<String, Object>> formCatalogDetail(
      @PathVariable("formId") String formId,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.formCatalogDetail(Long.parseLong(formId), TicketRequestParams.currentUser()));
  }

  @PostMapping("/api/tickets/path-preview")
  @Operation(
      operationId = "ep_08_06",
      summary = "Xem trước các bước sẽ sinh với dữ liệu đang nhập — không ghi",
      description = "EP-08-06 · Quyền: `TICKET_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> pathPreview(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        Map.of("steps", tickets.pathPreview(TicketRequestParams.currentUser(), request == null ? Map.of() : request)));
  }
}

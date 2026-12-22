package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.ticket.service.DelegationContractService;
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
public class DelegationContractController {
  private final DelegationContractService delegations;

  @GetMapping("/api/tickets/delegations")
  @Operation(
      operationId = "ep_08_37",
      summary = "Uỷ quyền tôi đã khai",
      description = "EP-08-37 · Quyền: `DELEGATION_MANAGE` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Các ủy quyền của người gọi")
  public ApiResponse<Map<String, Object>> overview(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(delegations.overview(TicketRequestParams.currentUser(), queryParameters.getFirst("state")));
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
  public ApiResponse<List<Map<String, Object>>> candidates(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(delegations.candidates(TicketRequestParams.currentUser(), queryParameters.getFirst("q")));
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
  public ApiResponse<Map<String, Object>> create(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(delegations.create(TicketRequestParams.currentUser(), request == null ? Map.of() : request));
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
  public ApiResponse<Map<String, Object>> update(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        delegations.update(
            Long.parseLong(id), TicketRequestParams.currentUser(), request == null ? Map.of() : request));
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
  public ApiResponse<Map<String, Object>> cancel(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(delegations.cancel(Long.parseLong(id), TicketRequestParams.currentUser()));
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
  public ApiResponse<Map<String, Object>> delete(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    delegations.delete(Long.parseLong(id), TicketRequestParams.currentUser());
    return ApiResponse.ok(null);
  }
}

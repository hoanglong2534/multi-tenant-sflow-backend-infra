package com.doan.sflow.workflow.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.workflow.service.WorkflowContractService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Quy trình",
    description = "MOD-07: cấu hình quy trình, bước, điều kiện và luật phân công.")
@RequiredArgsConstructor
public class WorkflowManagementContractController {
  private final WorkflowContractService service;

  @GetMapping("/api/workflows/{id}")
  @Operation(
      operationId = "ep_07_02",
      summary = "Một quy trình kèm bước và điều kiện",
      description = "EP-07-02 · Quyền: `WORKFLOW_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> detail(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.detail(Long.parseLong(id)));
  }

  @PostMapping("/api/workflows")
  @Operation(
      operationId = "ep_07_03",
      summary = "Tạo quy trình nháp",
      description = "EP-07-03 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> create(
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> result = service.create(request);
    return ResponseEntity.created(URI.create("/api/workflows/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }

  @PutMapping("/api/workflows/{id}")
  @Operation(
      operationId = "ep_07_04",
      summary = "Sửa tên, mô tả quy trình",
      description = "EP-07-04 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> update(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.update(Long.parseLong(id), request));
  }

  @DeleteMapping("/api/workflows/{id}")
  @Operation(
      operationId = "ep_07_05",
      summary = "Xoá quy trình nháp chưa được mẫu đơn nào gán",
      description = "EP-07-05 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> delete(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    service.delete(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/workflows/{id}/duplicate")
  @Operation(
      operationId = "ep_07_06",
      summary = "Nhân bản quy trình kèm bước, điều kiện, luật chọn",
      description = "EP-07-06 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> duplicate(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.duplicate(Long.parseLong(id), request));
  }

  @PostMapping("/api/workflows/{id}/archive")
  @Operation(
      operationId = "ep_07_07",
      summary = "Lưu trữ quy trình đã xuất bản",
      description = "EP-07-07 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.setActive(Long.parseLong(id), false, Long.parseLong(jwt.getSubject())));
  }

  @GetMapping("/api/workflows/{id}/forms")
  @Operation(
      operationId = "ep_07_08",
      summary = "Mẫu đơn đang gán quy trình này",
      description = "EP-07-08 · Quyền: `WORKFLOW_VIEW` hoặc `FORM_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Danh sách mẫu đơn gắn với quy trình")
  public ApiResponse<List<Map<String, Object>>> forms(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.forms(Long.parseLong(id)));
  }

  @GetMapping("/api/workflows/{id}/validation")
  @Operation(
      operationId = "ep_07_09",
      summary = "Chạy 7 mục kiểm tra hợp lệ trước khi xuất bản",
      description = "EP-07-09 · Quyền: `WORKFLOW_EDIT` hoặc `WORKFLOW_PUBLISH`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Kết quả bảy mục kiểm tra quy trình")
  public ApiResponse<Map<String, Object>> validation(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.validation(Long.parseLong(id)));
  }

  @PostMapping("/api/workflows/{id}/publish")
  @Operation(
      operationId = "ep_07_10",
      summary = "Xuất bản quy trình",
      description = "EP-07-10 · Quyền: `WORKFLOW_PUBLISH`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> publish(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.setActive(Long.parseLong(id), true, Long.parseLong(jwt.getSubject())));
  }

  @GetMapping("/api/workflows/{id}/diagram")
  @Operation(
      operationId = "ep_07_11",
      summary = "Mô hình hiển thị cho sơ đồ tự sinh — chỉ xem",
      description = "EP-07-11 · Quyền: `WORKFLOW_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Nút và cạnh của sơ đồ quy trình")
  public ApiResponse<Map<String, Object>> diagram(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.diagram(Long.parseLong(id)));
  }
}

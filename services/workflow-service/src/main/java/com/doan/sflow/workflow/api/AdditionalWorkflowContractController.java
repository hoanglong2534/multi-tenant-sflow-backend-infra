package com.doan.sflow.workflow.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.workflow.service.WorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Quy trình",
    description = "MOD-07: cấu hình quy trình, bước, điều kiện và luật phân công.")
public class AdditionalWorkflowContractController {
  private final WorkflowService service;

  public AdditionalWorkflowContractController(WorkflowService service) {
    this.service = service;
  }

  @GetMapping("/api/workflows/{id}")
  @Operation(
      operationId = "ep_07_02",
      summary = "Một quy trình kèm bước và điều kiện",
      description = "EP-07-02 · Quyền: `WORKFLOW_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_02(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.detail(Long.parseLong(id)));
  }

  @PostMapping("/api/workflows")
  @Operation(
      operationId = "ep_07_03",
      summary = "Tạo quy trình nháp",
      description = "EP-07-03 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_07_03(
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
  public ApiResponse<Map<String, Object>> ep_07_04(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.update(Long.parseLong(id), request));
  }

  @DeleteMapping("/api/workflows/{id}")
  @Operation(
      operationId = "ep_07_05",
      summary = "Xoá quy trình nháp chưa được mẫu đơn nào gán",
      description = "EP-07-05 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_05(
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
  public ApiResponse<Map<String, Object>> ep_07_06(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.duplicate(Long.parseLong(id), request));
  }

  @PostMapping("/api/workflows/{id}/archive")
  @Operation(
      operationId = "ep_07_07",
      summary = "Lưu trữ quy trình đã xuất bản",
      description = "EP-07-07 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_07(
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
  public ApiResponse<List<Map<String, Object>>> ep_07_08(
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
  public ApiResponse<Map<String, Object>> ep_07_09(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.validation(Long.parseLong(id)));
  }

  @PostMapping("/api/workflows/{id}/publish")
  @Operation(
      operationId = "ep_07_10",
      summary = "Xuất bản quy trình",
      description = "EP-07-10 · Quyền: `WORKFLOW_PUBLISH`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_10(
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
  public ApiResponse<Map<String, Object>> ep_07_11(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.diagram(Long.parseLong(id)));
  }

  @PostMapping("/api/workflows/{id}/steps")
  @Operation(
      operationId = "ep_07_12",
      summary = "Thêm bước",
      description = "EP-07-12 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_12(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.createStep(Long.parseLong(id), request));
  }

  @PutMapping("/api/workflows/{id}/steps/{stepId}")
  @Operation(
      operationId = "ep_07_13",
      summary = "Sửa bước — loại, cách xác định nhóm ứng viên, dự phòng, thời hạn",
      description = "EP-07-13 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_13(
      @PathVariable("id") String id,
      @PathVariable("stepId") String stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.updateStep(Long.parseLong(id), Long.parseLong(stepId), request));
  }

  @DeleteMapping("/api/workflows/{id}/steps/{stepId}")
  @Operation(
      operationId = "ep_07_14",
      summary = "Xoá bước và điều kiện của nó",
      description = "EP-07-14 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_14(
      @PathVariable("id") String id,
      @PathVariable("stepId") String stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteStep(Long.parseLong(id), Long.parseLong(stepId));
    return ApiResponse.ok(null);
  }

  @PutMapping("/api/workflows/{id}/steps/order")
  @Operation(
      operationId = "ep_07_15",
      summary = "Đổi thứ tự bước",
      description = "EP-07-15 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_07_15(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    Object raw = request == null ? null : request.getOrDefault("orderedStepIds", request.get("steps"));
    if (!(raw instanceof List<?> list))
      throw new BusinessException("MSG-58", "steps phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> items = new ArrayList<>();
    for (Object x : list) {
      if (x instanceof Map<?, ?> m) {
        Map<String, Object> v = new HashMap<>();
        m.forEach((k, val) -> v.put(String.valueOf(k), val));
        items.add(v);
      } else if (x instanceof Number n) items.add(Map.of("id", n.longValue()));
    }
    return ApiResponse.ok(service.reorder(Long.parseLong(id), items));
  }

  @PutMapping("/api/workflows/{id}/steps/{stepId}/assignment-rule")
  @Operation(
      operationId = "ep_07_16",
      summary = "Chọn luật chọn trong nhóm ứng viên (FR-39 chiều 2)",
      description = "EP-07-16 · Quyền: `ASSIGNMENT_RULE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_16(
      @PathVariable("id") String id,
      @PathVariable("stepId") String stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.assignmentRule(
            Long.parseLong(id), Long.parseLong(stepId), request == null ? Map.of() : request));
  }

  @PostMapping("/api/workflows/{id}/steps/candidates-preview")
  @Operation(
      operationId = "ep_07_17",
      summary = "Xem trước nhóm ứng viên cho cấu hình đang soạn",
      description = "EP-07-17 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_17(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    List<Map<String, Object>> candidates =
        service.candidatesPreview(Long.parseLong(id), request == null ? Map.of() : request);
    return ApiResponse.ok(
        Map.of(
            "candidates", candidates,
            "multiple", candidates.size() > 1,
            "delegationsApplied",
            List.of()));
  }

  @GetMapping("/api/workflows/{id}/condition-fields")
  @Operation(
      operationId = "ep_07_18",
      summary = "Trường dùng được trong điều kiện — từ các mẫu đơn gán quy trình",
      description = "EP-07-18 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_07_18(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.conditionFields(Long.parseLong(id)));
  }

  @PutMapping("/api/workflows/{id}/steps/{stepId}/conditions")
  @Operation(
      operationId = "ep_07_19",
      summary = "Ghi lại toàn bộ điều kiện áp dụng của một bước",
      description = "EP-07-19 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_19(
      @PathVariable("id") String id,
      @PathVariable("stepId") String stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.setConditions(
            Long.parseLong(id), Long.parseLong(stepId), request == null ? Map.of() : request));
  }

  @PostMapping("/api/workflows/{id}/steps/{stepId}/conditions/evaluate")
  @Operation(
      operationId = "ep_07_20",
      summary = "Thử điều kiện với giá trị mẫu — đúng thuật toán 02 §5.1",
      description = "EP-07-20 · Quyền: `WORKFLOW_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_07_20(
      @PathVariable("id") String id,
      @PathVariable("stepId") String stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.evaluateConditions(
            Long.parseLong(id), Long.parseLong(stepId), request == null ? Map.of() : request));
  }

  @PostMapping("/api/workflows/{id}/steps/{stepId}/delegate")
  @Operation(
      operationId = "workflow_step_delegate",
      summary = "Cho phép hoặc tắt quyền uỷ quyền ở bước",
      description = "Cập nhật cờ canDelegate của bước khi quy trình chưa hoạt động.")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> delegate(
      @PathVariable long id,
      @PathVariable long stepId,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.delegate(id, stepId, request == null ? Map.of() : request));
  }
}

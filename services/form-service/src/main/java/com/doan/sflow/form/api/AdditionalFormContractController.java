package com.doan.sflow.form.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.form.service.FormService;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Mẫu đơn", description = "MOD-06: lĩnh vực, mẫu đơn, trường và xuất bản.")
public class AdditionalFormContractController {
  private final FormService service;

  public AdditionalFormContractController(FormService service) {
    this.service = service;
  }

  @PostMapping("/api/forms/categories")
  @Operation(
      operationId = "ep_06_02",
      summary = "Thêm lĩnh vực",
      description = "EP-06-02 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_06_02(
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> result = service.createCategory(request);
    return ResponseEntity.created(URI.create("/api/forms/categories/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }

  @PutMapping("/api/forms/categories/{id}")
  @Operation(
      operationId = "ep_06_03",
      summary = "Sửa lĩnh vực",
      description = "EP-06-03 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_03(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.updateCategory(Long.parseLong(id), request));
  }

  @PutMapping("/api/forms/categories/order")
  @Operation(
      operationId = "ep_06_04",
      summary = "Đổi thứ tự lĩnh vực",
      description = "EP-06-04 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_06_04(
      @RequestBody(required = false) Map<String, Object> request) {
    Object orderedIds = request == null ? null : request.get("orderedIds");
    if (orderedIds instanceof List<?> ids) {
      List<Map<String, Object>> items = new java.util.ArrayList<>();
      for (int i = 0; i < ids.size(); i++) {
        if (!(ids.get(i) instanceof Number))
          throw new BusinessException("MSG-58", "orderedIds chỉ được chứa ID dạng số", HttpStatus.BAD_REQUEST);
        items.add(Map.of("id", ids.get(i), "sortOrder", i + 1));
      }
      service.reorderCategories(items);
      return ApiResponse.ok(service.categories());
    }
    Object items = request == null ? null : request.get("items");
    if (!(items instanceof List<?> list))
      throw new BusinessException("MSG-58", "orderedIds phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> reorderItems = new java.util.ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> raw))
        throw new BusinessException("MSG-58", "items phải chứa object", HttpStatus.BAD_REQUEST);
      Map<String, Object> normalized = new java.util.HashMap<>();
      raw.forEach((key, value) -> normalized.put(String.valueOf(key), value));
      reorderItems.add(normalized);
    }
    service.reorderCategories(reorderItems);
    return ApiResponse.ok(service.categories());
  }

  @DeleteMapping("/api/forms/categories/{id}")
  @Operation(
      operationId = "ep_06_05",
      summary = "Xoá lĩnh vực không còn mẫu đơn",
      description = "EP-06-05 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_05(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    service.deleteCategory(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/forms/{id}")
  @Operation(
      operationId = "ep_06_07",
      summary = "Một bản ghi phiên bản mẫu đơn kèm trường và ràng buộc",
      description = "EP-06-07 · Quyền: `FORM_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_07(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.detail(Long.parseLong(id)));
  }

  @PostMapping("/api/forms")
  @Operation(
      operationId = "ep_06_08",
      summary = "Tạo mẫu đơn nháp",
      description = "EP-06-08 · Quyền: `FORM_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_06_08(
      @AuthenticationPrincipal Jwt jwt,
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> result = service.create(request, Long.parseLong(jwt.getSubject()));
    return ResponseEntity.created(URI.create("/api/forms/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }

  @PutMapping("/api/forms/{id}")
  @Operation(
      operationId = "ep_06_09",
      summary = "Sửa thông tin chung và gán quy trình",
      description = "EP-06-09 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_09(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.update(Long.parseLong(id), request));
  }

  @DeleteMapping("/api/forms/{id}")
  @Operation(
      operationId = "ep_06_10",
      summary = "Xoá mẫu đơn nháp chưa có đơn tham chiếu",
      description = "EP-06-10 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_10(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    service.delete(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/forms/{id}/workflow-check")
  @Operation(
      operationId = "ep_06_11",
      summary = "Đối chiếu điều kiện của quy trình định gán với trường của mẫu đơn",
      description = "EP-06-11 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_11(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    String raw = queryParameters.getFirst("workflowId");
    Long workflowId = null;
    if (raw != null && !raw.isBlank()) workflowId = Long.parseLong(raw);
    return ApiResponse.ok(service.workflowCheck(Long.parseLong(id), workflowId));
  }

  @PutMapping("/api/forms/{id}/fields")
  @Operation(
      operationId = "ep_06_12",
      summary = "Ghi bố cục: toàn bộ trường và ràng buộc",
      description = "EP-06-12 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_12(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    Object fields = request == null ? null : request.get("fields");
    if (!(fields instanceof List<?> list))
      throw new BusinessException("MSG-58", "fields phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> items = new java.util.ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> raw))
        throw new BusinessException("MSG-58", "fields phải chứa object", HttpStatus.BAD_REQUEST);
      Map<String, Object> normalized = new java.util.HashMap<>();
      raw.forEach((key, value) -> normalized.put(String.valueOf(key), value));
      items.add(normalized);
    }
    return ApiResponse.ok(service.replaceFields(Long.parseLong(id), items));
  }

  @GetMapping("/api/forms/{id}/fields/{fieldKey}/references")
  @Operation(
      operationId = "ep_06_13",
      summary = "Điều kiện quy trình đang tham chiếu một trường",
      description = "EP-06-13 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_06_13(
      @PathVariable("id") String id,
      @PathVariable("fieldKey") String fieldKey,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.fieldReferences(Long.parseLong(id), fieldKey));
  }

  @GetMapping("/api/forms/{id}/publish-check")
  @Operation(
      operationId = "ep_06_14",
      summary = "Năm điều kiện xuất bản — trả danh sách đạt, chưa đạt",
      description = "EP-06-14 · Quyền: `FORM_PUBLISH`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_06_14(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.publishCheck(Long.parseLong(id)));
  }

  @PostMapping("/api/forms/{id}/publish")
  @Operation(
      operationId = "ep_06_15",
      summary = "Xuất bản — sinh phiên bản mới nếu cấu trúc đổi",
      description = "EP-06-15 · Quyền: `FORM_PUBLISH`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_15(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.publish(Long.parseLong(id), Long.parseLong(jwt.getSubject())));
  }

  @PostMapping("/api/forms/{id}/archive")
  @Operation(
      operationId = "ep_06_16",
      summary = "Thu hồi mẫu đơn — đơn đang chạy vẫn chạy",
      description = "EP-06-16 · Quyền: `FORM_ARCHIVE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_06_16(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    Object reason = request == null ? null : request.get("reason");
    return ApiResponse.ok(
        service.archive(
            Long.parseLong(id),
            reason == null ? null : reason.toString(),
            Long.parseLong(jwt.getSubject())));
  }

  @PostMapping("/api/forms/{id}/duplicate")
  @Operation(
      operationId = "ep_06_17",
      summary = "Nhân bản mẫu đơn thành bản nháp mới",
      description = "EP-06-17 · Quyền: `FORM_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_06_17(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> result =
        service.duplicate(
            Long.parseLong(id), Long.parseLong(jwt.getSubject()), request);
    return ResponseEntity.created(URI.create("/api/forms/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }

  @GetMapping("/api/forms/{id}/versions")
  @Operation(
      operationId = "ep_06_18",
      summary = "Các phiên bản cùng mã mẫu đơn kèm số đơn neo vào",
      description = "EP-06-18 · Quyền: `FORM_VIEW` · lọc theo `TICKET_VIEW_ALL`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_06_18(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.versions(Long.parseLong(id)));
  }

  @PostMapping("/api/forms/{id}/restore-version")
  @Operation(
      operationId = "ep_06_19",
      summary = "Chép cấu trúc một phiên bản cũ thành bản nháp mới",
      description = "EP-06-19 · Quyền: `FORM_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_06_19(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null)
      throw new BusinessException("MSG-58", "Thiếu nội dung yêu cầu", HttpStatus.BAD_REQUEST);
    long formId = Long.parseLong(id);
    Map<String, Object> result;
    if (request.get("sourceVersionId") instanceof Number sourceVersionId) {
      result = service.restoreSourceVersion(formId, sourceVersionId.longValue());
    } else if (request.get("versionNumber") != null) {
      result = service.restore(formId, Integer.parseInt(String.valueOf(request.get("versionNumber"))));
    } else {
      throw new BusinessException("MSG-58", "Thiếu sourceVersionId", HttpStatus.BAD_REQUEST);
    }
    return ResponseEntity.created(URI.create("/api/forms/" + result.get("id")))
        .body(ApiResponse.ok(result));
  }
}

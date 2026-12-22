package com.doan.sflow.form.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.form.service.FormContractService;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Mẫu đơn", description = "MOD-06: lĩnh vực, mẫu đơn, trường và xuất bản.")
@RequiredArgsConstructor
public class FormCategoryContractController {
  private final FormContractService service;

  @PostMapping("/api/forms/categories")
  @Operation(
      operationId = "ep_06_02",
      summary = "Thêm lĩnh vực",
      description = "EP-06-02 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> createCategory(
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
  public ApiResponse<Map<String, Object>> updateCategory(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.updateCategory(Long.parseLong(id), request));
  }

  @PutMapping("/api/forms/categories/order")
  @Operation(
      operationId = "ep_06_04",
      summary = "Đổi thứ tự lĩnh vực",
      description = "EP-06-04 · Quyền: `CATEGORY_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> reorderCategories(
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
  public ApiResponse<Map<String, Object>> deleteCategory(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    service.deleteCategory(Long.parseLong(id));
    return ApiResponse.ok(null);
  }
}

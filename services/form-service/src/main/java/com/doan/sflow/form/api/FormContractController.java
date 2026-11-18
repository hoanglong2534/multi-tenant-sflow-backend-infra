package com.doan.sflow.form.api;

import com.doan.sflow.form.service.FormService;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/forms")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Forms", description = "Lĩnh vực, mẫu đơn và cấu trúc trường động")
public class FormContractController {
  private final FormService service;

  public FormContractController(FormService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(
      operationId = "ep_06_06",
      summary = "Liệt kê mẫu đơn",
      description = "Hợp đồng EP-06-06; tenant lấy từ JWT claim.")
  public ApiResponse<List<Map<String, Object>>> forms(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) List<String> status,
      @RequestParam(required = false) List<Long> categoryId,
      @RequestParam(required = false) String formType,
      @RequestParam(required = false) Long workflowId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "updatedAt,desc") String sort) {
    Map<String, Object> result =
        service.list(page, size, status, categoryId, formType, workflowId, q, sort);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/categories")
  @Operation(
      operationId = "ep_06_01",
      summary = "Liệt kê lĩnh vực",
      description = "Hợp đồng EP-06-01.")
  public ApiResponse<List<Map<String, Object>>> categories() {
    return ApiResponse.ok(service.categories());
  }

  public record FormSummary(
      long id,
      String formCode,
      String formName,
      CategorySummary category,
      String formType,
      WorkflowSummary workflow,
      int version,
      String status,
      int publishedVersion,
      boolean hasDraft,
      String archiveReason,
      long ticketCount) {}

  public record CategorySummary(
      long id, String code, String name, int orderIndex, long formCount) {}

  public record WorkflowSummary(long id, String workflowName) {}
}

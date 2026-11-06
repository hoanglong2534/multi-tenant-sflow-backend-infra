package com.doan.sflow.workflow.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.workflow.service.WorkflowService;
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
@RequestMapping("/api/workflows")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Workflows", description = "Định nghĩa quy trình, các bước và luật phân công")
public class WorkflowContractController {
  private final WorkflowService service;

  public WorkflowContractController(WorkflowService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(
      operationId = "ep_07_01",
      summary = "Liệt kê quy trình",
      description = "Hợp đồng EP-07-01; tenant lấy từ JWT claim.")
  public ApiResponse<List<Map<String, Object>>> workflows(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) List<String> status,
      @RequestParam(defaultValue = "createdAt,desc") String sort) {
    Map<String, Object> result = service.list(page, size, q, status == null ? null : String.join(",", status), sort);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  public record WorkflowSummary(
      long id,
      String workflowCode,
      String workflowName,
      int stepCount,
      int formCount,
      String status) {}
}

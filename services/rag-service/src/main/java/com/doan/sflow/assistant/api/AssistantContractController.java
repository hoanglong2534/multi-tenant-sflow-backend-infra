package com.doan.sflow.assistant.api;

import com.doan.sflow.assistant.service.AssistantService;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/assistant", "/api/t/assistant"})
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Assistant", description = "Tài liệu tri thức, truy xuất và phiên hỏi đáp")
public class AssistantContractController {
  private final AssistantService service;

  public AssistantContractController(AssistantService service) {
    this.service = service;
  }

  @GetMapping("/knowledge/documents")
  @Operation(
      operationId = "ep_11_01",
      summary = "Liệt kê tài liệu tri thức",
      description = "Hợp đồng EP-11-01; giới hạn dữ liệu theo tenant.")
  public ApiResponse<List<Map<String, Object>>> documents(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String status) {
    Map<String, Object> result =
        service.documents(Long.parseLong(jwt.getSubject()), page, size, q, status);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  public record KnowledgeDocumentSummary(
      long id,
      String docName,
      String fileType,
      long fileSize,
      String scopeType,
      String scope,
      String status,
      int chunkCount,
      String indexedAt,
      String errorMessage,
      String uploadedBy) {}
}

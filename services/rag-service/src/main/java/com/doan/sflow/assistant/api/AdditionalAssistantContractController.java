package com.doan.sflow.assistant.api;

import com.doan.sflow.assistant.service.AssistantService;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(
    name = "Trợ lý ảo",
    description = "MOD-11: tài liệu tri thức, cấu hình, phiên hỏi đáp và đánh giá câu trả lời.")
public class AdditionalAssistantContractController {
  private final AssistantService service;

  public AdditionalAssistantContractController(AssistantService service) {
    this.service = service;
  }

  @PostMapping(
      value = "/api/assistant/knowledge/documents",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_11_02",
      summary = "Tải lên và đánh chỉ mục vào collection của đúng tenant",
      description = "EP-11-02 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_11_02(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam String title,
      @RequestParam(required = false) String description,
      @RequestParam(defaultValue = "ALL") String scope,
      @RequestParam(required = false) Long formId,
      @RequestParam(required = false) Long ticketId,
      @RequestPart("file") MultipartFile file) {
    Map<String, Object> created =
        service.upload(
            Long.parseLong(jwt.getSubject()), title, description, scope, file, formId, ticketId);
    return ResponseEntity.created(
            java.net.URI.create("/api/assistant/knowledge/documents/" + created.get("id")))
        .body(ApiResponse.ok(created));
  }

  @GetMapping({
    "/api/assistant/knowledge/documents/{id}",
    "/api/t/assistant/knowledge/documents/{id}"
  })
  @Operation(
      operationId = "ep_11_03",
      summary = "Một tài liệu kèm phạm vi và trạng thái",
      description = "EP-11-03 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_03(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.document(Long.parseLong(id), Long.parseLong(jwt.getSubject())));
  }

  @PutMapping({
    "/api/assistant/knowledge/documents/{id}",
    "/api/t/assistant/knowledge/documents/{id}"
  })
  @Operation(
      operationId = "ep_11_04",
      summary = "Sửa tên, mô tả tài liệu",
      description = "EP-11-04 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_04(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.updateDocument(Long.parseLong(id), currentUser(), request));
  }

  @PutMapping({
    "/api/assistant/knowledge/documents/{id}/scope",
    "/api/t/assistant/knowledge/documents/{id}/scope"
  })
  @Operation(
      operationId = "ep_11_05",
      summary = "Đổi phạm vi truy cập — hiệu lực ở câu hỏi kế tiếp",
      description = "EP-11-05 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_05(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null || request.get("scope") == null)
      throw new BusinessException("MSG-58", "scope là trường bắt buộc", HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(
        service.updateScope(
            Long.parseLong(id), currentUser(), String.valueOf(request.get("scope"))));
  }

  @PutMapping(
      value = "/api/assistant/knowledge/documents/{id}/file",
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_11_06",
      summary = "Thay tệp và đánh chỉ mục lại",
      description = "EP-11-06 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_06(
      @PathVariable("id") String id,
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam("file") MultipartFile file) {
    return ApiResponse.ok(
        service.replaceFile(Long.parseLong(id), Long.parseLong(jwt.getSubject()), file));
  }

  @PostMapping({
    "/api/assistant/knowledge/documents/{id}/reindex",
    "/api/t/assistant/knowledge/documents/{id}/reindex"
  })
  @Operation(
      operationId = "ep_11_07",
      summary = "Đánh chỉ mục lại tài liệu lỗi",
      description = "EP-11-07 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_07(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.reindex(Long.parseLong(id), currentUser()));
  }

  @GetMapping({
    "/api/assistant/knowledge/documents/{id}/file",
    "/api/t/assistant/knowledge/documents/{id}/file"
  })
  @Operation(
      operationId = "ep_11_08",
      summary = "Tải tệp gốc — cả khi mở trích dẫn nguồn",
      description = "EP-11-08 · Quyền: `KNOWLEDGE_MANAGE` hoặc `KNOWLEDGE_QUERY` ⚙ SCOPE_DOC")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_11_08(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    byte[] bytes = service.file(Long.parseLong(id), Long.parseLong(jwt.getSubject()));
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"knowledge-" + id + ".txt\"")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(bytes);
  }

  @GetMapping({
    "/api/assistant/knowledge/documents/{id}/processing",
    "/api/t/assistant/knowledge/documents/{id}/processing"
  })
  public ApiResponse<Map<String, Object>> processing(@PathVariable long id) {
    return ApiResponse.ok(service.processingStatus(id, currentUser()));
  }

  @DeleteMapping({
    "/api/assistant/knowledge/documents/{id}",
    "/api/t/assistant/knowledge/documents/{id}"
  })
  @Operation(
      operationId = "ep_11_09",
      summary = "Xoá tài liệu và gỡ khỏi kho véc-tơ",
      description = "EP-11-09 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Void> ep_11_09(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteDocument(Long.parseLong(id), Long.parseLong(jwt.getSubject()));
    return ApiResponse.ok(null);
  }

  @GetMapping({"/api/assistant/config", "/api/t/assistant/config"})
  @Operation(
      operationId = "ep_11_10",
      summary = "Trạng thái khoá mô hình ngôn ngữ — chỉ hiện dạng che",
      description = "EP-11-10 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_10(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(service.config(currentUser()));
  }

  @PutMapping({"/api/assistant/config", "/api/t/assistant/config"})
  @Operation(
      operationId = "ep_11_11",
      summary = "Lưu khoá riêng của tenant, mã hoá AES-256-GCM",
      description = "EP-11-11 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_11(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(service.saveConfig(currentUser(), request));
  }

  @DeleteMapping({"/api/assistant/config", "/api/t/assistant/config"})
  @Operation(
      operationId = "ep_11_12",
      summary = "Gỡ khoá riêng, quay về khoá nền tảng",
      description = "EP-11-12 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_12(
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteConfig(currentUser());
    return ApiResponse.ok(null);
  }

  @PostMapping({"/api/assistant/config/test", "/api/t/assistant/config/test"})
  @Operation(
      operationId = "ep_11_13",
      summary = "Kiểm khoá bằng một yêu cầu thử",
      description = "EP-11-13 · Quyền: `KNOWLEDGE_MANAGE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_13(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.testConfig(currentUser(), request == null ? null : (String) request.get("apiKey")));
  }

  @GetMapping({"/api/assistant/usage", "/api/t/assistant/usage"})
  public ApiResponse<Map<String, Object>> usage(@RequestParam(required = false) String month) {
    return ApiResponse.ok(service.usage(currentUser(), month));
  }

  @GetMapping({"/api/assistant/sources/{id}", "/api/t/assistant/sources/{id}"})
  public ApiResponse<Map<String, Object>> source(
      @PathVariable long id, @RequestParam(defaultValue = "0") long generation) {
    return ApiResponse.ok(service.sourceAvailability(id, currentUser(), generation));
  }

  @GetMapping({"/api/assistant/related-documents", "/api/t/assistant/related-documents"})
  public ApiResponse<List<Map<String, Object>>> related(
      @RequestParam(required = false) Long formId, @RequestParam(required = false) Long ticketId) {
    return ApiResponse.ok(service.relatedDocuments(currentUser(), formId, ticketId));
  }

  @GetMapping({
    "/api/assistant/knowledge/documents/{id}/chunks",
    "/api/t/assistant/knowledge/documents/{id}/chunks"
  })
  public ApiResponse<List<Map<String, Object>>> chunks(
      @PathVariable long id, @RequestParam MultiValueMap<String, String> params) {
    Map<String, Object> result =
        service.chunksPage(
            id,
            currentUser(),
            page(params, "page", 0),
            page(params, "size", 20),
            Boolean.parseBoolean(params.getFirst("flaggedOnly")));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"),
        (com.doan.sflow.response.PageMeta) result.get("meta"));
  }

  @GetMapping({"/api/assistant/sessions", "/api/t/assistant/sessions"})
  @Operation(
      operationId = "ep_11_14",
      summary = "Các phiên hỏi đáp của chính mình",
      description = "EP-11-14 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_11_14(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result =
        service.sessionsPage(
            currentUser(),
            page(queryParameters, "page", 0),
            page(queryParameters, "size", 20),
            queryParameters.getFirst("from"),
            queryParameters.getFirst("to"));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"),
        (com.doan.sflow.response.PageMeta) result.get("meta"));
  }

  @PostMapping({"/api/assistant/sessions", "/api/t/assistant/sessions"})
  @Operation(
      operationId = "ep_11_15",
      summary = "Tạo phiên hỏi đáp mới",
      description = "EP-11-15 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_15(
      @AuthenticationPrincipal Jwt jwt,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.createSession(
            Long.parseLong(jwt.getSubject()),
            request == null ? null : (String) request.get("title")));
  }

  @PutMapping({"/api/assistant/sessions/{id}", "/api/t/assistant/sessions/{id}"})
  public ApiResponse<Map<String, Object>> rename(
      @PathVariable long id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.renameSession(
            id, currentUser(), request == null ? null : String.valueOf(request.get("title"))));
  }

  @DeleteMapping({"/api/assistant/sessions/{id}", "/api/t/assistant/sessions/{id}"})
  @Operation(
      operationId = "ep_11_16",
      summary = "Xoá một phiên và tin nhắn của nó",
      description = "EP-11-16 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Void> ep_11_16(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    service.deleteSession(Long.parseLong(id), Long.parseLong(jwt.getSubject()));
    return ApiResponse.ok(null);
  }

  @GetMapping({"/api/assistant/sessions/{id}/messages", "/api/t/assistant/sessions/{id}/messages"})
  @Operation(
      operationId = "ep_11_17",
      summary = "Tin nhắn của một phiên",
      description = "EP-11-17 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_11_17(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result =
        service.messagesPage(
            Long.parseLong(id),
            currentUser(),
            page(queryParameters, "page", 0),
            page(queryParameters, "size", 20));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"),
        (com.doan.sflow.response.PageMeta) result.get("meta"));
  }

  @PostMapping({"/api/assistant/sessions/{id}/messages", "/api/t/assistant/sessions/{id}/messages"})
  @Operation(
      operationId = "ep_11_18",
      summary = "Hỏi trợ lý — danh tính từ phiên, 4 hàm tra cứu chỉ đọc",
      description = "EP-11-18 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_18(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        service.ask(
            Long.parseLong(id),
            Long.parseLong(jwt.getSubject()),
            request == null ? null : (String) request.get("question")));
  }

  @PutMapping({"/api/assistant/messages/{id}/rating", "/api/t/assistant/messages/{id}/rating"})
  @Operation(
      operationId = "ep_11_19",
      summary = "Đánh giá câu trả lời",
      description = "EP-11-19 · Quyền: `KNOWLEDGE_QUERY` ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_11_19(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable("id") String id,
      @RequestBody(required = false) Map<String, Object> request) {
    Object rating = request == null ? null : request.get("rating");
    return ApiResponse.ok(
        service.rate(
            Long.parseLong(id),
            Long.parseLong(jwt.getSubject()),
            rating == null ? null : String.valueOf(rating)));
  }

  private Long currentUser() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token) return Long.parseLong(token.getToken().getSubject());
    throw new BusinessException("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }

  private int page(MultiValueMap<String, String> params, String key, int fallback) {
    try {
      return Math.max(0, Integer.parseInt(params.getFirst(key)));
    } catch (Exception ignored) {
      return fallback;
    }
  }
}

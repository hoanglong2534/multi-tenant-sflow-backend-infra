package com.doan.sflow.ticket.api;

import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.ticket.service.TicketApplicationService;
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
import org.springframework.util.MultiValueMap;

@RestController
@RequestMapping("/api/tickets")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Tickets", description = "Soạn, gửi, tra cứu và xử lý đơn từ")
public class TicketContractController {
  private final TicketApplicationService service;

  public TicketContractController(TicketApplicationService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(
      operationId = "ep_08_08",
      summary = "Liệt kê đơn từ",
      description = "Hợp đồng EP-08-08; phân quyền dữ liệu theo 07 §1.6.")
  public ApiResponse<List<Map<String, Object>>> tickets(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) List<String> status,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String sort,
      @RequestParam MultiValueMap<String, String> allParams,
      @AuthenticationPrincipal Jwt jwt) {
    Map<String, Object> result =
        service.list(
            page,
            size,
            status == null || status.isEmpty() ? null : String.join(",", status),
            q,
            sort,
            ticketFilters(allParams, true),
            Long.parseLong(jwt.getSubject()));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  public record TicketSummary(
      long id,
      String ticketCode,
      FormSummary form,
      UserSummary creator,
      String submittedAt,
      String status,
      CurrentStep currentStep,
      UserSummary assignee,
      String dueDate,
      String overdue,
      int priority,
      int revisionsLeft,
      String lastRevisionComment) {}

  public record FormSummary(String formName, int version) {}

  public record UserSummary(long id, String fullName) {}

  public record CurrentStep(int stepNo, int stepCount, String stepName) {}

  private Map<String,String> ticketFilters(MultiValueMap<String,String> params, boolean includeDepartment) {
    Map<String,String> result = new java.util.LinkedHashMap<>();
    for (String key : List.of("categoryId","formId","submittedFrom","submittedTo","overdueOnly","handledBy","handledFrom","handledTo","completedFrom","completedTo","duration")) {
      List<String> values = params.get(key); if (values != null && !values.isEmpty()) result.put(key, String.join(",", values));
    }
    if (includeDepartment && params.get("departmentId") != null) result.put("departmentId", String.join(",", params.get("departmentId")));
    return result;
  }
}

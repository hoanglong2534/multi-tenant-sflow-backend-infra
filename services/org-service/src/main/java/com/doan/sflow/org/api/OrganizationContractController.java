package com.doan.sflow.org.api;

import com.doan.sflow.org.service.OrganizationService;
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
@RequestMapping("/api/orgs")
@SecurityRequirement(name = "bearerAuth")
@Tag(
    name = "Organization",
    description = "Cấp tổ chức, đơn vị, chức danh và nhận diện doanh nghiệp")
public class OrganizationContractController {
  private final OrganizationService service;

  public OrganizationContractController(OrganizationService service) {
    this.service = service;
  }

  @GetMapping("/departments")
  @Operation(
      operationId = "ep_05_06",
      summary = "Lấy danh sách đơn vị",
      description = "Hợp đồng EP-05-06; tenant lấy từ JWT claim.")
  public ApiResponse<List<Map<String, Object>>> departments(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) Long levelId,
      @RequestParam(required = false) Long parentId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "deptName,asc") String sort) {
    Map<String, Object> result = service.pagedDepartments(page, size, levelId, parentId, q, sort);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  public record DepartmentSummary(
      long id,
      String deptCode,
      String deptName,
      OrgLevelSummary level,
      DepartmentRef parent,
      UserRef manager,
      UserRef deputyManager,
      long memberCount,
      long childCount) {}

  public record OrgLevelSummary(long id, String levelName) {}

  public record DepartmentRef(long id, String deptName) {}

  public record UserRef(long id, String fullName) {}
}

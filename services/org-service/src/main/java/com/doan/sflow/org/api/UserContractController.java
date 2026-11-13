package com.doan.sflow.org.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.org.service.OrganizationService;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Users", description = "Hồ sơ nhân viên, tài khoản và vai trò")
public class UserContractController {
  private final OrganizationService service;

  public UserContractController(OrganizationService service) {
    this.service = service;
  }

  @GetMapping
  @Operation(
      operationId = "ep_05_22",
      summary = "Liệt kê nhân viên",
      description = "Hợp đồng EP-05-22; phân trang theo quy ước 07 §1.5.")
  public ApiResponse<List<Map<String, Object>>> users(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) List<String> status,
      @RequestParam(required = false) List<Long> departmentId,
      @RequestParam(required = false) List<Long> positionId,
      @RequestParam(required = false) List<Long> roleId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "createdAt,desc") String sort) {
    String[] parts = sort.split(",", -1);
    if (parts.length != 2 || !(parts[1].equals("asc") || parts[1].equals("desc")))
      throw new BusinessException("MSG-58", "Tham số sort không hợp lệ", HttpStatus.BAD_REQUEST);
    Map<String, Object> result =
        service.pagedUsers(
            page,
            size,
            status,
            departmentId,
            positionId,
            roleId,
            q,
            parts[0] + "," + parts[1]);
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  public record UserSummary(
      long id,
      String username,
      String fullName,
      String email,
      String avatarUrl,
      Department department,
      Position position,
      List<RoleSummary> roles,
      String status,
      String lockedUntil,
      String lastLoginAt) {}

  public record Department(long id, String deptName, boolean isManager) {}

  public record Position(long id, String positionName, int rankLevel) {}

  public record RoleSummary(long id, String roleName) {}
}

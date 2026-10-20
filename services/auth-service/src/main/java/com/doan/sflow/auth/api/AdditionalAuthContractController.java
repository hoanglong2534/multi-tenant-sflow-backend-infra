package com.doan.sflow.auth.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(
    name = "Xác thực và danh tính",
    description = "API tenant và System Admin: đăng nhập, hồ sơ, phiên và khôi phục mật khẩu.")
public class AdditionalAuthContractController {
  private final com.doan.sflow.auth.service.AuthService authService;

  public AdditionalAuthContractController(com.doan.sflow.auth.service.AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/api/admin/auth/logout")
  @Operation(
      operationId = "ep_04_02",
      summary = "Đăng xuất phạm vi nền tảng — ghi nhật ký",
      description = "EP-04-02 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_04_02(
      @RequestBody(required = false) Map<String, Object> request) {
    authService.platformLogout(currentJwt());
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/admin/auth/reset-password/verify")
  @Operation(
      operationId = "ep_04_04",
      summary = "Kiểm mã đặt lại trước khi hiện biểu mẫu — nền tảng",
      description = "EP-04-04 · Quyền: PUBLIC")
  public ApiResponse<Map<String, Object>> ep_04_04(
      @RequestBody(required = false) Map<String, Object> request) {
    String token = request == null ? null : (String) request.get("token");
    return ApiResponse.ok(Map.of("valid", authService.verifyPlatformResetToken(token)));
  }

  @PostMapping("/api/admin/auth/reset-password")
  @Operation(
      operationId = "ep_04_05",
      summary = "Đặt mật khẩu mới bằng mã dùng một lần — nền tảng",
      description = "EP-04-05 · Quyền: PUBLIC")
  public ApiResponse<Map<String, Object>> ep_04_05(
      @RequestBody(required = false) Map<String, Object> request) {
    if (request == null)
      throw new BusinessException(
          "MSG-58", "Thiếu dữ liệu đặt lại mật khẩu", HttpStatus.BAD_REQUEST);
    authService.resetPlatformPassword(
        (String) request.get("token"),
        (String) request.get("newPassword"),
        (String) request.get("confirmPassword"));
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/admin/auth/change-password")
  @Operation(
      operationId = "ep_04_06",
      summary = "Đổi mật khẩu của chính mình — nền tảng",
      description = "EP-04-06 · Quyền: SA ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_04_06(
      @RequestBody(required = false) Map<String, Object> request) {
    if (request == null)
      throw new BusinessException("MSG-58", "Thiếu dữ liệu đổi mật khẩu", HttpStatus.BAD_REQUEST);
    authService.changePlatformPassword(
        currentJwt(),
        (String) request.get("currentPassword"),
        (String) request.get("newPassword"),
        (String) request.get("confirmPassword"));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/admin/me")
  @Operation(
      operationId = "ep_04_07",
      summary = "Danh tính phiên nền tảng cho khung ứng dụng",
      description = "EP-04-07 · Quyền: SA ⚙ SELF")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_04_07(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(authService.platformMe(currentJwt()));
  }

  private Jwt currentJwt() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token) return token.getToken();
    throw new BusinessException("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }
}

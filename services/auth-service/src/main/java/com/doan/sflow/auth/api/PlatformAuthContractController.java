package com.doan.sflow.auth.api;

import com.doan.sflow.auth.api.dto.request.PlatformEmailRequest;
import com.doan.sflow.auth.api.dto.request.PlatformLoginRequest;
import com.doan.sflow.auth.api.dto.response.PlatformLoginResult;
import com.doan.sflow.auth.api.dto.response.PlatformUser;
import com.doan.sflow.auth.service.AuthContractService;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/auth")
@Tag(
    name = "Platform Authentication",
    description = "Đăng nhập và khôi phục tài khoản quản trị nền tảng")
@RequiredArgsConstructor
public class PlatformAuthContractController {
  private final AuthContractService authService;

  @PostMapping("/refresh")
  public ApiResponse<java.util.Map<String, Object>> refresh(
      @RequestBody RefreshRequest request) {
    return ApiResponse.ok(authService.refresh(null, request.refreshToken()));
  }

  @PostMapping("/login")
  @Operation(
      operationId = "ep_04_01",
      summary = "Đăng nhập nền tảng",
      description = "Hợp đồng EP-04-01; mã thông báo không có claim tenant.")
  public ApiResponse<PlatformLoginResult> login(@Valid @RequestBody PlatformLoginRequest request) {
    var result = authService.platformLogin(request.getUsername(), request.getPassword(), request.isIncludeRefreshToken());
    @SuppressWarnings("unchecked")
    var user = (java.util.Map<String, Object>) result.get("user");
    return ApiResponse.ok(
        new PlatformLoginResult(
            (String) result.get("token"),
            (String) result.get("expiresAt"),
            (String) result.get("refreshToken"),
            new PlatformUser(
                ((Number) user.get("id")).longValue(),
                (String) user.get("username"),
                (String) user.get("fullName"),
                "PLATFORM",
                (Boolean) user.get("mustChangePassword"))));
  }

  @PostMapping("/forgot-password")
  @Operation(
      operationId = "ep_04_03",
      summary = "Yêu cầu đặt lại mật khẩu nền tảng",
      description = "Hợp đồng EP-04-03.")
  public ApiResponse<Void> forgotPassword(@Valid @RequestBody PlatformEmailRequest request) {
    authService.forgotPlatformPassword(request.getEmail());
    return ApiResponse.ok(null);
  }
}

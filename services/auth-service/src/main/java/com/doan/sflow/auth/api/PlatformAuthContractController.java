package com.doan.sflow.auth.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.doan.sflow.auth.service.AuthService;

@RestController
@RequestMapping("/api/v1/admin/auth")
@Tag(name = "Platform Authentication", description = "Đăng nhập và khôi phục tài khoản quản trị nền tảng")
public class PlatformAuthContractController {
    private final AuthService authService;
    public PlatformAuthContractController(AuthService authService) { this.authService = authService; }
    @PostMapping("/login")
    @Operation(summary = "Đăng nhập nền tảng", description = "Hợp đồng EP-04-01; mã thông báo không có claim tenant.")
    public ApiResponse<PlatformLoginResult> login(@Valid @RequestBody LoginRequest request) {
        var result = authService.platformLogin(request.username(), request.password());
        @SuppressWarnings("unchecked") var user = (java.util.Map<String,Object>) result.get("user");
        return ApiResponse.ok(new PlatformLoginResult((String) result.get("token"), (String) result.get("expiresAt"),
                new PlatformUser(((Number)user.get("id")).longValue(), (String)user.get("username"), (String)user.get("fullName"), "PLATFORM", (Boolean)user.get("mustChangePassword"))));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Yêu cầu đặt lại mật khẩu nền tảng", description = "Hợp đồng EP-04-03.")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody EmailRequest request) {
        authService.forgotPlatformPassword(request.email());return ApiResponse.ok(null);
    }

    private BusinessException pending() {
        return new BusinessException("MSG-59", "API này mới khai báo contract, nghiệp vụ chưa được triển khai.",
                HttpStatus.NOT_IMPLEMENTED);
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) { }
    public record EmailRequest(@NotBlank @jakarta.validation.constraints.Email String email) { }
    @Schema(name = "PlatformLoginResult")
    public record PlatformLoginResult(String token, String expiresAt, PlatformUser user) { }
    public record PlatformUser(long id, String username, String fullName, String scope,
                               boolean mustChangePassword) { }
}

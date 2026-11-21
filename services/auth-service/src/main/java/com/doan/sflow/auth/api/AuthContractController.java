package com.doan.sflow.auth.api;

import com.doan.sflow.auth.service.AuthService;
import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Authentication", description = "Tenant sign-in and current identity")
public class AuthContractController {
  private final AuthService authService;

  public AuthContractController(AuthService authService) {
    this.authService = authService;
  }

  @GetMapping("/api/t/{tenantCode}/auth/login-info")
  @Operation(
      operationId = "ep_04_08",
      summary = "Get tenant branding for the sign-in screen",
      description = "Read active tenant branding from the public tenant registry.")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Tenant branding",
      content = @Content(schema = @Schema(implementation = LoginInfoEnvelope.class)))
  public ApiResponse<LoginInfo> loginInfo(
      @Parameter(example = "acme") @PathVariable String tenantCode) {
    return ApiResponse.ok(toLoginInfo(authService.loginInfo(tenantCode)));
  }

  @PostMapping("/api/t/{tenantCode}/auth/login")
  @Operation(
      operationId = "ep_04_09",
      summary = "Sign in to a tenant",
      description =
          "Verify tenant credentials and issue an 8-hour HS256 JWT with identity and tenant"
              + " claims.")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Bearer token",
      content = @Content(schema = @Schema(implementation = LoginEnvelope.class)))
  public ApiResponse<LoginResult> login(
      @PathVariable String tenantCode, @Valid @RequestBody LoginRequest request) {
    return ApiResponse.ok(
        toLoginResult(authService.login(tenantCode, request.username(), request.password())));
  }

  @PostMapping("/api/t/{tenantCode}/auth/forgot-password")
  @Operation(
      operationId = "ep_04_11",
      summary = "Request tenant password reset",
      description = "Public endpoint; does not reveal whether the account exists.")
  public ApiResponse<Void> forgotPassword(
      @PathVariable String tenantCode, @Valid @RequestBody EmailRequest request) {
    authService.forgotPassword(tenantCode, request.email());
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/t/{tenantCode}/auth/reset-password/verify")
  @Operation(operationId = "ep_04_12", summary = "Verify tenant password reset token")
  public ApiResponse<ResetTokenStatus> verifyReset(
      @PathVariable String tenantCode, @Valid @RequestBody ResetTokenRequest request) {
    boolean valid = authService.verifyResetToken(tenantCode, request.token());
    return ApiResponse.ok(
        new ResetTokenStatus(
            valid, valid ? authService.resetTokenExpiry(tenantCode, request.token()) : null));
  }

  @PostMapping("/api/t/{tenantCode}/auth/reset-password")
  @Operation(operationId = "ep_04_13", summary = "Set a new tenant password")
  public ApiResponse<Void> resetPassword(
      @PathVariable String tenantCode, @Valid @RequestBody NewPasswordRequest request) {
    authService.resetPassword(
        tenantCode, request.token(), request.newPassword(), request.confirmPassword());
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/t/me")
  @Operation(operationId = "ep_04_15", summary = "Get current tenant identity and permissions")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Current user context",
      content = @Content(schema = @Schema(implementation = MeEnvelope.class)))
  public ApiResponse<Me> me(@AuthenticationPrincipal Jwt jwt) {
    return ApiResponse.ok(toMe(authService.me(jwt)));
  }

  @PostMapping("/api/t/auth/logout")
  @Operation(operationId = "ep_04_10", summary = "Record tenant logout")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Logout recorded")
  public ApiResponse<Void> logout(@AuthenticationPrincipal Jwt jwt) {
    authService.logout(jwt);
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/t/auth/change-password")
  @Operation(operationId = "ep_04_14", summary = "Change current tenant password")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Void> changePassword(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
    authService.changePassword(
        jwt, request.currentPassword(), request.newPassword(), request.confirmPassword());
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/t/profile")
  @Operation(operationId = "ep_04_16", summary = "Get current user profile")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Profile> profile(@AuthenticationPrincipal Jwt jwt) {
    return ApiResponse.ok(toProfile(authService.profile(jwt)));
  }

  @PutMapping("/api/t/profile")
  @Operation(operationId = "ep_04_17", summary = "Update current user profile")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Profile> updateProfile(
      @AuthenticationPrincipal Jwt jwt, @RequestBody ProfileUpdate request) {
    Map<String, Object> values = new java.util.HashMap<>();
    values.put("phone", request.phone());
    values.put("gender", request.gender());
    values.put("birthDate", request.birthDate());
    values.put("language", request.language());
    return ApiResponse.ok(toProfile(authService.updateProfile(jwt, values)));
  }

  @PutMapping("/api/t/profile/avatar")
  @Operation(operationId = "ep_04_18", summary = "Upload profile avatar")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> updateAvatar(
      @AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file) {
    return ApiResponse.ok(authService.updateAvatar(jwt, file));
  }

  @DeleteMapping("/api/t/profile/avatar")
  @Operation(operationId = "ep_04_19", summary = "Delete profile avatar")
  public ApiResponse<Void> deleteAvatar(@AuthenticationPrincipal Jwt jwt) {
    authService.deleteAvatar(jwt);
    return ApiResponse.ok(null);
  }

  @PutMapping("/api/t/profile/language")
  @Operation(operationId = "ep_04_20", summary = "Update profile language")
  public ApiResponse<Void> updateLanguage(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LanguageRequest request) {
    authService.updateLanguage(jwt, request.language());
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/t/profile/privacy-notice-ack")
  @Operation(operationId = "ep_04_21", summary = "Acknowledge privacy notice")
  public ApiResponse<Void> acknowledgePrivacy(@AuthenticationPrincipal Jwt jwt) {
    authService.acknowledgePrivacyNotice(jwt);
    return ApiResponse.ok(null);
  }

  private LoginInfo toLoginInfo(Map<String, Object> m) {
    return new LoginInfo(
        (String) m.get("tenantCode"),
        (String) m.get("displayName"),
        (String) m.get("logoUrl"),
        (String) m.get("primaryColor"),
        (String) m.get("defaultLanguage"));
  }

  @SuppressWarnings("unchecked")
  private LoginResult toLoginResult(Map<String, Object> m) {
    Map<String, Object> u = (Map<String, Object>) m.get("user");
    return new LoginResult(
        (String) m.get("token"),
        (String) m.get("expiresAt"),
        (Boolean) m.get("mustChangePassword"),
        (Boolean) m.get("privacyNoticeRequired"),
        new LoginUser(
            ((Number) u.get("id")).longValue(),
            (String) u.get("username"),
            (String) u.get("fullName"),
            (String) u.get("language")));
  }

  @SuppressWarnings("unchecked")
  private Me toMe(Map<String, Object> m) {
    Map<String, Object> u = (Map<String, Object>) m.get("user"),
        t = (Map<String, Object>) m.get("tenant");
    List<ActingFor> actingFor = ((List<Map<String, Object>>) m.getOrDefault("actingFor", List.of()))
        .stream()
        .map(row -> new ActingFor(Objects.toString(row.get("fullName"), ""),
            Objects.toString(row.get("toDate"), "")))
        .toList();
    return new Me(
        new MeUser(
            ((Number) u.get("id")).longValue(),
            (String) u.get("username"),
            (String) u.get("fullName"),
            (String) u.get("avatarUrl"),
            (String) u.get("language"),
            u.get("departmentId") == null ? 0 : ((Number) u.get("departmentId")).longValue(),
            u.get("positionId") == null ? null : ((Number) u.get("positionId")).longValue()),
        new TenantBranding(
            (String) t.get("tenantCode"),
            (String) t.get("displayName"),
            (String) t.get("logoUrl"),
            (String) t.get("primaryColor")),
        (List<String>) m.get("permissions"),
        (Boolean) m.get("isTenantAdmin"),
        (List<Long>) m.get("managedDepartmentIds"),
        actingFor,
        (java.util.Map<String, Boolean>) m.get("modules"),
        (Boolean) m.get("mustChangePassword"),
        (Boolean) m.get("privacyNoticeRequired"));
  }

  private Profile toProfile(Map<String, Object> m) {
    return new Profile(
        ((Number) m.get("id")).longValue(),
        (String) m.get("username"),
        (String) m.get("full_name"),
        (String) m.get("email"),
        (String) m.get("phone"),
        (String) m.get("gender"),
        m.get("birth_date") == null ? null : m.get("birth_date").toString(),
        (String) m.get("avatar_url"),
        (String) m.get("department_name"),
        (String) m.get("position_name"),
        (List<String>) m.get("role_names"),
        (String) m.get("language"));
  }

  public record LoginRequest(
      @NotBlank @Size(max = 100) String username, @NotBlank @Size(max = 256) String password) {}

  public record EmailRequest(@NotBlank @jakarta.validation.constraints.Email String email) {}

  public record ResetTokenRequest(@NotBlank String token) {}

  public record NewPasswordRequest(
      @NotBlank String token, @NotBlank String newPassword, @NotBlank String confirmPassword) {}

  public record ChangePasswordRequest(
      @NotBlank String currentPassword,
      @NotBlank String newPassword,
      @NotBlank String confirmPassword) {}

  public record ResetTokenStatus(boolean valid, String expiresAt) {}

  public record Profile(
      long userId,
      String username,
      String fullName,
      String email,
      String phone,
      String gender,
      String dob,
      String avatarUrl,
      String departmentName,
      String positionName,
      List<String> roleNames,
      String language) {}

  public record ProfileUpdate(String phone, String gender, String birthDate, String language) {}

  public record AvatarRequest(@NotBlank String avatarUrl) {}

  public record LanguageRequest(@NotBlank String language) {}

  @Schema(name = "LoginInfo")
  public record LoginInfo(
      String tenantCode,
      String displayName,
      String logoUrl,
      String primaryColor,
      String defaultLanguage) {}

  @Schema(name = "LoginResult")
  public record LoginResult(
      String token,
      String expiresAt,
      boolean mustChangePassword,
      boolean privacyNoticeRequired,
      LoginUser user) {}

  public record LoginUser(long id, String username, String fullName, String language) {}

  @Schema(name = "CurrentIdentity")
  public record Me(
      MeUser user,
      TenantBranding tenant,
      List<String> permissions,
      boolean isTenantAdmin,
      List<Long> managedDepartmentIds,
      List<ActingFor> actingFor,
      Map<String, Boolean> modules,
      boolean mustChangePassword,
      boolean privacyNoticeRequired) {}

  public record ActingFor(String fullName, String toDate) {}

  public record MeUser(
      long id,
      String username,
      String fullName,
      String avatarUrl,
      String language,
      long departmentId,
      Long positionId) {}

  public record TenantBranding(
      String code, String displayName, String logoUrl, String primaryColor) {}

  @Schema(name = "LoginInfoResponse")
  public record LoginInfoEnvelope(boolean success, LoginInfo data, Object meta, ApiError error) {}

  @Schema(name = "LoginResponse")
  public record LoginEnvelope(boolean success, LoginResult data, Object meta, ApiError error) {}

  @Schema(name = "MeResponse")
  public record MeEnvelope(boolean success, Me data, Object meta, ApiError error) {}
}

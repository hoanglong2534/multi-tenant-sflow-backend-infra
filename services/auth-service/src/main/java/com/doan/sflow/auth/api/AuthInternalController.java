package com.doan.sflow.auth.api;

import com.doan.sflow.auth.service.PermissionCacheService;
import com.doan.sflow.response.ApiResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Điểm cuối nội bộ cho các service khác (type B — chỉ cần `X-Internal-Token`).
 * `POST /internal/permissions/evict` — buộc làm mới bộ đệm quyền của một người dùng
 * sau khi đổi chức danh, vai trò hoặc khoá tài khoản.
 */
@RestController
public class AuthInternalController {
  private final PermissionCacheService permissions;

  public AuthInternalController(PermissionCacheService permissions) {
    this.permissions = permissions;
  }

  @PostMapping("/internal/permissions/evict")
  public ApiResponse<Map<String, Object>> evict(@RequestBody(required = false) Map<String, Object> body) {
    Long userId = null;
    if (body != null && body.get("userId") != null) {
      try {
        userId = Long.valueOf(body.get("userId").toString());
      } catch (NumberFormatException ignored) {
        // bỏ qua — yêu cầu không hợp lệ chỉ được trả về đã xoá 0 mục
      }
    }
    if (userId != null) {
      permissions.evictUser(userId);
      return ApiResponse.ok(Map.of("evicted", userId));
    }
    return ApiResponse.ok(Map.of("evicted", 0));
  }
}

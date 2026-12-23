package com.doan.sflow.auth.service;

import com.doan.sflow.auth.repository.AuthContractRepository;
import com.doan.sflow.auth.repository.AuthUserRepository;
import com.doan.sflow.auth.repository.TenantAuditLogRepository;
import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.master.PasswordResetToken;
import com.doan.sflow.domain.master.PlatformAuditLog;
import com.doan.sflow.domain.master.SystemAdmin;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.PasswordResetTokenRepository;
import com.doan.sflow.master.repository.PlatformAuditLogRepository;
import com.doan.sflow.master.repository.SystemAdminRepository;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.master.repository.TenantRepository;
import com.doan.sflow.tenancy.TenantContext;
import com.doan.sflow.security.AccessTokenRevocationStore;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.Base64;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class AuthContractServiceImpl implements AuthContractService {
  static final long TOKEN_TTL = 8 * 60 * 60;
  private static final Logger log = LoggerFactory.getLogger(AuthContractService.class);

  /** Master DB — mọi truy cập đi qua repository JPA của DB master. */
  private final TenantRepository tenants;
  private final SystemAdminRepository admins;
  private final PasswordResetTokenRepository resetTokens;
  private final PlatformAuditLogRepository platformAudits;
  private final TenantPlanRepository tenantPlans;

  private final AuthContractRepository authRepository;
  private final AuthUserRepository users;
  private final TenantAuditLogRepository audits;
  private final JwtService jwtService;
  private final PermissionCacheService permissions;
  private final PasswordResetMailOutbox resetMail;
  private final RefreshSessions sessions;
  private final AccessTokenRevocationStore accessTokenRevocations;

  public Map<String, Object> refresh(String tenant, String token) {
    if (tenant == null) {
      return sessions.rotate(null, token, id -> admins.findById(id)
          .map(a -> new RefreshSessions.Account(a.getPasswordHash(), a.getStatus(), a.getLockedUntil()))
          .orElse(null));
    }
    validateTenantCode(tenant);
    requireTenantUsableForLogin(tenant);
    return withTenant(tenant, () -> sessions.rotate(tenant, token, id -> users.findById(id)
        .filter(u -> u.getDeletedAt() == null)
        .map(u -> new RefreshSessions.Account(u.getPasswordHash(), u.getStatus(), u.getLockedUntil()))
        .orElse(null)));
  }
  private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
  private final ObjectMapper mapper = new ObjectMapper();

  public Map<String, Object> loginInfo(String tenantCode) {
    validateTenantCode(tenantCode);
    // Doanh nghiệp tạm khoá hoặc hết hạn vẫn hiện tên, logo để người dùng biết đường liên hệ
    // (BE-55); chỉ doanh nghiệp chưa khởi tạo xong hoặc đã chấm dứt mới trả 404 MSG-32.
    Tenant tenant =
        tenants
            .findByCodeAndStatusIn(tenantCode, List.of("ACTIVE", "SUSPENDED", "EXPIRED"))
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND));
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("tenantCode", tenant.getCode());
    row.put(
        "displayName",
        tenant.getBrandingDisplayName() != null
            ? tenant.getBrandingDisplayName()
            : tenant.getDisplayName());
    row.put("logoUrl", tenant.getLogoUrl());
    row.put("primaryColor", tenant.getPrimaryColor());
    row.put("defaultLanguage", tenant.getDefaultLanguage());
    return row;
  }

  public Map<String, Object> login(String tenant, String username, String password) {
    return login(tenant, username, password, false);
  }

  public Map<String, Object> login(String tenant, String username, String password, boolean includeRefreshToken) {
    validateTenantCode(tenant);
    requireTenantUsableForLogin(tenant);
    if (username == null || username.isBlank() || password == null || password.isBlank()) {
      throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
    }
    // Pre-login requests carry the tenant in the URL; TenantFilter deliberately leaves
    // TenantContext unbound so the master registry stays reachable. Bind it only around the
    // tenant-database statements.
    return withTenant(tenant, () -> authenticateTenantUser(tenant, username, password, includeRefreshToken));
  }

  private Map<String, Object> authenticateTenantUser(
      String tenant, String username, String password, boolean includeRefreshToken) {
    Map<String, Object> user = findByUsername(username);
    if (user == null)
      throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
    Instant locked = instant(user.get("locked_until"));
    if (locked != null && locked.isAfter(Instant.now()))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    if (!passwords.matches(password, (String) user.get("password_hash"))) {
      int attempts = ((Number) user.getOrDefault("failed_login_attempts", 0)).intValue() + 1;
      users.markFailedLogin(
          ((Number) user.get("id")).longValue(),
          attempts,
          attempts >= 5 ? OffsetDateTime.now().plusSeconds(900) : null);
      throw error(
          attempts >= 5 ? "MSG-11" : "MSG-10",
          attempts >= 5
              ? "Tài khoản bị khóa 15 phút do đăng nhập sai"
              : "Tên đăng nhập hoặc mật khẩu không đúng",
          HttpStatus.UNAUTHORIZED);
    }
    if (!"ACTIVE".equals(user.get("status")))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    long id = ((Number) user.get("id")).longValue();
    users.markSuccessfulLogin(id, OffsetDateTime.now());
    tenantAudit(id, "LOGIN", "SESSION", Map.of("username", username));
    Map<String, Object> result = new LinkedHashMap<>();
    if (includeRefreshToken) {
      result.putAll(sessions.start(tenant, id, (String) user.get("password_hash")));
    } else {
      JwtService.IssuedToken access = jwtService.issueTenantToken(id, tenant, TOKEN_TTL);
      accessTokenRevocations.markIssued(tenant, id, access.issuedAt());
      result.put("token", access.value());
      result.put("expiresAt", access.issuedAt().plusSeconds(TOKEN_TTL).toString());
    }
    result.putAll(Map.of(
        "mustChangePassword",
        Boolean.TRUE.equals(user.get("must_change_password")),
        "privacyNoticeRequired",
        !Boolean.TRUE.equals(user.get("privacy_notice_ack")),
        "user",
        Map.of(
            "id",
            id,
            "username",
            username,
            "fullName",
            Objects.toString(user.get("full_name"), ""),
            "language",
            Objects.toString(user.get("language"), "vi"))));
    return result;
  }

  @Transactional
  public Map<String, Object> platformLogin(String username, String password) {
    return platformLogin(username, password, false);
  }

  @Transactional
  public Map<String, Object> platformLogin(String username, String password, boolean includeRefreshToken) {
    SystemAdmin admin = admins.findByUsername(username).orElse(null);
    if (admin == null) {
      platformLoginAudit(null, "LOGIN_FAILED", username);
      throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
    }
    Instant locked = admin.getLockedUntil() == null ? null : admin.getLockedUntil().toInstant();
    if (locked != null && locked.isAfter(Instant.now()))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    if (!passwords.matches(password, admin.getPasswordHash())) {
      platformLoginAudit(admin.getId(), "LOGIN_FAILED", username);
      int attempts = admin.getFailedLoginAttempts() + 1;
      admins.markFailedLogin(
          admin.getId(),
          attempts,
          attempts >= 5 ? OffsetDateTime.now().plusSeconds(900) : null);
      throw error(
          attempts >= 5 ? "MSG-11" : "MSG-10",
          attempts >= 5
              ? "Tài khoản bị khóa 15 phút do đăng nhập sai"
              : "Tên đăng nhập hoặc mật khẩu không đúng",
          HttpStatus.UNAUTHORIZED);
    }
    if (!"ACTIVE".equals(admin.getStatus()))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    long id = admin.getId();
    platformLoginAudit(id, "LOGIN", username);
    admins.markSuccessfulLogin(id, OffsetDateTime.now());
    Map<String, Object> result = new LinkedHashMap<>();
    if (includeRefreshToken) {
      result.putAll(sessions.start(null, id, admin.getPasswordHash()));
    } else {
      JwtService.IssuedToken access = jwtService.issuePlatformToken(id, TOKEN_TTL);
      accessTokenRevocations.markIssued(null, id, access.issuedAt());
      result.put("token", access.value());
      result.put("expiresAt", access.issuedAt().plusSeconds(TOKEN_TTL).toString());
    }
    result.putAll(Map.of(
        "user",
        Map.of(
            "id",
            id,
            "username",
            username,
            "fullName",
            Objects.toString(admin.getFullName(), ""),
            "scope",
            "PLATFORM",
            "mustChangePassword",
            admin.isMustChangePassword())));
    return result;
  }

  private void platformLoginAudit(Long actorId, String action, String username) {
    platformAudits.save(
        PlatformAuditLog.builder()
            .actorAdminId(actorId)
            .action(action)
            .detail(mapper.writeValueAsString(Map.of("username", Objects.toString(username, ""))))
            .createdAt(OffsetDateTime.now())
            .build());
  }

  /**
   * Ghi nhật ký doanh nghiệp mà không làm hỏng luồng nghiệp vụ chính (BE-89). Bảng nhật ký nằm
   * trong cùng CSDL tenant với bảng `users`, nên phải gọi khi TenantContext đang được gắn.
   */
  private void tenantAudit(long actor, String action, String entityType, Object detail) {
    try {
      writeTenantAudit(actor, action, entityType, detail);
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} actor={}", action, actor, ex);
    }
  }

  private void writeTenantAudit(long actor, String action, String entityType, Object detail) {
    audits.save(
        TenantAuditLog.builder()
            .actorUserId(actor)
            .action(action)
            .entityType(entityType)
            .detail(mapper.writeValueAsString(detail))
            .createdAt(OffsetDateTime.now())
            .build());
  }

  public Map<String, Object> platformMe(Jwt jwt) {
    requirePlatformToken(jwt);
    long id = subject(jwt);
    SystemAdmin admin =
        admins.findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy quản trị viên", HttpStatus.NOT_FOUND));
    if (!"ACTIVE".equals(admin.getStatus()))
      throw error("MSG-30", "Tài khoản không hoạt động", HttpStatus.FORBIDDEN);
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", admin.getId());
    row.put("username", admin.getUsername());
    row.put("fullName", admin.getFullName());
    row.put("email", admin.getEmail());
    row.put("scope", "PLATFORM");
    row.put("mustChangePassword", admin.isMustChangePassword());
    row.put("status", admin.getStatus());
    return row;
  }

  @Transactional
  public void changePlatformPassword(Jwt jwt, String current, String next, String confirmation) {
    if (!Objects.equals(next, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(next);
    Map<String, Object> admin = platformMe(jwt);
    long id = ((Number) admin.get("id")).longValue();
    SystemAdmin entity =
        admins.findById(id)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy quản trị viên", HttpStatus.NOT_FOUND));
    if (!passwords.matches(current, entity.getPasswordHash()))
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    admins.changePassword(id, passwords.encode(next));
    accessTokenRevocations.markIssued(null, id, Instant.now());
  }

  @Transactional
  public void platformLogout(Jwt jwt) {
    requirePlatformToken(jwt);
    sessions.revoke(jwt);
    platformAudits.save(
        PlatformAuditLog.builder()
            .actorAdminId(subject(jwt))
            .action("LOGOUT")
            .detail("{}")
            .createdAt(OffsetDateTime.now())
            .build());
  }

  public Map<String, Object> me(Jwt jwt) {
    String tenant = requireTenantToken(jwt);
    long id = subject(jwt);
    requireActiveTenant(tenant);
    Map<String, Object> user = requireUser(id);
    Map<String, Object> identity = new LinkedHashMap<>();
    identity.put("id", id);
    identity.put("username", user.get("username"));
    identity.put("fullName", user.get("full_name"));
    identity.put("avatarUrl", user.get("avatar_url"));
    identity.put("language", user.get("language"));
    identity.put("departmentId", user.get("department_id"));
    identity.put("positionId", user.get("position_id"));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("user", identity);
    // The API contract serializes permissions as a JSON array; expose a stable List
    // instead of the Set returned by the permission cache (AuthContractController.toMe
    // maps this field to List<String>).
    Set<String> userPermissions = permissions.getPermissions(id, tenant);
    result.put("permissions", userPermissions.stream().sorted().toList());
    result.put("tenant", loginInfo(tenant));
    result.put("isTenantAdmin", isTenantAdmin(id));
    result.put("managedDepartmentIds", authRepository.findManagedDepartmentIds(id));
    result.put("actingFor", authRepository.findActingFor(id));
    // Giữ ngữ nghĩa bản deploy: features lấy từ service_packages của tenants.package_id, không phải
    // gói trong kỳ thuê bao hiện hành (khác với hàm dùng cho hạn mức ở nơi khác).
    TenantPlan plan = tenantPlans.findPackageFeaturesByTenantCode(tenant);
    result.put("modules", Map.of(
        "tickets", plan.isTicketsEnabled(),
        "report", plan.isReportEnabled(),
        "ai", plan.isAiEnabled()));
    result.put("mustChangePassword", user.get("must_change_password"));
    result.put("privacyNoticeRequired", !Boolean.TRUE.equals(user.get("privacy_notice_ack")));
    return result;
  }

  public Map<String, Object> profile(Jwt jwt) {
    requireTenantToken(jwt);
    Map<String, Object> u = requireUser(subject(jwt));
    Map<String, Object> p = new LinkedHashMap<>();
    for (String k : List.of("id", "username", "full_name", "email", "phone", "language", "gender", "birth_date", "avatar_url"))
      p.put(k, u.get(k));
    Object departmentId = u.get("department_id");
    Object positionId = u.get("position_id");
    p.put("department_name", departmentId == null ? null
        : authRepository.findDepartmentName(((Number) departmentId).longValue()));
    p.put("position_name", positionId == null ? null
        : authRepository.findPositionName(((Number) positionId).longValue()));
    p.put("role_names", authRepository.findRoleNames(subject(jwt)));
    return p;
  }

  @Transactional
  public Map<String, Object> updateProfile(Jwt jwt, Map<String, Object> input) {
    requireTenantToken(jwt);
    long id = subject(jwt);
    String phone = stringValue(input.get("phone"));
    if (phone != null && phone.length() > 20)
      throw error("MSG-58", "Số điện thoại không hợp lệ", HttpStatus.BAD_REQUEST);
    String gender = stringValue(input.get("gender"));
    if (gender != null && gender.length() > 30)
      throw error("MSG-58", "Giới tính không hợp lệ", HttpStatus.BAD_REQUEST);
    String birthDate = stringValue(input.get("birthDate"));
    if (birthDate != null && !birthDate.isBlank())
      try {
        LocalDate parsed = LocalDate.parse(birthDate);
        if (parsed.isAfter(LocalDate.now()))
          throw error("MSG-58", "Ngày sinh không được ở tương lai", HttpStatus.BAD_REQUEST);
      } catch (java.time.format.DateTimeParseException e) {
        throw error("MSG-58", "Ngày sinh không hợp lệ", HttpStatus.BAD_REQUEST);
      }
    String language = input.get("language") == null ? "vi" : stringValue(input.get("language"));
    if (!Set.of("vi", "en").contains(language))
      throw error("MSG-58", "Ngôn ngữ không hợp lệ", HttpStatus.BAD_REQUEST);
    users.updateProfile(
        id,
        phone,
        gender,
        birthDate == null ? null : LocalDate.parse(birthDate),
        language,
        OffsetDateTime.now());
    return profile(jwt);
  }

  @Transactional
  public void updateLanguage(Jwt jwt, String language) {
    requireTenantToken(jwt);
    if (language == null || !Set.of("vi", "en").contains(language))
      throw error("MSG-58", "Ngôn ngữ không hợp lệ", HttpStatus.BAD_REQUEST);
    users.updateLanguage(subject(jwt), language, OffsetDateTime.now());
  }

  @Transactional
  public void deleteAvatar(Jwt jwt) {
    requireTenantToken(jwt);
    users.clearAvatar(subject(jwt), OffsetDateTime.now());
  }

  /** Ảnh đại diện được lưu dưới dạng data URL trong `users.avatar_url` (BE-87). */
  @Transactional
  public Map<String, Object> updateAvatar(Jwt jwt, MultipartFile file) {
    requireTenantToken(jwt);
    if (file == null || file.isEmpty() || file.getSize() > 2 * 1024 * 1024)
      throw error("MSG-84", "Ảnh đại diện tối đa 2 MB", HttpStatus.BAD_REQUEST);
    String filename = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    String type;
    if (filename.endsWith(".png")) type = "image/png";
    else if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) type = "image/jpeg";
    else throw error("MSG-84", "Chỉ nhận ảnh đại diện PNG hoặc JPEG", HttpStatus.BAD_REQUEST);
    byte[] bytes;
    try {
      bytes = file.getBytes();
      BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
      if (image == null || image.getWidth() < 1 || image.getHeight() < 1)
        throw error("MSG-84", "Ảnh đại diện không hợp lệ", HttpStatus.BAD_REQUEST);
    } catch (java.io.IOException ex) {
      throw error("MSG-84", "Không đọc được ảnh đại diện", HttpStatus.BAD_REQUEST);
    }
    String avatarUrl = "data:" + type + ";base64," + Base64.getEncoder().encodeToString(bytes);
    users.updateAvatar(subject(jwt), avatarUrl, OffsetDateTime.now());
    return Map.of("avatarUrl", avatarUrl);
  }

  @Transactional
  public void acknowledgePrivacyNotice(Jwt jwt) {
    requireTenantToken(jwt);
    users.acknowledgePrivacyNotice(subject(jwt), OffsetDateTime.now());
  }

  @Transactional
  public void changePassword(Jwt jwt, String current, String next) {
    changePassword(jwt, current, next, next);
  }

  @Transactional
  public void changePassword(Jwt jwt, String current, String next, String confirmation) {
    String tenant = requireTenantToken(jwt);
    if (!Objects.equals(next, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(next);
    if (current == null || current.isBlank())
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    long id = subject(jwt);
    Map<String, Object> user = requireUser(id);
    if (!passwords.matches(current, (String) user.get("password_hash")))
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    users.changePassword(id, passwords.encode(next), OffsetDateTime.now());
    accessTokenRevocations.markIssued(tenant, id, Instant.now());
  }

  @Transactional
  public void logout(Jwt jwt) {
    requireTenantToken(jwt);
    sessions.revoke(jwt);
    writeTenantAudit(subject(jwt), "LOGOUT", "SESSION", Map.of());
  }

  public void forgotPassword(String tenant, String email) {
    validateTenantCode(tenant);
    requireActiveTenant(tenant);
    if (email == null || email.isBlank()) return;
    com.doan.sflow.auth.repository.AuthEmailUser user =
        withTenant(tenant, () -> authRepository.findActiveUserByEmail(email));
    if (user == null) return;
    String raw = storeResetToken(user.id(), null, tenant);
    String tenantName = tenants.findByCode(tenant)
        .map(t -> Objects.toString(t.getDisplayName(), tenant)).orElse(tenant);
    resetMail.enqueueTenantReset(
        Objects.toString(user.email(), email),
        Objects.toString(user.fullName(), ""),
        tenantName,
        tenant,
        raw,
        Objects.toString(user.language(), "vi"));
  }

  @Transactional
  public boolean verifyResetToken(String tenant, String rawToken) {
    return validResetToken(rawToken, tenant) != null;
  }

  public String resetTokenExpiry(String tenant, String rawToken) {
    PasswordResetToken token = validResetToken(rawToken, tenant);
    return token == null ? null : token.getExpiresAt().toString();
  }

  /**
   * The reset token lives in the master database while the password lives in the tenant database.
   * One Spring transaction cannot span two databases, so the two writes commit separately.
   */
  public void resetPassword(
      String tenant, String rawToken, String newPassword, String confirmation) {
    if (!Objects.equals(newPassword, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(newPassword);
    PasswordResetToken token = validResetToken(rawToken, tenant);
    if (token == null)
      throw error("MSG-16", "Mã đặt lại không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
    long user = token.getUserId();
    withTenant(
        tenant,
        () -> {
          users.resetPassword(user, passwords.encode(newPassword), OffsetDateTime.now());
          return null;
        });
    resetTokens.markUsed(token.getId());
    permissions.evict(user, tenant);
    accessTokenRevocations.markIssued(tenant, user, Instant.now());
  }

  @Transactional
  public void forgotPlatformPassword(String email) {
    if (email == null || email.isBlank()) return;
    admins.findFirstByEmailIgnoreCaseAndStatus(email, "ACTIVE")
        .ifPresent(admin -> {
          String raw = storeResetToken(null, admin.getId(), null);
          resetMail.enqueuePlatformReset(
              Objects.toString(admin.getEmail(), email),
              Objects.toString(admin.getFullName(), ""),
              raw);
        });
  }

  @Transactional
  public boolean verifyPlatformResetToken(String rawToken) {
    return validResetToken(rawToken, null) != null;
  }

  @Transactional
  public void resetPlatformPassword(String rawToken, String next, String confirmation) {
    if (!Objects.equals(next, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(next);
    PasswordResetToken token = validResetToken(rawToken, null);
    if (token == null || token.getAdminId() == null)
      throw error("MSG-16", "Mã đặt lại không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
    admins.resetPassword(token.getAdminId(), passwords.encode(next));
    resetTokens.markUsed(token.getId());
    accessTokenRevocations.markIssued(null, token.getAdminId(), Instant.now());
  }

  /** Lưu mã băm và trả lại mã gốc để xếp thư đặt lại (mã gốc không lưu ở đâu khác). */
  private String storeResetToken(Long userId, Long adminId, String tenant) {
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    resetTokens.save(
        PasswordResetToken.builder()
            .tokenHash(sha256(raw))
            .userId(userId)
            .adminId(adminId)
            .tenantCode(tenant)
            .expiresAt(OffsetDateTime.now().plusMinutes(30))
            .used(false)
            .build());
    return raw;
  }

  private PasswordResetToken validResetToken(String raw, String tenant) {
    if (raw == null || raw.isBlank() || raw.length() > 200) return null;
    return resetTokens.findValid(sha256(raw), tenant, OffsetDateTime.now()).orElse(null);
  }

  private String sha256(String raw) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception ex) {
      throw error("MSG-59", "Không thể xử lý mã đặt lại", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private void validatePassword(String raw) {
    if (raw == null
        || raw.length() < 8
        || raw.length() > 128
        || raw.chars().noneMatch(Character::isLetter)
        || raw.chars().noneMatch(Character::isDigit))
      throw error(
          "MSG-25",
          "Mật khẩu phải có ít nhất 8 ký tự, gồm chữ cái và chữ số",
          HttpStatus.BAD_REQUEST);
  }

  private void validateTenantCode(String tenant) {
    if (tenant == null || !tenant.matches("[a-z0-9][a-z0-9-]{0,29}"))
      throw error("MSG-32", "Mã tổ chức không hợp lệ", HttpStatus.NOT_FOUND);
  }

  /**
   * Binds TenantContext for the duration of {@code work} and restores the previous value. Calls
   * authenticated with a tenant JWT already have the context bound by TenantFilter; this helper
   * covers the public pre-login flows where the tenant code only exists in the URL.
   */
  private <T> T withTenant(String tenant, Supplier<T> work) {
    String previous = TenantContext.current();
    try {
      TenantContext.set(tenant);
      return work.get();
    } finally {
      if (previous == null) TenantContext.clear();
      else TenantContext.set(previous);
    }
  }

  private void requireActiveTenant(String tenant) {
    if (tenants.findByCodeAndStatus(tenant, "ACTIVE").isEmpty())
      throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
  }

  /**
   * Doanh nghiệp cần vào được trang đăng nhập và báo lý do rõ ràng khi không thể sử dụng (BE-55):
   * tạm khoá → `MSG-13`, hết hạn → `MSG-14` kèm ngày; chưa khởi tạo xong hoặc đã chấm dứt
   * thì coi như không tồn tại (`MSG-32`).
   */
  private void requireTenantUsableForLogin(String tenant) {
    Tenant row =
        tenants.findByCode(tenant)
            .orElseThrow(() -> error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND));
    String status = Objects.toString(row.getStatus(), "");
    String name = Objects.toString(row.getDisplayName(), tenant);
    switch (status) {
      case "ACTIVE" -> { return; }
      case "SUSPENDED" -> throw error(
          "MSG-13",
          "Doanh nghiệp " + name + " đang tạm khoá nên hiện không đăng nhập được. Vui lòng liên hệ bộ phận hỗ trợ.",
          HttpStatus.FORBIDDEN);
      case "EXPIRED" -> throw error(
          "MSG-14",
          "Dịch vụ của doanh nghiệp " + name + " đã hết hạn"
              + (row.getExpireDate() == null ? "" : " ngày " + row.getExpireDate())
              + ". Vui lòng liên hệ bộ phận hỗ trợ để gia hạn.",
          HttpStatus.FORBIDDEN);
      default -> throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
    }
  }

  private String requireTenantToken(Jwt jwt) {
    if (jwt == null || jwt.getClaimAsString("tenant") == null)
      throw error("MSG-16", "Mã thông báo không thuộc phạm vi tenant", HttpStatus.FORBIDDEN);
    return jwt.getClaimAsString("tenant");
  }

  private void requirePlatformToken(Jwt jwt) {
    if (jwt == null || jwt.getClaimAsString("tenant") != null)
      throw error("MSG-16", "Mã thông báo không thuộc phạm vi nền tảng", HttpStatus.FORBIDDEN);
  }

  private long subject(Jwt jwt) {
    try {
      return Long.parseLong(jwt.getSubject());
    } catch (Exception e) {
      throw error("MSG-16", "Mã thông báo không hợp lệ", HttpStatus.UNAUTHORIZED);
    }
  }

  private String stringValue(Object value) {
    return value == null ? null : value.toString().trim();
  }

  private Map<String, Object> findByUsername(String username) {
    return users.findByUsernameForUpdate(username).map(AuthContractServiceImpl::userMap).orElse(null);
  }

  private Map<String, Object> requireUser(long id) {
    return users.findUserById(id)
        .map(AuthContractServiceImpl::userMap)
        .orElseThrow(() -> error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND));
  }

  /** Giữ nguyên tên khoá snake_case để các luồng đọc/kiểm tra cũ không đổi hợp đồng. */
  private static Map<String, Object> userMap(User u) {
    Map<String, Object> row = new HashMap<>();
    row.put("id", u.getId());
    row.put("username", u.getUsername());
    row.put("password_hash", u.getPasswordHash());
    row.put("full_name", u.getFullName());
    row.put("email", u.getEmail());
    row.put("phone", u.getPhone());
    row.put("gender", u.getGender());
    row.put("birth_date", u.getBirthDate());
    row.put("avatar_url", u.getAvatarUrl());
    row.put("language", u.getLanguage());
    row.put("department_id", u.getDepartment() == null ? null : u.getDepartment().getId());
    row.put("position_id", u.getPosition() == null ? null : u.getPosition().getId());
    row.put("status", u.getStatus());
    row.put("must_change_password", u.getMustChangePassword());
    row.put("privacy_notice_ack", u.getPrivacyNoticeAck());
    row.put("failed_login_attempts", u.getFailedLoginAttempts());
    row.put("locked_until", u.getLockedUntil());
    row.put("last_login_at", u.getLastLoginAt());
    return row;
  }

  /**
   * Quản trị doanh nghiệp xác định theo vai trò, không theo mã quyền: `TENANT_ADMIN`
   * không còn nằm trong danh mục quyền (BE-64) nên không được xuất hiện ở `permissions`.
   */
  private boolean isTenantAdmin(long userId) {
    return authRepository.isTenantAdmin(userId);
  }

  private BusinessException error(String code, String message, HttpStatus status) {
    return new BusinessException(code, message, status);
  }

  private Instant instant(Object value) {
    if (value == null) return null;
    if (value instanceof Timestamp t) return t.toInstant();
    if (value instanceof java.time.OffsetDateTime t) return t.toInstant();
    if (value instanceof Instant t) return t;
    return Instant.parse(value.toString());
  }
}

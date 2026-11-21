package com.doan.sflow.auth.service;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.tenancy.TenantContext;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.Base64;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private static final long TOKEN_TTL = 8 * 60 * 60;
  private static final Logger log = LoggerFactory.getLogger(AuthService.class);
  private final JdbcTemplate jdbc;
  /**
   * Master database (tenant registry, platform admins, reset tokens, packages). The routing
   * datasource {@link #jdbc} points at the tenant database whenever TenantContext is set, so
   * master-table reads must never go through it.
   */
  private final JdbcTemplate masterJdbc;

  private final JwtService jwtService;
  private final PermissionCacheService permissions;
  private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();

  @Autowired
  public AuthService(
      JdbcTemplate jdbc,
      @Qualifier("tenantPool") DataSource tenantPool,
      JwtService jwtService,
      PermissionCacheService permissions) {
    this(jdbc, new JdbcTemplate(tenantPool), jwtService, permissions);
  }

  AuthService(
      JdbcTemplate jdbc,
      JdbcTemplate masterJdbc,
      JwtService jwtService,
      PermissionCacheService permissions) {
    this.jdbc = jdbc;
    this.masterJdbc = masterJdbc;
    this.jwtService = jwtService;
    this.permissions = permissions;
  }

  public Map<String, Object> loginInfo(String tenantCode) {
    validateTenantCode(tenantCode);
    try {
      // Doanh nghiệp tạm khoá hoặc hết hạn vẫn hiện tên, logo để người dùng biết đường liên hệ
      // (BE-55); chỉ doanh nghiệp chưa khởi tạo xong hoặc đã chấm dứt mới trả 404 MSG-32.
      return masterJdbc.queryForMap(
          "select code as \"tenantCode\", coalesce(branding_display_name,display_name) as"
              + " \"displayName\", logo_url as \"logoUrl\", primary_color as \"primaryColor\","
              + " default_language as \"defaultLanguage\" from public.tenants where code=? and"
              + " status in ('ACTIVE','SUSPENDED','EXPIRED')",
          tenantCode);
    } catch (org.springframework.dao.EmptyResultDataAccessException e) {
      throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
    }
  }

  public Map<String, Object> login(String tenant, String username, String password) {
    validateTenantCode(tenant);
    requireTenantUsableForLogin(tenant);
    if (username == null || username.isBlank() || password == null || password.isBlank()) {
      throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
    }
    // Pre-login requests carry the tenant in the URL; TenantFilter deliberately leaves
    // TenantContext unbound so the master registry stays reachable. Bind it only around the
    // tenant-database statements.
    return withTenant(tenant, () -> authenticateTenantUser(tenant, username, password));
  }

  private Map<String, Object> authenticateTenantUser(
      String tenant, String username, String password) {
    Map<String, Object> user = findByUsername(username);
    if (user == null)
      throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
    Instant locked = instant(user.get("locked_until"));
    if (locked != null && locked.isAfter(Instant.now()))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    if (!passwords.matches(password, (String) user.get("password_hash"))) {
      int attempts = ((Number) user.getOrDefault("failed_login_attempts", 0)).intValue() + 1;
      jdbc.update(
          "update users set failed_login_attempts=?, locked_until=? where id=?",
          attempts,
          attempts >= 5 ? Timestamp.from(Instant.now().plusSeconds(900)) : null,
          user.get("id"));
      throw error(
          attempts >= 5 ? "MSG-11" : "MSG-10",
          attempts >= 5
              ? "Tài khoản bị khóa 15 phút do đăng nhập sai"
              : "Tên đăng nhập hoặc mật khẩu không đúng",
          HttpStatus.UNAUTHORIZED);
    }
    if (!"ACTIVE".equals(user.get("status")))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    jdbc.update(
        "update users set failed_login_attempts=0, locked_until=null, last_login_at=now() where"
            + " id=?",
        user.get("id"));
    long id = ((Number) user.get("id")).longValue();
    tenantAudit(id, "LOGIN", "SESSION", Map.of("username", username));
    return Map.of(
        "token",
        jwtService.generateTenantToken(id, tenant, TOKEN_TTL),
        "expiresAt",
        Instant.now().plusSeconds(TOKEN_TTL).toString(),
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
            Objects.toString(user.get("language"), "vi")));
  }

  @Transactional
  public Map<String, Object> platformLogin(String username, String password) {
    List<Map<String, Object>> rows =
        masterJdbc.queryForList("select * from public.system_admins where username=?", username);
    if (rows.isEmpty())
      {
        platformLoginAudit(null, "LOGIN_FAILED", username);
        throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
      }
    Map<String, Object> admin = rows.getFirst();
    Instant locked = instant(admin.get("locked_until"));
    if (locked != null && locked.isAfter(Instant.now()))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    if (!passwords.matches(password, (String) admin.get("password_hash"))) {
      platformLoginAudit(((Number) admin.get("id")).longValue(), "LOGIN_FAILED", username);
      int attempts = ((Number) admin.getOrDefault("failed_login_attempts", 0)).intValue() + 1;
      masterJdbc.update(
          "update public.system_admins set failed_login_attempts=?,locked_until=? where id=?",
          attempts,
          attempts >= 5 ? Timestamp.from(Instant.now().plusSeconds(900)) : null,
          admin.get("id"));
      throw error(
          attempts >= 5 ? "MSG-11" : "MSG-10",
          attempts >= 5
              ? "Tài khoản bị khóa 15 phút do đăng nhập sai"
              : "Tên đăng nhập hoặc mật khẩu không đúng",
          HttpStatus.UNAUTHORIZED);
    }
    if (!"ACTIVE".equals(admin.get("status")))
      throw error("MSG-12", "Tài khoản của bạn đang bị khoá. Vui lòng liên hệ quản trị viên.", HttpStatus.FORBIDDEN);
    long id = ((Number) admin.get("id")).longValue();
    platformLoginAudit(id, "LOGIN", username);
    masterJdbc.update(
        "update public.system_admins set"
            + " failed_login_attempts=0,locked_until=null,last_login_at=now() where id=?",
        id);
    return Map.of(
        "token",
        jwtService.generatePlatformToken(id, TOKEN_TTL),
        "expiresAt",
        Instant.now().plusSeconds(TOKEN_TTL).toString(),
        "user",
        Map.of(
            "id",
            id,
            "username",
            username,
            "fullName",
            Objects.toString(admin.get("full_name"), ""),
            "scope",
            "PLATFORM",
            "mustChangePassword",
            Boolean.TRUE.equals(admin.get("must_change_password"))));
  }

  private void platformLoginAudit(Long actorId, String action, String username) {
    masterJdbc.update("insert into public.platform_audit_logs(actor_admin_id,action,detail) "
            + "values(?,?,jsonb_build_object('username',?))", actorId, action,
        Objects.toString(username, ""));
  }

  /**
   * Ghi nhật ký doanh nghiệp mà không làm hỏng luồng nghiệp vụ chính (BE-89). Bảng nhật ký nằm
   * trong cùng CSDL tenant với bảng `users`, nên phải gọi khi TenantContext đang được gắn.
   */
  private void tenantAudit(long actor, String action, String entityType, Object detail) {
    try {
      String json = new tools.jackson.databind.ObjectMapper().writeValueAsString(detail);
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,detail,created_at)"
              + " values(?,?,?,?::jsonb,now())",
          actor,
          action,
          entityType,
          json);
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} actor={}", action, actor, ex);
    }
  }

  public Map<String, Object> platformMe(Jwt jwt) {
    requirePlatformToken(jwt);
    long id = subject(jwt);
    List<Map<String, Object>> rows =
        masterJdbc.queryForList(
            "select id,username,full_name as \"fullName\",email,'PLATFORM' as scope,"
                + "must_change_password as \"mustChangePassword\",status from"
                + " public.system_admins where id=?",
            id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy quản trị viên", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    if (!"ACTIVE".equals(row.get("status")))
      throw error("MSG-30", "Tài khoản không hoạt động", HttpStatus.FORBIDDEN);
    return row;
  }

  @Transactional
  public void changePlatformPassword(Jwt jwt, String current, String next, String confirmation) {
    if (!Objects.equals(next, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(next);
    Map<String, Object> admin = platformMe(jwt);
    if (!passwords.matches(
        current,
        (String)
            masterJdbc.queryForObject(
                "select password_hash from public.system_admins where id=?",
                String.class,
                admin.get("id"))))
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    masterJdbc.update(
        "update public.system_admins set password_hash=?,must_change_password=false where id=?",
        passwords.encode(next),
        admin.get("id"));
  }

  @Transactional
  public void platformLogout(Jwt jwt) {
    requirePlatformToken(jwt);
    masterJdbc.update(
        "insert into public.platform_audit_logs(actor_admin_id,action,detail)"
            + " values(?,'LOGOUT','{}'::jsonb)",
        subject(jwt));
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
    result.put("managedDepartmentIds", jdbc.queryForList(
        "select id from departments where manager_user_id=? order by id", Long.class, id));
    result.put("actingFor", jdbc.queryForList(
        "select u.full_name as \"fullName\",d.end_date as \"toDate\" from delegations d "
            + "join users u on u.id=d.delegator_id where d.delegate_id=? and d.status='ACTIVE' "
            + "and current_date between d.start_date and d.end_date order by d.end_date,u.full_name", id));
    Map<String, Object> featureRow = masterJdbc.queryForMap(
        "select coalesce((p.features_json::jsonb->>'tickets')::boolean,true) as tickets,"
            + "coalesce((p.features_json::jsonb->>'report')::boolean,false) as report,"
            + "coalesce((p.features_json::jsonb->>'ai')::boolean,false) as ai "
            + "from public.tenants t left join public.service_packages p on p.id=t.package_id "
            + "where t.code=?", tenant);
    result.put("modules", Map.of(
        "tickets", Boolean.TRUE.equals(featureRow.get("tickets")),
        "report", Boolean.TRUE.equals(featureRow.get("report")),
        "ai", Boolean.TRUE.equals(featureRow.get("ai"))));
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
    p.put("department_name", departmentId == null ? null : jdbc.queryForObject(
        "select name from departments where id=?", String.class, departmentId));
    p.put("position_name", positionId == null ? null : jdbc.queryForObject(
        "select name from positions where id=?", String.class, positionId));
    p.put("role_names", jdbc.queryForList(
        "select r.name from roles r where r.id in (select role_id from user_roles where user_id=?"
            + " union select pr.role_id from position_roles pr join users u on"
            + " u.position_id=pr.position_id where u.id=?) order by r.name",
        String.class,
        subject(jwt),
        subject(jwt)));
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
    jdbc.update(
        "update users set phone=?, gender=?, birth_date=?::date, language=?, updated_at=now() where"
            + " id=?",
        phone,
        gender,
        birthDate,
        language,
        id);
    return profile(jwt);
  }

  @Transactional
  public void updateLanguage(Jwt jwt, String language) {
    requireTenantToken(jwt);
    if (language == null || !Set.of("vi", "en").contains(language))
      throw error("MSG-58", "Ngôn ngữ không hợp lệ", HttpStatus.BAD_REQUEST);
    jdbc.update("update users set language=?,updated_at=now() where id=?", language, subject(jwt));
  }

  @Transactional
  public void deleteAvatar(Jwt jwt) {
    requireTenantToken(jwt);
    jdbc.update("update users set avatar_url=null,updated_at=now() where id=?", subject(jwt));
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
    jdbc.update(
        "update users set avatar_url=?,updated_at=now() where id=?", avatarUrl, subject(jwt));
    return Map.of("avatarUrl", avatarUrl);
  }

  @Transactional
  public void acknowledgePrivacyNotice(Jwt jwt) {
    requireTenantToken(jwt);
    jdbc.update(
        "update users set privacy_notice_ack=true,updated_at=now() where id=?", subject(jwt));
  }

  @Transactional
  public void changePassword(Jwt jwt, String current, String next) {
    changePassword(jwt, current, next, next);
  }

  @Transactional
  public void changePassword(Jwt jwt, String current, String next, String confirmation) {
    requireTenantToken(jwt);
    if (!Objects.equals(next, confirmation))
      throw error("MSG-58", "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST);
    validatePassword(next);
    if (current == null || current.isBlank())
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    long id = subject(jwt);
    Map<String, Object> user = requireUser(id);
    if (!passwords.matches(current, (String) user.get("password_hash")))
      throw error("MSG-27", "Mật khẩu hiện tại không đúng", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update users set password_hash=?, must_change_password=false, updated_at=now() where id=?",
        passwords.encode(next),
        id);
  }

  @Transactional
  public void logout(Jwt jwt) {
    requireTenantToken(jwt);
    jdbc.update(
        "insert into tenant_audit_logs(actor_user_id,action,entity_type,detail,created_at)"
            + " values(?, 'LOGOUT','SESSION','{}'::jsonb,now())",
        subject(jwt));
  }

  public void forgotPassword(String tenant, String email) {
    validateTenantCode(tenant);
    requireActiveTenant(tenant);
    if (email == null || email.isBlank()) return;
    Long userId =
        withTenant(
            tenant,
            () -> {
              List<Map<String, Object>> users =
                  jdbc.queryForList(
                      "select id from users where lower(email)=lower(?) and status='ACTIVE'",
                      email);
              return users.isEmpty() ? null : ((Number) users.getFirst().get("id")).longValue();
            });
    if (userId == null) return;
    storeResetToken(userId, null, tenant);
  }

  @Transactional
  public boolean verifyResetToken(String tenant, String rawToken) {
    return validResetToken(rawToken, tenant) != null;
  }

  public String resetTokenExpiry(String tenant, String rawToken) {
    Map<String, Object> token = validResetToken(rawToken, tenant);
    return token == null ? null : instant(token.get("expires_at")).toString();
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
    Map<String, Object> token = validResetToken(rawToken, tenant);
    if (token == null)
      throw error("MSG-16", "Mã đặt lại không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
    long user = ((Number) token.get("user_id")).longValue();
    withTenant(
        tenant,
        () -> {
          jdbc.update(
              "update users set"
                  + " password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=false,updated_at=now()"
                  + " where id=?",
              passwords.encode(newPassword),
              user);
          return null;
        });
    masterJdbc.update(
        "update public.password_reset_tokens set used=true where id=?", token.get("id"));
    permissions.evict(user, tenant);
  }

  @Transactional
  public void forgotPlatformPassword(String email) {
    List<Map<String, Object>> admins =
        masterJdbc.queryForList(
            "select id from public.system_admins where lower(email)=lower(?) and status='ACTIVE'",
            email);
    if (!admins.isEmpty())
      storeResetToken(null, ((Number) admins.getFirst().get("id")).longValue(), null);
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
    Map<String, Object> token = validResetToken(rawToken, null);
    if (token == null || token.get("admin_id") == null)
      throw error("MSG-16", "Mã đặt lại không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
    masterJdbc.update(
        "update public.system_admins set"
            + " password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=false"
            + " where id=?",
        passwords.encode(next),
        token.get("admin_id"));
    masterJdbc.update(
        "update public.password_reset_tokens set used=true where id=?", token.get("id"));
  }

  private void storeResetToken(Long userId, Long adminId, String tenant) {
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    String hash = sha256(raw);
    masterJdbc.update(
        "insert into"
            + " public.password_reset_tokens(token_hash,user_id,admin_id,tenant_code,expires_at,used)"
            + " values(?,?,?,?,now()+interval '30 minutes',false)",
        hash,
        userId,
        adminId,
        tenant);
  }

  private Map<String, Object> validResetToken(String raw, String tenant) {
    if (raw == null || raw.isBlank() || raw.length() > 200) return null;
    List<Map<String, Object>> rows =
        masterJdbc.queryForList(
            "select id,user_id,admin_id,tenant_code,expires_at from public.password_reset_tokens"
                + " where token_hash=? and used=false and expires_at>now() and tenant_code is not"
                + " distinct from ?",
            sha256(raw),
            tenant);
    return rows.isEmpty() ? null : rows.getFirst();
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
    try {
      masterJdbc.queryForObject(
          "select id from public.tenants where code=? and status='ACTIVE'", Long.class, tenant);
    } catch (org.springframework.dao.EmptyResultDataAccessException e) {
      throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
    }
  }

  /**
   * Doanh nghiệp cần vào được trang đăng nhập và báo lý do rõ ràng khi không thể sử dụng (BE-55):
   * tạm khoá → `MSG-13`, hết hạn → `MSG-14` kèm ngày; chưa khởi tạo xong hoặc đã chấm dứt
   * thì coi như không tồn tại (`MSG-32`).
   */
  private void requireTenantUsableForLogin(String tenant) {
    Map<String, Object> row;
    try {
      row = masterJdbc.queryForMap(
          "select display_name,status,expire_date from public.tenants where code=?", tenant);
    } catch (org.springframework.dao.EmptyResultDataAccessException e) {
      throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
    }
    String status = Objects.toString(row.get("status"), "");
    String name = Objects.toString(row.get("display_name"), tenant);
    switch (status) {
      case "ACTIVE" -> { return; }
      case "SUSPENDED" -> throw error(
          "MSG-13",
          "Doanh nghiệp " + name + " đang tạm khoá nên hiện không đăng nhập được. Vui lòng liên hệ bộ phận hỗ trợ.",
          HttpStatus.FORBIDDEN);
      case "EXPIRED" -> throw error(
          "MSG-14",
          "Dịch vụ của doanh nghiệp " + name + " đã hết hạn"
              + (row.get("expire_date") == null ? "" : " ngày " + apiDate(row.get("expire_date")))
              + ". Vui lòng liên hệ bộ phận hỗ trợ để gia hạn.",
          HttpStatus.FORBIDDEN);
      default -> throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND);
    }
  }

  private String apiDate(Object value) {
    if (value == null) return "";
    if (value instanceof java.sql.Date date) return date.toString();
    if (value instanceof java.time.LocalDate date) return date.toString();
    if (value instanceof java.time.LocalDateTime dateTime) return dateTime.toLocalDate().toString();
    if (value instanceof java.time.Instant instant) return java.time.LocalDate.ofInstant(instant, java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    if (value instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().toLocalDate().toString();
    return value.toString();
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
    List<Map<String, Object>> rows =
        jdbc.queryForList("select * from users where username=? for update", username);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  private Map<String, Object> requireUser(long id) {
    List<Map<String, Object>> rows = jdbc.queryForList("select * from users where id=?", id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  /**
   * Quản trị doanh nghiệp xác định theo vai trò, không theo mã quyền: `TENANT_ADMIN`
   * không còn nằm trong danh mục quyền (BE-64) nên không được xuất hiện ở `permissions`.
   */
  private boolean isTenantAdmin(long userId) {
    Boolean allowed =
        jdbc.queryForObject(
            "select exists(select 1 from roles r where (r.role_code='TENANT_ADMIN' or r.name='TENANT_ADMIN') and ("
                + "r.id in (select role_id from user_roles where user_id=?) or "
                + "r.id in (select pr.role_id from position_roles pr join users u on"
                + " u.position_id=pr.position_id where u.id=?)))",
            Boolean.class,
            userId,
            userId);
    return Boolean.TRUE.equals(allowed);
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

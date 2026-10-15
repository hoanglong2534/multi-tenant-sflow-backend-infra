package com.doan.sflow.auth.service;

import com.doan.sflow.auth.security.JwtService;
import com.doan.sflow.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
public class AuthService {
    private static final long TOKEN_TTL = 8 * 60 * 60;
    private final JdbcTemplate jdbc;
    private final JwtService jwtService;
    private final PermissionCacheService permissions;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    public AuthService(JdbcTemplate jdbc, JwtService jwtService, PermissionCacheService permissions) {
        this.jdbc = jdbc; this.jwtService = jwtService; this.permissions = permissions;
    }
    public Map<String,Object> loginInfo(String tenantCode) {
        try { return jdbc.queryForMap("select code as \"tenantCode\", display_name as \"displayName\", logo_url as \"logoUrl\", primary_color as \"primaryColor\", default_language as \"defaultLanguage\" from public.tenants where code=? and status='ACTIVE'", tenantCode); }
        catch (org.springframework.dao.EmptyResultDataAccessException e) { throw error("MSG-32", "Không tìm thấy tổ chức", HttpStatus.NOT_FOUND); }
    }
    public Map<String,Object> login(String tenant, String username, String password) {
        Map<String,Object> user = findByUsername(username);
        if (user == null) throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
        Instant locked = instant(user.get("locked_until"));
        if (locked != null && locked.isAfter(Instant.now())) throw error("MSG-13", "Tài khoản đang bị khóa", HttpStatus.FORBIDDEN);
        if (!passwords.matches(password, (String) user.get("password_hash"))) {
            int attempts = ((Number)user.getOrDefault("failed_login_attempts", 0)).intValue() + 1;
            jdbc.update("update users set failed_login_attempts=?, locked_until=? where id=?", attempts, attempts >= 5 ? Timestamp.from(Instant.now().plusSeconds(900)) : null, user.get("id"));
            throw error(attempts >= 5 ? "MSG-11" : "MSG-10", attempts >= 5 ? "Tài khoản bị khóa 15 phút do đăng nhập sai" : "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
        }
        if (!"ACTIVE".equals(user.get("status"))) throw error("MSG-13", "Tài khoản không hoạt động", HttpStatus.FORBIDDEN);
        jdbc.update("update users set failed_login_attempts=0, locked_until=null, last_login_at=now() where id=?", user.get("id"));
        long id = ((Number)user.get("id")).longValue();
        return Map.of("token", jwtService.generateTenantToken(id, tenant, TOKEN_TTL), "expiresAt", Instant.now().plusSeconds(TOKEN_TTL).toString(),
                "mustChangePassword", Boolean.TRUE.equals(user.get("must_change_password")), "privacyNoticeRequired", !Boolean.TRUE.equals(user.get("privacy_notice_ack")),
                "user", Map.of("id", id, "username", username, "fullName", Objects.toString(user.get("full_name"),""), "language", Objects.toString(user.get("language"),"vi")));
    }
    public Map<String,Object> platformLogin(String username, String password) {
        List<Map<String,Object>> rows = jdbc.queryForList("select * from public.system_admins where username=?", username);
        if (rows.isEmpty() || !passwords.matches(password, (String)rows.getFirst().get("password_hash"))) throw error("MSG-10", "Tên đăng nhập hoặc mật khẩu không đúng", HttpStatus.UNAUTHORIZED);
        Map<String,Object> admin=rows.getFirst();
        if (!"ACTIVE".equals(admin.get("status"))) throw error("MSG-13", "Tài khoản không hoạt động", HttpStatus.FORBIDDEN);
        long id=((Number)admin.get("id")).longValue();
        return Map.of("token",jwtService.generatePlatformToken(id,TOKEN_TTL),"expiresAt",Instant.now().plusSeconds(TOKEN_TTL).toString(),"user",Map.of("id",id,"username",username,"fullName",Objects.toString(admin.get("full_name"),""),"scope","PLATFORM","mustChangePassword",Boolean.TRUE.equals(admin.get("must_change_password"))));
    }
    public Map<String,Object> platformMe(Jwt jwt){long id=Long.parseLong(jwt.getSubject());List<Map<String,Object>> rows=jdbc.queryForList("select id,username,full_name,email,must_change_password,status from public.system_admins where id=?",id);if(rows.isEmpty())throw error("MSG-32","Không tìm thấy quản trị viên",HttpStatus.NOT_FOUND);Map<String,Object> row=rows.getFirst();if(!"ACTIVE".equals(row.get("status")))throw error("MSG-30","Tài khoản không hoạt động",HttpStatus.FORBIDDEN);return row;}
    @Transactional public void changePlatformPassword(Jwt jwt,String current,String next,String confirmation){if(!Objects.equals(next,confirmation))throw error("MSG-58","Mật khẩu xác nhận không khớp",HttpStatus.BAD_REQUEST);validatePassword(next);Map<String,Object> admin=platformMe(jwt);if(!passwords.matches(current,(String)jdbc.queryForObject("select password_hash from public.system_admins where id=?",String.class,admin.get("id"))))throw error("MSG-10","Mật khẩu hiện tại không đúng",HttpStatus.UNAUTHORIZED);jdbc.update("update public.system_admins set password_hash=?,must_change_password=false where id=?",passwords.encode(next),admin.get("id"));}
    @Transactional public void platformLogout(Jwt jwt){jdbc.update("insert into public.platform_audit_logs(actor_admin_id,action,detail) values(?,'LOGOUT','{}'::jsonb)",Long.parseLong(jwt.getSubject()));}
    public Map<String,Object> me(Jwt jwt) {
        long id=Long.parseLong(jwt.getSubject());
        Map<String,Object> user=requireUser(id);
        Map<String,Object> identity=new LinkedHashMap<>(); identity.put("id",id); identity.put("username",user.get("username")); identity.put("fullName",user.get("full_name")); identity.put("avatarUrl",user.get("avatar_url")); identity.put("language",user.get("language")); identity.put("departmentId",user.get("department_id")); identity.put("positionId",user.get("position_id"));
        Map<String,Object> result=new LinkedHashMap<>(); result.put("user",identity);
        result.put("permissions",permissions.getPermissions(id,jwt.getClaimAsString("tenant"))); result.put("tenant",loginInfo(jwt.getClaimAsString("tenant")));
        result.put("isTenantAdmin",permissions.getPermissions(id,jwt.getClaimAsString("tenant")).contains("TENANT_ADMIN")); result.put("managedDepartmentIds",List.of()); result.put("modules",Map.of());
        result.put("mustChangePassword",user.get("must_change_password")); result.put("privacyNoticeRequired",!Boolean.TRUE.equals(user.get("privacy_notice_ack"))); return result;
    }
    public Map<String,Object> profile(Jwt jwt) { Map<String,Object> u=requireUser(Long.parseLong(jwt.getSubject())); Map<String,Object> p=new LinkedHashMap<>(); for(String k:List.of("id","username","full_name","email","phone","language")) p.put(k,u.get(k)); return p; }
    @Transactional public Map<String,Object> updateProfile(Jwt jwt, Map<String,Object> input) {
        long id=Long.parseLong(jwt.getSubject());
        jdbc.update("update users set phone=?, gender=?, birth_date=?::date, language=?, updated_at=now() where id=?",input.get("phone"),input.get("gender"),input.get("birthDate"),input.getOrDefault("language","vi"),id);
        return profile(jwt);
    }
    @Transactional public void updateLanguage(Jwt jwt,String language){if(language==null||!Set.of("vi","en").contains(language))throw error("MSG-58","Ngôn ngữ không hợp lệ",HttpStatus.BAD_REQUEST);jdbc.update("update users set language=?,updated_at=now() where id=?",language,Long.parseLong(jwt.getSubject()));}
    @Transactional public void deleteAvatar(Jwt jwt){jdbc.update("update users set avatar_url=null,updated_at=now() where id=?",Long.parseLong(jwt.getSubject()));}
    @Transactional public Map<String,Object> updateAvatar(Jwt jwt,String avatarUrl){if(avatarUrl==null||avatarUrl.isBlank()||avatarUrl.length()>2048)throw error("MSG-58","URL ảnh đại diện không hợp lệ",HttpStatus.BAD_REQUEST);jdbc.update("update users set avatar_url=?,updated_at=now() where id=?",avatarUrl,Long.parseLong(jwt.getSubject()));return me(jwt);}
    @Transactional public void acknowledgePrivacyNotice(Jwt jwt){jdbc.update("update users set privacy_notice_ack=true,updated_at=now() where id=?",Long.parseLong(jwt.getSubject()));}
    @Transactional public void changePassword(Jwt jwt,String current,String next) {
        long id=Long.parseLong(jwt.getSubject()); Map<String,Object> user=requireUser(id);
        if(!passwords.matches(current,(String)user.get("password_hash"))) throw error("MSG-10","Mật khẩu hiện tại không đúng",HttpStatus.UNAUTHORIZED);
        jdbc.update("update users set password_hash=?, must_change_password=false, updated_at=now() where id=?",passwords.encode(next),id);
    }
    @Transactional public void logout(Jwt jwt) { jdbc.update("insert into tenant_audit_logs(actor_user_id,action,entity_type,detail,created_at) values(?, 'LOGOUT','SESSION','{}'::jsonb,now())",Long.parseLong(jwt.getSubject())); }
    @Transactional public void forgotPassword(String tenant,String email) {List<Map<String,Object>> users=jdbc.queryForList("select id from users where lower(email)=lower(?) and status='ACTIVE'",email);if(users.isEmpty())return;long userId=((Number)users.getFirst().get("id")).longValue();storeResetToken(userId,null,tenant);}
    @Transactional public boolean verifyResetToken(String tenant,String rawToken){return validResetToken(rawToken,tenant)!=null;}
    @Transactional public void resetPassword(String tenant,String rawToken,String newPassword,String confirmation){if(!Objects.equals(newPassword,confirmation))throw error("MSG-58","Mật khẩu xác nhận không khớp",HttpStatus.BAD_REQUEST);validatePassword(newPassword);Map<String,Object> token=validResetToken(rawToken,tenant);if(token==null)throw error("MSG-16","Mã đặt lại không hợp lệ hoặc đã hết hạn",HttpStatus.UNAUTHORIZED);long user=((Number)token.get("user_id")).longValue();jdbc.update("update users set password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=false,updated_at=now() where id=?",passwords.encode(newPassword),user);jdbc.update("update public.password_reset_tokens set used=true where id=?",token.get("id"));permissions.evict(user,tenant);}
    @Transactional public void forgotPlatformPassword(String email){List<Map<String,Object>> admins=jdbc.queryForList("select id from public.system_admins where lower(email)=lower(?) and status='ACTIVE'",email);if(!admins.isEmpty())storeResetToken(null,((Number)admins.getFirst().get("id")).longValue(),null);}
    @Transactional public boolean verifyPlatformResetToken(String rawToken){return validResetToken(rawToken,null)!=null;}
    @Transactional public void resetPlatformPassword(String rawToken,String next,String confirmation){if(!Objects.equals(next,confirmation))throw error("MSG-58","Mật khẩu xác nhận không khớp",HttpStatus.BAD_REQUEST);validatePassword(next);Map<String,Object> token=validResetToken(rawToken,null);if(token==null||token.get("admin_id")==null)throw error("MSG-16","Mã đặt lại không hợp lệ hoặc đã hết hạn",HttpStatus.UNAUTHORIZED);jdbc.update("update public.system_admins set password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=false where id=?",passwords.encode(next),token.get("admin_id"));jdbc.update("update public.password_reset_tokens set used=true where id=?",token.get("id"));}
    private void storeResetToken(Long userId,Long adminId,String tenant){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);String hash=sha256(raw);jdbc.update("insert into public.password_reset_tokens(token_hash,user_id,admin_id,tenant_code,expires_at,used) values(?,?,?,?,now()+interval '30 minutes',false)",hash,userId,adminId,tenant);}
    private Map<String,Object> validResetToken(String raw,String tenant){if(raw==null||raw.length()>200)return null;List<Map<String,Object>> rows=jdbc.queryForList("select id,user_id,admin_id,tenant_code from public.password_reset_tokens where token_hash=? and used=false and expires_at>now() and tenant_code is not distinct from ?",sha256(raw),tenant);return rows.isEmpty()?null:rows.getFirst();}
    private String sha256(String raw){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}catch(Exception ex){throw error("MSG-59","Không thể xử lý mã đặt lại",HttpStatus.INTERNAL_SERVER_ERROR);}}
    private void validatePassword(String raw){if(raw==null||raw.length()<12||raw.length()>128)throw error("MSG-58","Mật khẩu mới phải dài từ 12 đến 128 ký tự",HttpStatus.BAD_REQUEST);}
    private Map<String,Object> findByUsername(String username) { List<Map<String,Object>> rows=jdbc.queryForList("select * from users where username=? for update",username); return rows.isEmpty()?null:rows.getFirst(); }
    private Map<String,Object> requireUser(long id) { List<Map<String,Object>> rows=jdbc.queryForList("select * from users where id=?",id); if(rows.isEmpty()) throw error("MSG-32","Không tìm thấy người dùng",HttpStatus.NOT_FOUND); return rows.getFirst(); }
    private BusinessException error(String code,String message,HttpStatus status){return new BusinessException(code,message,status);}
    private Instant instant(Object value){if(value==null)return null;if(value instanceof Timestamp t)return t.toInstant();if(value instanceof java.time.OffsetDateTime t)return t.toInstant();if(value instanceof Instant t)return t;return Instant.parse(value.toString());}
}

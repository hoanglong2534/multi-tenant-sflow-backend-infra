package com.doan.sflow.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra các truy vấn HQL thay thế SQL tenant của auth-service. */
@SpringBootTest
@Transactional
@Sql(scripts = "/auth-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(
    scripts = "/auth-master-seed.sql",
    executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD,
    config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED))
class AuthServiceJpaIntegrationTest {

  private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode("Sflow@2026");

  @Autowired private AuthContractService service;
  @Autowired private PermissionCacheService permissions;
  @Autowired private com.doan.sflow.auth.repository.AuthContractRepository authRepository;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void seed() {
    jdbc.update("delete from role_permissions");
    jdbc.update("delete from user_roles");
    jdbc.update("delete from position_roles");
    jdbc.update("delete from delegations");
    jdbc.update("delete from tenant_audit_logs");
    jdbc.update("delete from users");
    jdbc.update("delete from positions");
    jdbc.update("delete from departments");
    jdbc.update("delete from roles");

    jdbc.update(
        "insert into departments(id,name,manager_user_id,level,created_at)"
            + " values(1,'Phòng thử',7,1,current_timestamp)");
    jdbc.update(
        "insert into positions(id,name,rank_level,position_code,created_at,department_id)"
            + " values(1,'Trưởng phòng',3,'POS_TEST',current_timestamp,1)");
    jdbc.update(
        "insert into roles(id,name,role_code,created_at)"
            + " values(1,'Quản trị','TENANT_ADMIN',current_timestamp)");
    jdbc.update("insert into user_roles(user_id,role_id) values(7,1)");
    jdbc.update("insert into position_roles(position_id,role_id) values(1,1)");
    jdbc.update("insert into role_permissions(role_id,permission_code) values(1,'TICKET_VIEW')");
    jdbc.update(
        "insert into users(id,username,password_hash,full_name,email,department_id,position_id,"
            + "status,must_change_password,privacy_notice_ack,failed_login_attempts,created_at,updated_at)"
            + " values(7,'admin',?,'Quản trị viên','admin@ptit.test',1,1,'ACTIVE',false,true,0,"
            + "current_timestamp,current_timestamp)",
        PASSWORD_HASH);
    permissions.evictUser(7L);
  }

  private Jwt tenantToken() {
    return Jwt.withTokenValue("test-token")
        .header("alg", "none")
        .claim("tenant", "acme")
        .subject("7")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(60))
        .build();
  }

  @Test
  void profileChayDuocHqlVaGiuyenKhoa() {
    Map<String, Object> profile = service.profile(tenantToken());

    assertThat(profile)
        .containsEntry("full_name", "Quản trị viên")
        .containsEntry("department_name", "Phòng thử")
        .containsEntry("position_name", "Trưởng phòng");
    @SuppressWarnings("unchecked")
    List<String> roles = (List<String>) profile.get("role_names");
    assertThat(roles).containsExactly("Quản trị");
  }

  @Test
  void capNhatProfileVaMatKhauQuaRepository() {
    service.updateProfile(
        tenantToken(),
        Map.of("phone", "0909123456", "language", "en", "birthDate", "1998-05-20"));

    assertThat(jdbc.queryForObject("select phone from users where id=7", String.class))
        .isEqualTo("0909123456");
    assertThat(jdbc.queryForObject("select language from users where id=7", String.class))
        .isEqualTo("en");

    service.changePassword(tenantToken(), "Sflow@2026", "Sflow@2027");
    String hash = jdbc.queryForObject("select password_hash from users where id=7", String.class);
    assertThat(new BCryptPasswordEncoder().matches("Sflow@2027", hash)).isTrue();
  }

  @Test
  void loginVanGhiAuditVaCapNhatTrangThai() {
    Map<String, Object> result = service.login("acme", "admin", "Sflow@2026");
    assertThat(result).doesNotContainKey("refreshToken");

    assertThat(result).containsKey("token").containsEntry("mustChangePassword", false);
    assertThat(jdbc.queryForObject("select last_login_at from users where id=7", Object.class))
        .isNotNull();
    assertThat(jdbc.queryForObject("select count(*) from tenant_audit_logs", Integer.class))
        .isEqualTo(1);
  }

  @Test
  void permissionCacheDocQuaHql() {
    assertThat(permissions.getPermissions(7L, "acme")).containsExactly("TICKET_VIEW");
  }

  /** BE-126: đọc đúng khoá của người dùng theo thư — lỗi cũ làm forgot-password trả 500. */
  @Test
  void timNguoiDungHoatDongTheoThuTraDungDuLieu() {
    com.doan.sflow.auth.repository.AuthEmailUser user =
        authRepository.findActiveUserByEmail("admin@ptit.test");

    assertThat(user).isNotNull();
    assertThat(user.id()).isEqualTo(7L);
    assertThat(user.fullName()).isEqualTo("Quản trị viên");
    assertThat(user.email()).isEqualTo("admin@ptit.test");
    assertThat(authRepository.findActiveUserByEmail("khong-co@ptit.test")).isNull();
  }
}

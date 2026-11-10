package com.doan.sflow.auth.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Tạo tài khoản System Admin đầu tiên lúc khởi động — chỉ khi bảng {@code system_admins} đang rỗng
 * (06-database-design.md §9.1). Mật khẩu đọc từ biến môi trường SFLOW_ADMIN_USERNAME /
 * SFLOW_ADMIN_PASSWORD, băm BCrypt trước khi lưu; không bao giờ nằm trong kho mã (NFR-15).
 */
@Component
public class SystemAdminBootstrap implements ApplicationRunner {
  private final JdbcTemplate jdbc;
  private final String username;
  private final String password;

  public SystemAdminBootstrap(
      JdbcTemplate jdbc,
      @Value("${sflow.admin.username:}") String username,
      @Value("${sflow.admin.password:}") String password) {
    this.jdbc = jdbc;
    this.username = username;
    this.password = password;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (username == null || username.isBlank() || password == null || password.isBlank()) {
      return; // Không cấu hình — bỏ qua, không coi là lỗi khởi động.
    }
    Integer existing = jdbc.queryForObject(
        "select count(*) from public.system_admins", Integer.class);
    if (existing != null && existing > 0) {
      return; // Đã có admin — không đụng vào mật khẩu của ai.
    }
    if (!username.matches("[a-zA-Z0-9._-]{3,50}") || password.length() < 8
        || password.length() > 100
        || password.chars().noneMatch(Character::isLetter)
        || password.chars().noneMatch(Character::isDigit)) {
      throw new IllegalStateException(
          "SFLOW_ADMIN_USERNAME/SFLOW_ADMIN_PASSWORD không hợp lệ: username 3–50 ký tự"
              + " [a-zA-Z0-9._-], mật khẩu 8–100 ký tự gồm chữ cái và chữ số");
    }
    jdbc.update(
        "insert into public.system_admins(username,password_hash,full_name,email,status,"
            + "must_change_password) values(?,?,?,?, 'ACTIVE', true)",
        username,
        new BCryptPasswordEncoder().encode(password),
        "System Administrator",
        null);
  }
}

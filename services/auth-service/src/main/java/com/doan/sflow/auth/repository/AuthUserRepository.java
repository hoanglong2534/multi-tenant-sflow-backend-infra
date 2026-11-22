package com.doan.sflow.auth.repository;

import com.doan.sflow.domain.entity.User;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Truy vấn bảng `users` của tenant. Không dùng chung cho bảng master. */
@Transactional
public interface AuthUserRepository extends JpaRepository<User, Long> {

  /** Khoá hàng tương đương `select ... for update` trước đây, giữ nguyên luồng đăng nhập. */
  @EntityGraph(attributePaths = {"department", "position"})
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from User u where u.username = :username")
  Optional<User> findByUsernameForUpdate(@Param("username") String username);

  /** Tải kèm phòng ban/chức danh để bản đồ trả về giữ nguyên các khoá `department_id`, `position_id`. */
  @EntityGraph(attributePaths = {"department", "position"})
  @Query("select u from User u where u.id = :id")
  Optional<User> findUserById(@Param("id") Long id);

  @Modifying
  @Query(
      "update User u set u.failedLoginAttempts = :attempts, u.lockedUntil = :lockedUntil"
          + " where u.id = :id")
  int markFailedLogin(
      @Param("id") Long id,
      @Param("attempts") int attempts,
      @Param("lockedUntil") OffsetDateTime lockedUntil);

  @Modifying
  @Query(
      "update User u set u.failedLoginAttempts = 0, u.lockedUntil = null,"
          + " u.lastLoginAt = :now where u.id = :id")
  int markSuccessfulLogin(@Param("id") Long id, @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update User u set u.phone = :phone, u.gender = :gender, u.birthDate = :birthDate,"
          + " u.language = :language, u.updatedAt = :now where u.id = :id")
  int updateProfile(
      @Param("id") Long id,
      @Param("phone") String phone,
      @Param("gender") String gender,
      @Param("birthDate") LocalDate birthDate,
      @Param("language") String language,
      @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update User u set u.language = :language, u.updatedAt = :now where u.id = :id")
  int updateLanguage(
      @Param("id") Long id, @Param("language") String language, @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update User u set u.avatarUrl = :avatarUrl, u.updatedAt = :now where u.id = :id")
  int updateAvatar(
      @Param("id") Long id,
      @Param("avatarUrl") String avatarUrl,
      @Param("now") OffsetDateTime now);

  @Modifying
  @Query("update User u set u.avatarUrl = null, u.updatedAt = :now where u.id = :id")
  int clearAvatar(@Param("id") Long id, @Param("now") OffsetDateTime now);

  @Modifying
  @Query("update User u set u.privacyNoticeAck = true, u.updatedAt = :now where u.id = :id")
  int acknowledgePrivacyNotice(@Param("id") Long id, @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update User u set u.passwordHash = :passwordHash, u.mustChangePassword = false,"
          + " u.updatedAt = :now where u.id = :id")
  int changePassword(
      @Param("id") Long id,
      @Param("passwordHash") String passwordHash,
      @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update User u set u.passwordHash = :passwordHash, u.failedLoginAttempts = 0,"
          + " u.lockedUntil = null, u.mustChangePassword = false, u.updatedAt = :now"
          + " where u.id = :id")
  int resetPassword(
      @Param("id") Long id,
      @Param("passwordHash") String passwordHash,
      @Param("now") OffsetDateTime now);
}

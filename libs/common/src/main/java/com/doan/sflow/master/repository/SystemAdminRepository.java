package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.SystemAdmin;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Repository DB master cho tài khoản quản trị nền tảng. */
@Transactional
public interface SystemAdminRepository extends JpaRepository<SystemAdmin, Long> {

  Optional<SystemAdmin> findByUsername(String username);

  Optional<SystemAdmin> findFirstByEmailIgnoreCaseAndStatus(String email, String status);

  @Modifying
  @Query(
      "update SystemAdmin a set a.failedLoginAttempts = :attempts, a.lockedUntil = :lockedUntil"
          + " where a.id = :id")
  int markFailedLogin(
      @Param("id") Long id,
      @Param("attempts") int attempts,
      @Param("lockedUntil") OffsetDateTime lockedUntil);

  @Modifying
  @Query(
      "update SystemAdmin a set a.failedLoginAttempts = 0, a.lockedUntil = null,"
          + " a.lastLoginAt = :now where a.id = :id")
  int markSuccessfulLogin(@Param("id") Long id, @Param("now") OffsetDateTime now);

  @Modifying
  @Query(
      "update SystemAdmin a set a.passwordHash = :hash, a.mustChangePassword = false"
          + " where a.id = :id")
  int changePassword(@Param("id") Long id, @Param("hash") String hash);

  @Modifying
  @Query(
      "update SystemAdmin a set a.passwordHash = :hash, a.failedLoginAttempts = 0,"
          + " a.lockedUntil = null, a.mustChangePassword = false where a.id = :id")
  int resetPassword(@Param("id") Long id, @Param("hash") String hash);
}

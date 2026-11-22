package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.PasswordResetToken;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Repository DB master cho token đặt lại mật khẩu. */
@Transactional
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

  @Query(
      "select t from PasswordResetToken t where t.tokenHash = :hash and t.used = false"
          + " and t.expiresAt > :now"
          + " and (t.tenantCode = :tenant or (t.tenantCode is null and :tenant is null))")
  Optional<PasswordResetToken> findValid(
      @Param("hash") String hash, @Param("tenant") String tenant, @Param("now") OffsetDateTime now);

  @Modifying
  @Query("update PasswordResetToken t set t.used = true where t.id = :id")
  int markUsed(@Param("id") Long id);
}

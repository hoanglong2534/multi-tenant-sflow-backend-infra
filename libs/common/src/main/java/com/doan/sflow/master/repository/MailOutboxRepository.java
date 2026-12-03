package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.messaging.MailJob;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** Hàng đợi thư và tiến độ gửi thư cấp phát — mọi truy cập DB nằm trong repository. */
@Repository
public class MailOutboxRepository {

  private final MasterQueryRepository query;

  public MailOutboxRepository(MasterQueryRepository query) {
    this.query = query;
  }

  public void enqueue(Long tenantId, String recipient, String subject, String encryptedBody) {
    OffsetDateTime now = OffsetDateTime.now();
    query.save(
        MailOutbox.builder()
            .tenantId(tenantId)
            .recipientEmail(recipient)
            .subject(subject)
            .encryptedBody(encryptedBody)
            .status("PENDING")
            .attempts(0)
            .availableAt(now)
            .createdAt(now)
            .build());
  }

  public Optional<MailOutbox> prepareForDispatch(long id) {
    return query.inWriteTransaction(
        em -> {
          MailOutbox row = em.find(MailOutbox.class, id, LockModeType.PESSIMISTIC_WRITE);
          if (row == null || !("PENDING".equals(row.getStatus()) || "FAILED".equals(row.getStatus())))
            return Optional.empty();
          prepareForDispatch(row);
          return Optional.of(row);
        });
  }

  public Optional<MailOutbox> prepareNextForDispatch() {
    return query.inWriteTransaction(
        em -> {
          List<MailOutbox> rows =
              em.createQuery(
                      "select m from MailOutbox m where m.status='PENDING' and m.availableAt<=?1"
                          + " order by m.id",
                      MailOutbox.class)
                  .setParameter(1, OffsetDateTime.now())
                  .setMaxResults(1)
                  .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                  .getResultList();
          if (rows.isEmpty()) return Optional.empty();
          MailOutbox row = rows.getFirst();
          prepareForDispatch(row);
          return Optional.of(row);
        });
  }

  private static void prepareForDispatch(MailOutbox row) {
    if (row.getJobId() == null) row.setJobId(UUID.randomUUID());
    row.setStatus("PENDING");
    row.setAvailableAt(OffsetDateTime.now().plusMinutes(2));
  }

  public void markPublishFailed(long id, String error) {
    query.execute(
        "update MailOutbox m set m.status='FAILED',m.availableAt=?1,m.lastError=?2 where m.id=?3",
        OffsetDateTime.now(),
        error,
        id);
  }

  public void resetStuck() {
    OffsetDateTime now = OffsetDateTime.now();
    query.execute(
        "update MailOutbox m set m.status='PENDING', m.availableAt=?1"
            + " where m.status='SENDING' and m.availableAt<=?1",
        now);
  }

  /**
   * Claim thư đến hạn: khoá bi quan hàng nhỏ nhất rồi đổi trạng thái/tăng attempts/đẩy
   * available_at trong MỘT transaction master. Thay cho câu `update ... returning ... for update
   * skip locked` của SQL cũ; map trả về giữ nguyên sáu khoá mà {@code CredentialMailOutbox} đọc.
   */
  public List<Map<String, Object>> claimNext() {
    return query.inWriteTransaction(
        em -> {
          OffsetDateTime now = OffsetDateTime.now();
          MailOutbox row = claimOldestPending(em, now);
          if (row == null || !"PENDING".equals(row.getStatus()))
            return List.<Map<String, Object>>of();
          return List.of(markClaimed(em, row, false, now));
        });
  }

  public List<Map<String, Object>> claim(long id) {
    return query.inWriteTransaction(
        em -> {
          MailOutbox row = em.find(MailOutbox.class, id, LockModeType.PESSIMISTIC_WRITE);
          if (row == null || !("PENDING".equals(row.getStatus()) || "FAILED".equals(row.getStatus())))
            return List.<Map<String, Object>>of();
          return List.of(markClaimed(em, row, "FAILED".equals(row.getStatus()), OffsetDateTime.now()));
        });
  }

  /**
   * PostgreSQL: khoá đúng hàng đầu tiên bằng `for update skip locked` như SQL Production, để hai
   * lịch scheduler không chờ nhau. H2 (test) dùng pessimistic write của JPA.
   */
  private MailOutbox claimOldestPending(EntityManager em, OffsetDateTime now) {
    if (query.isPostgres()) {
      @SuppressWarnings("unchecked")
      List<Long> ids =
          em.createNativeQuery(
                  "select id from public.mail_outbox where status='PENDING' and available_at<=?1"
                      + " order by id for update skip locked limit 1")
              .setParameter(1, now)
              .getResultList();
      return ids.isEmpty() ? null : em.find(MailOutbox.class, ids.getFirst());
    }
    List<MailOutbox> candidates =
        em.createQuery(
                "select m from MailOutbox m where m.status='PENDING' and m.availableAt<=?1"
                    + " order by m.id",
                MailOutbox.class)
            .setParameter(1, now)
            .setMaxResults(1)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .getResultList();
    return candidates.isEmpty() ? null : candidates.getFirst();
  }

  /** Ghi nhận đã claim rồi trả bản map giữ nguyên alias cột của câu `returning` cũ. */
  private static Map<String, Object> markClaimed(
      EntityManager em, MailOutbox row, boolean resetAttempts, OffsetDateTime now) {
    row.setStatus("SENDING");
    row.setAttempts(resetAttempts ? 1 : row.getAttempts() + 1);
    row.setAvailableAt(now.plusMinutes(10));
    em.flush();
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", row.getId());
    result.put("tenant_id", row.getTenantId());
    result.put("recipient_email", row.getRecipientEmail());
    result.put("subject", row.getSubject());
    result.put("encrypted_body", row.getEncryptedBody());
    result.put("attempts", row.getAttempts());
    return result;
  }

  public List<String> status(long id) {
    return query.scalars("select m.status from MailOutbox m where m.id=?1", String.class, id);
  }

  public void markSent(long id) {
    query.execute(
        "update MailOutbox m set m.status='SENT', m.sentAt=?1, m.lastError=null where m.id=?2",
        OffsetDateTime.now(),
        id);
  }

  public void markFailed(long id, String status, int delaySeconds, String error) {
    query.execute(
        "update MailOutbox m set m.status=?1, m.availableAt=?2, m.lastError=?3 where m.id=?4",
        status,
        OffsetDateTime.now().plusSeconds(delaySeconds),
        error,
        id);
  }

  public void updateProvisioningStep(long tenantId, String state) {
    query.execute(
        "update TenantProvisioningStep s set s.state=?1, s.updatedAt=?2"
            + " where s.tenantId=?3 and s.stepNo=6",
        state,
        OffsetDateTime.now(),
        tenantId);
  }
}

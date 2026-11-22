package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.MailOutbox;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

/** Hàng đợi thư và tiến độ gửi thư cấp phát — mọi truy cập DB nằm trong repository. */
@Repository
public class MailOutboxRepository {

  private static final String CLAIM_COLUMNS =
      "id,tenant_id,recipient_email,subject,encrypted_body,attempts";
  private static final String CLAIM_ONE =
      "update public.mail_outbox set status='SENDING',attempts=attempts+1,"
          + "available_at=now()+interval '10 minutes' where id=(select id from public.mail_outbox"
          + " where status='PENDING' and available_at<=now() order by id for update skip locked limit 1)"
          + " returning "
          + CLAIM_COLUMNS;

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

  public void resetStuck() {
    OffsetDateTime now = OffsetDateTime.now();
    query.execute(
        "update MailOutbox m set m.status='PENDING', m.availableAt=?1"
            + " where m.status='SENDING' and m.availableAt<=?1",
        now);
  }

  public List<Map<String, Object>> claimNext() {
    return query.nativeRows(CLAIM_ONE);
  }

  public List<Map<String, Object>> claim(long id) {
    return query.nativeRows(
        "update public.mail_outbox set status='SENDING',attempts=case when status='FAILED' then 1"
            + " else attempts+1 end,available_at=now()+interval '10 minutes'"
            + " where id=?1 and status in ('PENDING','FAILED') returning "
            + CLAIM_COLUMNS,
        id);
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

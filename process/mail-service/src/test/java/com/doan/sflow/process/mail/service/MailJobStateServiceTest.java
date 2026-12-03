package com.doan.sflow.process.mail.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.domain.master.TenantProvisioningStep;
import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.process.mail.repository.MailJobStateRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MailJobStateServiceTest {
  @Mock private MailJobStateRepository mailJobs;
  @Mock private EntityManager entityManager;

  private MailJobStateService state;

  @BeforeEach
  void setUp() {
    state = new MailJobStateService(mailJobs, entityManager, 8, 20, 120);
  }

  @Test
  void deliveryFailureIsRecordedWithRetryDelay() {
    UUID jobId = UUID.randomUUID();
    MailOutbox row =
        MailOutbox.builder()
            .jobId(jobId)
            .status("SENDING")
            .attempts(2)
            .availableAt(OffsetDateTime.now().plusMinutes(2))
            .build();
    when(mailJobs.findByJobId(jobId)).thenReturn(Optional.of(row));

    state.markFailed(jobId, new IllegalStateException("SMTP unavailable"));

    assertEquals("FAILED", row.getStatus());
    assertEquals("SMTP unavailable", row.getLastError());
    assertTrue(row.getAvailableAt().isAfter(OffsetDateTime.now().plusSeconds(100)));
  }

  @Test
  void successfulJobIsNotClaimedAgain() {
    UUID jobId = UUID.randomUUID();
    MailJob job = new MailJob(jobId, null, "person@example.com", "subject", "encrypted");
    MailOutbox row =
        MailOutbox.builder()
            .jobId(jobId)
            .status("SENT")
            .availableAt(OffsetDateTime.now())
            .build();
    when(mailJobs.findByJobId(jobId)).thenReturn(Optional.of(row));

    assertNull(state.claimForDelivery(job));
  }

  @Test
  void deliveryClaimCreatesDurableAttemptAndLease() {
    UUID jobId = UUID.randomUUID();
    MailJob job = new MailJob(jobId, 17L, "person@example.com", "subject", "encrypted");
    MailOutbox row =
        MailOutbox.builder()
            .jobId(jobId)
            .tenantId(17L)
            .recipientEmail(job.recipient())
            .subject(job.subject())
            .encryptedBody(job.encryptedBody())
            .status("PENDING")
            .attempts(0)
            .availableAt(OffsetDateTime.now())
            .build();
    when(mailJobs.findByJobId(jobId)).thenReturn(Optional.empty());
    when(mailJobs.saveAndFlush(any(MailOutbox.class))).thenReturn(row);
    when(entityManager.find(
            TenantProvisioningStep.class,
            new TenantProvisioningStep.Key(17L, (short) 6),
            LockModeType.PESSIMISTIC_WRITE))
        .thenReturn(null);

    MailOutbox claimed = state.claimForDelivery(job);

    assertNotNull(claimed);
    assertEquals("SENDING", claimed.getStatus());
    assertEquals(1, claimed.getAttempts());
    assertTrue(claimed.getAvailableAt().isAfter(OffsetDateTime.now()));
  }
}

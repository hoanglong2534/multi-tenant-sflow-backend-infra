package com.doan.sflow.process.mail.service;

import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.domain.master.TenantProvisioningStep;
import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.process.mail.repository.MailJobStateRepository;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MailJobStateService {
  private static final short PROVISIONING_MAIL_STEP = 6;

  private final MailJobStateRepository mailJobs;
  private final EntityManager entityManager;
  private final int maxAttempts;
  private final int batchSize;
  private final int leaseSeconds;

  public MailJobStateService(
      MailJobStateRepository mailJobs,
      EntityManager entityManager,
      @Value("${sflow.mail.retry.max-attempts:8}") int maxAttempts,
      @Value("${sflow.mail.retry.batch-size:20}") int batchSize,
      @Value("${sflow.mail.retry.lease-seconds:120}") int leaseSeconds) {
    this.mailJobs = mailJobs;
    this.entityManager = entityManager;
    this.maxAttempts = maxAttempts;
    this.batchSize = batchSize;
    this.leaseSeconds = leaseSeconds;
  }

  @Transactional
  public MailOutbox claimForDelivery(MailJob job) {
    OffsetDateTime now = OffsetDateTime.now();
    MailOutbox row = mailJobs.findByJobId(job.id()).orElseGet(() -> newMailJob(job, now));
    if ("SENT".equals(row.getStatus())) return null;
    if ("SENDING".equals(row.getStatus()) && row.getAvailableAt().isAfter(now)) return null;
    if ("FAILED".equals(row.getStatus()) && row.getAvailableAt().isAfter(now)) return null;
    row.setStatus("SENDING");
    row.setAttempts(row.getAttempts() + 1);
    row.setAvailableAt(now.plusSeconds(leaseSeconds));
    row.setLastError(null);
    setProvisioningStep(job.tenantId(), "RUNNING", now);
    return row;
  }

  @Transactional
  public List<MailJob> claimRetryBatch() {
    OffsetDateTime now = OffsetDateTime.now();
    List<MailOutbox> rows =
        mailJobs.findDueForRetry(
            List.of("PENDING", "FAILED", "SENDING"),
            now,
            maxAttempts,
            org.springframework.data.domain.PageRequest.of(0, batchSize));
    return rows.stream()
        .map(
            row -> {
              if (row.getJobId() == null) row.setJobId(UUID.randomUUID());
              row.setStatus("PENDING");
              row.setAvailableAt(now.plusSeconds(leaseSeconds));
              return toJob(row);
            })
        .toList();
  }

  @Transactional
  public void markSent(UUID jobId) {
    mailJobs.findByJobId(jobId).ifPresent(
        row -> {
          row.setStatus("SENT");
          row.setSentAt(OffsetDateTime.now());
          row.setAvailableAt(OffsetDateTime.now());
          row.setLastError(null);
          setProvisioningStep(row.getTenantId(), "DONE", OffsetDateTime.now());
        });
  }

  @Transactional
  public void markFailed(UUID jobId, Throwable failure) {
    mailJobs.findByJobId(jobId).ifPresent(
        row -> {
          OffsetDateTime now = OffsetDateTime.now();
          String message = failure.getMessage() == null
              ? failure.getClass().getSimpleName()
              : failure.getMessage();
          row.setStatus("FAILED");
          row.setAvailableAt(now.plusSeconds(retryDelaySeconds(row.getAttempts())));
          row.setLastError(message.length() > 1000 ? message.substring(0, 1000) : message);
          if (row.getAttempts() >= maxAttempts) setProvisioningStep(row.getTenantId(), "FAILED", now);
        });
  }

  @Transactional
  public void markRetryPublishFailed(UUID jobId, Throwable failure) {
    mailJobs.findByJobId(jobId).ifPresent(
        row -> {
          OffsetDateTime now = OffsetDateTime.now();
          row.setStatus("FAILED");
          row.setAvailableAt(now.plusSeconds(retryDelaySeconds(row.getAttempts())));
          String message = failure.getMessage() == null
              ? failure.getClass().getSimpleName()
              : failure.getMessage();
          row.setLastError(message.length() > 1000 ? message.substring(0, 1000) : message);
        });
  }

  private MailOutbox newMailJob(MailJob job, OffsetDateTime now) {
    return mailJobs.saveAndFlush(
        MailOutbox.builder()
            .jobId(job.id())
            .tenantId(job.tenantId())
            .recipientEmail(job.recipient())
            .subject(job.subject())
            .encryptedBody(job.encryptedBody())
            .status("PENDING")
            .attempts(0)
            .availableAt(now)
            .createdAt(now)
            .build());
  }

  private void setProvisioningStep(Long tenantId, String state, OffsetDateTime now) {
    if (tenantId == null) return;
    TenantProvisioningStep.Key key =
        new TenantProvisioningStep.Key(tenantId, PROVISIONING_MAIL_STEP);
    TenantProvisioningStep step =
        entityManager.find(
            TenantProvisioningStep.class,
            key,
            jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    if (step != null) {
      step.setState(state);
      step.setUpdatedAt(now);
    }
  }

  private static int retryDelaySeconds(int attempts) {
    return Math.min(3600, Math.max(60, attempts * 60));
  }

  private static MailJob toJob(MailOutbox row) {
    return new MailJob(
        row.getJobId(),
        row.getTenantId(),
        row.getRecipientEmail(),
        row.getSubject(),
        row.getEncryptedBody());
  }
}

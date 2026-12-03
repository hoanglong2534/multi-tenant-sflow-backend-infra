package com.doan.sflow.process.mail.service;

import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.messaging.MailJobPublisher;
import com.doan.sflow.process.mail.service.MailJobStateService;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = {"sflow.mail.enabled", "sflow.mail.kafka.enabled"}, havingValue = "true")
public class MailRetryScheduler {
  private static final Logger log = LoggerFactory.getLogger(MailRetryScheduler.class);
  private static final String LOCK_KEY = "sflow:mail:retry-scheduler";
  private static final DefaultRedisScript<Long> RELEASE_LOCK =
      new DefaultRedisScript<>(
          "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
          Long.class);

  private final MailJobStateService state;
  private final MailJobPublisher publisher;
  private final StringRedisTemplate redis;
  private final boolean enabled;

  public MailRetryScheduler(
      MailJobStateService state,
      MailJobPublisher publisher,
      StringRedisTemplate redis,
      @Value("${sflow.mail.enabled:false}") boolean enabled) {
    this.state = state;
    this.publisher = publisher;
    this.redis = redis;
    this.enabled = enabled;
  }

  @Scheduled(fixedDelayString = "${sflow.mail.retry.poll-delay-ms:15000}")
  public void retryFailedMessages() {
    if (!enabled) return;
    String lockToken = UUID.randomUUID().toString();
    try {
      Boolean acquired = redis.opsForValue().setIfAbsent(LOCK_KEY, lockToken, Duration.ofMinutes(2));
      if (!Boolean.TRUE.equals(acquired)) return;
      List<MailJob> jobs = state.claimRetryBatch();
      for (MailJob job : jobs) {
        try {
          publisher.publish(job);
        } catch (RuntimeException ex) {
          state.markRetryPublishFailed(job.id(), ex);
          log.error("Could not republish failed mail job; jobId={}", job.id(), ex);
        }
      }
    } catch (RuntimeException ex) {
      log.error("Mail retry scheduler could not claim or publish jobs", ex);
    } finally {
      try {
        redis.execute(RELEASE_LOCK, List.of(LOCK_KEY), lockToken);
      } catch (RuntimeException ex) {
        log.warn("Mail retry scheduler lock release failed; lock will expire automatically", ex);
      }
    }
  }
}

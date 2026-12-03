package com.doan.sflow.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Publishes encrypted email jobs and returns only after the broker acknowledges them. */
@Component
@ConditionalOnProperty(name = "sflow.mail.kafka.enabled", havingValue = "true")
public class MailJobPublisher {
  private final KafkaTemplate<String, String> kafka;
  private final ObjectMapper objectMapper;
  private final String topic;
  private final long sendTimeoutMs;

  public MailJobPublisher(
      KafkaTemplate<String, String> kafka,
      ObjectMapper objectMapper,
      @Value("${sflow.mail.kafka.topic:sflow.mail.send}") String topic,
      @Value("${sflow.mail.kafka.send-timeout-ms:3000}") long sendTimeoutMs) {
    this.kafka = kafka;
    this.objectMapper = objectMapper;
    this.topic = topic;
    this.sendTimeoutMs = sendTimeoutMs;
  }

  public UUID publish(Long tenantId, String recipient, String subject, String encryptedBody) {
    UUID id = UUID.randomUUID();
    MailJob job = new MailJob(id, tenantId, recipient, subject, encryptedBody);
    publish(job);
    return id;
  }

  public void publish(MailJob job) {
    try {
      String payload = objectMapper.writeValueAsString(job);
      kafka.send(topic, job.id().toString(), payload).get(sendTimeoutMs, TimeUnit.MILLISECONDS);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Could not serialize outgoing mail job", ex);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while publishing outgoing mail job", ex);
    } catch (TimeoutException ex) {
      throw new IllegalStateException("Timed out publishing outgoing mail job", ex);
    } catch (java.util.concurrent.ExecutionException ex) {
      throw new IllegalStateException("Could not publish outgoing mail job", ex.getCause());
    }
  }
}

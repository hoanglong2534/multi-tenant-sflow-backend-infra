package com.doan.sflow.process.mail.api;

import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.process.mail.service.MailDeliveryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = {"sflow.mail.enabled", "sflow.mail.kafka.enabled"}, havingValue = "true")
public class MailJobListener {
  private final ObjectMapper objectMapper;
  private final MailDeliveryService mailDelivery;

  public MailJobListener(ObjectMapper objectMapper, MailDeliveryService mailDelivery) {
    this.objectMapper = objectMapper;
    this.mailDelivery = mailDelivery;
  }

  @KafkaListener(
      topics = "${sflow.mail.kafka.topic:sflow.mail.send}",
      groupId = "${sflow.mail.kafka.group-id:sflow-mail-worker}",
      concurrency = "${sflow.mail.kafka.concurrency:1}")
  public void consume(String payload) {
    try {
      mailDelivery.deliver(objectMapper.readValue(payload, MailJob.class));
    } catch (JsonProcessingException ex) {
      throw new IllegalArgumentException("Invalid mail job message", ex);
    }
  }
}

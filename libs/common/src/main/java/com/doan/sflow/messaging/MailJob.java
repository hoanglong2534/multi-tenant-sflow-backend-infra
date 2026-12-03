package com.doan.sflow.messaging;

import java.util.UUID;

/** Encrypted email payload transported through the mail Kafka topic. */
public record MailJob(
    UUID id,
    Long tenantId,
    String recipient,
    String subject,
    String encryptedBody) {}

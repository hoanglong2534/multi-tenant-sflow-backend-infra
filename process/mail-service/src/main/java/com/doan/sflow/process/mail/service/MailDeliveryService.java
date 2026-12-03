package com.doan.sflow.process.mail.service;

import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.tenancy.TenantSecretCipher;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "sflow.mail.enabled", havingValue = "true")
public class MailDeliveryService {
  private static final Logger log = LoggerFactory.getLogger(MailDeliveryService.class);
  private final MailJobStateService state;
  private final JavaMailSender mailSender;
  private final TenantSecretCipher cipher;
  private final String from;

  public MailDeliveryService(
      MailJobStateService state,
      JavaMailSender mailSender,
      @Value("${sflow.security.app-aes-key-base64:}") String keyBase64,
      @Value("${sflow.mail.from:lienhe@sflow.io.vn}") String from) {
    this.state = state;
    this.mailSender = mailSender;
    this.cipher = new TenantSecretCipher(keyBase64);
    this.from = from;
  }

  public void deliver(MailJob job) {
    MailOutbox row = state.claimForDelivery(job);
    if (row == null) return;
    try {
      send(row);
      state.markSent(job.id());
    } catch (Exception ex) {
      state.markFailed(job.id(), ex);
      log.error("Mail delivery failed; jobId={} attempt={}", job.id(), row.getAttempts(), ex);
    }
  }

  private void send(MailOutbox row) throws Exception {
    String content = cipher.decrypt(row.getEncryptedBody());
    int htmlSeparator = content.indexOf("\n--SFLOW-HTML--\n");
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
    helper.setFrom(from, "SFLOW");
    helper.setTo(row.getRecipientEmail());
    helper.setSubject(row.getSubject());
    if (htmlSeparator < 0) {
      helper.setText(content, false);
    } else {
      helper.setText(
          content.substring(0, htmlSeparator),
          content.substring(htmlSeparator + "\n--SFLOW-HTML--\n".length()));
    }
    mailSender.send(message);
  }
}

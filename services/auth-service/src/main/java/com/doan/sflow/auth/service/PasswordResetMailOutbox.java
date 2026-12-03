package com.doan.sflow.auth.service;

import com.doan.sflow.master.repository.MailOutboxRepository;
import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.messaging.MailJobPublisher;
import com.doan.sflow.tenancy.TenantSecretCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import java.util.UUID;

/**
 * BE-126: xếp thư đặt lại mật khẩu vào cùng hàng đợi thư của org-service (`mail_outbox` ở MASTER
 * DB). Nội dung mã hoá AES-256-GCM bằng đúng khoá `SFLOW_APP_AES_KEY_BASE64` để scheduler bên
 * org-service giải mã và gửi. `tenant_id` để NULL — thư này không phải thư khởi tạo doanh nghiệp,
 * không được đụng tới `tenant_provisioning_steps`.
 */
@Component
public class PasswordResetMailOutbox {
  private static final Logger log = LoggerFactory.getLogger(PasswordResetMailOutbox.class);
  private final MailOutboxRepository mailOutbox;
  private final ObjectProvider<MailJobPublisher> mailJobPublisher;
  private final TenantSecretCipher cipher;
  private final String baseUrl;
  private final boolean kafkaEnabled;

  public PasswordResetMailOutbox(
      MailOutboxRepository mailOutbox,
      ObjectProvider<MailJobPublisher> mailJobPublisher,
      @Value("${sflow.security.app-aes-key-base64:}") String keyBase64,
      @Value("${SFLOW_PAYMENT_PUBLIC_BASE_URL:https://sflow.io.vn}") String publicBaseUrl,
      @Value("${sflow.mail.kafka.enabled:false}") boolean kafkaEnabled) {
    this.mailOutbox = mailOutbox;
    this.mailJobPublisher = mailJobPublisher;
    this.cipher = keyBase64 == null || keyBase64.isBlank() ? null : new TenantSecretCipher(keyBase64);
    this.kafkaEnabled = kafkaEnabled;
    String base = publicBaseUrl == null || publicBaseUrl.isBlank()
        ? "https://sflow.io.vn" : publicBaseUrl.trim();
    this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
  }

  /** Thư đặt lại mật khẩu của một người dùng doanh nghiệp, đúng ngôn ngữ của người nhận. */
  public boolean enqueueTenantReset(String recipient, String fullName, String tenantName,
      String tenantCode, String rawToken, String language) {
    if (cipher == null || recipient == null || recipient.isBlank()) return false;
    String url = baseUrl + "/t/" + tenantCode + "/reset-password/" + rawToken;
    return enqueue(recipient, fullName, tenantName, url, language, false);
  }

  /** Thư đặt lại mật khẩu của quản trị nền tảng. */
  public boolean enqueuePlatformReset(String recipient, String fullName, String rawToken) {
    if (cipher == null || recipient == null || recipient.isBlank()) return false;
    String url = baseUrl + "/reset-password/" + rawToken;
    return enqueue(recipient, fullName, null, url, "vi", true);
  }

  private boolean enqueue(String recipient, String fullName, String tenantName, String url,
      String language, boolean platform) {
    boolean en = "en".equalsIgnoreCase(language);
    String who = fullName == null || fullName.isBlank() ? recipient : fullName;
    String scope = platform || tenantName == null || tenantName.isBlank() ? "" : " (" + tenantName + ")";
    String subject = en ? "Reset your SFLOW password" : "Đặt lại mật khẩu SFLOW";
    String body = en
        ? "Hello " + who + ",\n\nWe received a request to reset your SFLOW password" + scope + ".\n"
            + "Reset link (valid for 30 minutes): " + url + "\n\n"
            + "If you did not request this, ignore this email.\n\nSFLOW — lienhe@sflow.io.vn"
        : "Xin chào " + who + ",\n\nChúng tôi nhận được yêu cầu đặt lại mật khẩu SFLOW" + scope + " của bạn.\n"
            + "Đường dẫn đặt lại (hiệu lực 30 phút): " + url + "\n\n"
            + "Nếu bạn không yêu cầu, hãy bỏ qua thư này.\n\nTrân trọng,\nSFLOW — lienhe@sflow.io.vn";
    String cta = en ? "Reset password" : "Đặt lại mật khẩu";
    String intro = en
        ? "We received a request to reset your SFLOW password"
        : "Chúng tôi nhận được yêu cầu đặt lại mật khẩu SFLOW";
    String hint = en ? "The link is valid for 30 minutes." : "Đường dẫn có hiệu lực 30 phút.";
    String ignore = en ? "If you did not request this, ignore this email."
        : "Nếu bạn không yêu cầu, hãy bỏ qua thư này.";
    String html = "<p>" + html(en ? "Hello " : "Xin chào ") + html(who) + ",</p>"
        + "<p>" + html(intro) + html(scope) + ".</p>"
        + "<p><a href=\"" + html(url) + "\">" + html(cta) + "</a></p>"
        + "<p>" + html(hint) + "</p>"
        + "<p>" + html(ignore) + "</p>"
        + "<p>SFLOW — lienhe@sflow.io.vn</p>";
    try {
      String encryptedBody = cipher.encrypt(body + "\n--SFLOW-HTML--\n" + html);
      if (kafkaEnabled) {
        MailJob job = new MailJob(UUID.randomUUID(), null, recipient, subject, encryptedBody);
        try {
          mailJobPublisher.getObject().publish(job);
        } catch (RuntimeException publishFailure) {
          mailOutbox.enqueue(null, recipient, subject, encryptedBody);
          log.error("Mail job publish failed; persisted encrypted reset mail in retry outbox", publishFailure);
        }
      } else {
        mailOutbox.enqueue(null, recipient, subject, encryptedBody);
      }
      return true;
    } catch (RuntimeException ex) {
      log.error("Could not queue password reset mail; recipient={}", mask(recipient), ex);
      return false;
    }
  }

  private static String html(String value) {
    return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
  }

  private static String mask(String email) {
    int at = email.indexOf('@');
    return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
  }
}

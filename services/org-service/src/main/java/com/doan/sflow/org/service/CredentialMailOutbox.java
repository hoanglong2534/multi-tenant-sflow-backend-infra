package com.doan.sflow.org.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.messaging.MailJob;
import com.doan.sflow.messaging.MailJobPublisher;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.repository.MailOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

/** Durable, encrypted outbox for tenant credentials; SMTP credentials stay in Kubernetes Secret. */
@Slf4j
@Component
public class CredentialMailOutbox {
  private static final SecureRandom RANDOM = new SecureRandom();
  private final MailOutboxRepository mailOutbox;
  private final ObjectProvider<MailJobPublisher> mailJobPublisher;
  private final byte[] aesKey;
  private final boolean enabled;
  private final boolean kafkaEnabled;

  public CredentialMailOutbox(MailOutboxRepository mailOutbox,
      ObjectProvider<MailJobPublisher> mailJobPublisher,
      @Value("${sflow.mail.app-aes-key-base64:}") String keyBase64,
      @Value("${sflow.mail.enabled:false}") boolean enabled,
      @Value("${sflow.mail.kafka.enabled:false}") boolean kafkaEnabled) {
    this.mailOutbox = mailOutbox;
    this.mailJobPublisher = mailJobPublisher;
    this.enabled = enabled;
    this.kafkaEnabled = kafkaEnabled;
    try { this.aesKey = keyBase64.isBlank() ? null : Base64.getDecoder().decode(keyBase64); }
    catch (IllegalArgumentException ex) { throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 must be valid Base64", ex); }
    if (aesKey != null && aesKey.length != 32)
      throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 must decode to exactly 32 bytes");
  }

  public void enqueueTenantCredentials(long tenantId, String recipient, String fullName, String tenantName,
      String tenantCode, String username, String password) {
    String loginUrl = "https://sflow.io.vn/t/" + tenantCode + "/login";
    String body = "Xin chào " + fullName + ",\n\n"
        + "Doanh nghiệp " + tenantName + " đã được khởi tạo trên SFLOW.\n"
        + "Đường dẫn đăng nhập: " + loginUrl + "\n"
        + "Mã doanh nghiệp: " + tenantCode + "\n"
        + "Tên đăng nhập quản trị: " + username + "\n"
        + "Mật khẩu tạm thời: " + password + "\n\n"
        + "Vui lòng đổi mật khẩu ngay sau lần đăng nhập đầu tiên.\n"
        + "Trân trọng,\nSFLOW — lienhe@sflow.io.vn";
    String html;
    try (var template = new ClassPathResource("templates/mail/tenant-credentials.html").getInputStream()) {
      html = StreamUtils.copyToString(template, StandardCharsets.UTF_8)
          .replace("{{fullName}}", html(fullName))
          .replace("{{tenantName}}", html(tenantName))
          .replace("{{tenantCode}}", html(tenantCode))
          .replace("{{username}}", html(username))
          .replace("{{password}}", html(password))
          .replace("{{loginUrl}}", html(loginUrl));
    } catch (Exception ex) {
      throw new IllegalStateException("Cannot load tenant credential email template", ex);
    }
    enqueue(tenantId, recipient, "Thông tin đăng nhập SFLOW — " + tenantName,
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
  }

  /**
   * Xếp thư thông tin tài khoản nhân viên vào worker mail.
   *
   * @return `false` khi dịch vụ thư chưa bật (`sflow.mail.enabled=false`) — tài khoản vẫn hợp lệ, giao diện hiện dải
   *     báo "gửi thư lỗi" và cho gửi lại sau.
   */
  public boolean enqueueUserCredentials(String recipient, String fullName, String tenantName,
      String tenantCode, String username, String password) {
    if (!enabled || aesKey == null) return false;
    String loginUrl = "https://sflow.io.vn/t/" + tenantCode + "/login";
    String body = "Xin chào " + fullName + ",\n\n"
        + "Tài khoản của bạn trên SFLOW (doanh nghiệp " + tenantName + ") đã sẵn sàng.\n"
        + "Đường dẫn đăng nhập: " + loginUrl + "\n"
        + "Tên đăng nhập: " + username + "\n"
        + "Mật khẩu tạm thời: " + password + "\n\n"
        + "Vui lòng đổi mật khẩu ngay sau lần đăng nhập đầu tiên.\n"
        + "Trân trọng,\nSFLOW — lienhe@sflow.io.vn";
    String html;
    try (var template = new ClassPathResource("templates/mail/tenant-credentials.html").getInputStream()) {
      html = StreamUtils.copyToString(template, StandardCharsets.UTF_8)
          .replace("{{fullName}}", html(fullName))
          .replace("{{tenantName}}", html(tenantName))
          .replace("{{tenantCode}}", html(tenantCode))
          .replace("{{username}}", html(username))
          .replace("{{password}}", html(password))
          .replace("{{loginUrl}}", html(loginUrl));
    } catch (Exception ex) {
      throw new IllegalStateException("Cannot load tenant credential email template", ex);
    }
    enqueue(null, recipient, "Thông tin đăng nhập SFLOW — " + tenantName,
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
    return true;
  }

  /**
   * Thư thông tin tài khoản quản trị nền tảng (tạo mới hoặc đặt lại mật khẩu) — BE-26.
   * Đi cùng hàng đợi dùng chung; `mailSent` phản ánh việc đã xếp thư thành công.
   */
  public boolean enqueuePlatformAdminCredentials(String recipient, String fullName, String username,
      String password, boolean reset) {
    if (!enabled || aesKey == null) return false;
    String action = reset ? "đã được đặt lại" : "đã được tạo trên SFLOW";
    String body = "Xin chào " + fullName + ",\n\n"
        + "Tài khoản quản trị nền tảng " + username + " của bạn " + action + ".\n"
        + "Đường dẫn đăng nhập: https://sflow.io.vn/login\n"
        + "Tên đăng nhập: " + username + "\n"
        + "Mật khẩu tạm thời: " + password + "\n\n"
        + "Vui lòng đổi mật khẩu ngay sau lần đăng nhập đầu tiên.\n"
        + "Trân trọng,\nSFLOW — lienhe@sflow.io.vn";
    String html = "<p>Xin chào " + html(fullName) + ",</p>"
        + "<p>Tài khoản quản trị nền tảng <b>" + html(username) + "</b> của bạn " + action + ".</p>"
        + "<p>Tên đăng nhập: <b>" + html(username) + "</b><br>"
        + "Mật khẩu tạm thời: <b>" + html(password) + "</b></p>"
        + "<p>Vui lòng đổi mật khẩu ngay sau lần đăng nhập đầu tiên.</p>"
        + "<p>Trân trọng,<br>SFLOW — lienhe@sflow.io.vn</p>";
    enqueue(null, recipient,
        (reset ? "Mật khẩu mới cho tài khoản quản trị SFLOW — " : "Tài khoản quản trị SFLOW — ")
            + username,
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
    return true;
  }

  /**
   * Thư báo hoá đơn kèm đường dẫn thanh toán (MAIL-08) — dùng khi lập hoá đơn và *Gửi lại thư* (BE-26).
   */
  public boolean enqueueInvoiceMail(String recipient, String tenantName, String invoiceNo,
      String amount, String dueDate, String paymentUrl) {
    if (!enabled || aesKey == null || recipient == null || recipient.isBlank()) return false;
    String body = "Xin chào,\n\n"
        + "SFLOW gửi bạn hoá đơn " + invoiceNo + " của doanh nghiệp " + tenantName + ".\n"
        + "Số tiền: " + amount + "\n"
        + "Hạn thanh toán: " + dueDate + "\n"
        + "Đường dẫn thanh toán: " + paymentUrl + "\n\n"
        + "Trân trọng,\nSFLOW — lienhe@sflow.io.vn";
    String html = "<p>Xin chào,</p>"
        + "<p>SFLOW gửi bạn hoá đơn <b>" + html(invoiceNo) + "</b> của doanh nghiệp "
        + html(tenantName) + ".</p>"
        + "<p>Số tiền: <b>" + html(amount) + "</b><br>Hạn thanh toán: <b>" + html(dueDate) + "</b></p>"
        + "<p><a href=\"" + html(paymentUrl) + "\">Thanh toán trực tuyến</a></p>"
        + "<p>Trân trọng,<br>SFLOW — lienhe@sflow.io.vn</p>";
    enqueue(null, recipient, "Hoá đơn " + invoiceNo + " — SFLOW",
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
    return true;
  }

  /** Publishes one selected message for the background mail worker. */
  public Map<String, Object> sendNow(long id) {
    if (!enabled) throw new BusinessException("MSG-52", "Gửi thư hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    if (!kafkaEnabled)
      throw new BusinessException("MSG-52", "Hàng đợi Redpanda hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    MailOutbox row = mailOutbox.prepareForDispatch(id).orElse(null);
    if (row == null) {
      List<String> states = mailOutbox.status(id);
      if (states.isEmpty())
        throw new BusinessException("MSG-32", "Không tìm thấy thư trong hàng đợi", HttpStatus.NOT_FOUND);
      if ("SENT".equals(states.getFirst())) return Map.of("id", id, "status", "SENT");
      throw new BusinessException("MSG-58", "Thư đang được gửi hoặc chưa thể gửi lại", HttpStatus.CONFLICT);
    }
    return publishForDispatch(row);
  }

  /** Publishes the oldest due message immediately, without waiting for the retry scheduler. */
  public Map<String, Object> sendNextNow() {
    if (!enabled) throw new BusinessException("MSG-52", "Gửi thư hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    if (!kafkaEnabled)
      throw new BusinessException("MSG-52", "Hàng đợi Redpanda hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    MailOutbox row = mailOutbox.prepareNextForDispatch().orElse(null);
    if (row == null) return Map.of("status", "EMPTY", "message", "Không có thư đến hạn gửi");
    return publishForDispatch(row);
  }

  private Map<String, Object> publishForDispatch(MailOutbox row) {
    long id = row.getId();
    MailJob job =
        new MailJob(
            row.getJobId(),
            row.getTenantId(),
            row.getRecipientEmail(),
            row.getSubject(),
            row.getEncryptedBody());
    try {
      mailJobPublisher.getObject().publish(job);
      return Map.of("id", id, "status", "PENDING");
    } catch (RuntimeException ex) {
      String error = ex.getMessage() == null ? "Redpanda publish failed" : ex.getMessage();
      mailOutbox.markPublishFailed(id, error.length() > 1000 ? error.substring(0, 1000) : error);
      log.error("Could not publish mail outbox row to background worker; outboxId={}", id, ex);
      return Map.of("id", id, "status", "FAILED");
    }
  }

  private void enqueue(Long tenantId, String recipient, String subject, String encryptedBody) {
    if (!kafkaEnabled) {
      mailOutbox.enqueue(tenantId, recipient, subject, encryptedBody);
      return;
    }
    try {
      mailJobPublisher.getObject().publish(tenantId, recipient, subject, encryptedBody);
    } catch (RuntimeException publishFailure) {
      mailOutbox.enqueue(tenantId, recipient, subject, encryptedBody);
      log.error("Mail job publish failed; persisted encrypted mail in retry outbox", publishFailure);
    }
  }

  private String html(String value) {
    return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;");
  }

  private String encrypt(String value) {
    try {
      if (aesKey == null) throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 is required to queue credential mail");
      byte[] nonce = new byte[12];
      RANDOM.nextBytes(nonce);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(128, nonce));
      byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
      return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
          .put(nonce).put(encrypted).array());
    } catch (Exception ex) {
      throw new IllegalStateException("Cannot encrypt outgoing credential mail", ex);
    }
  }

}

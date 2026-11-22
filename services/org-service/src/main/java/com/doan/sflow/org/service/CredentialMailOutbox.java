package com.doan.sflow.org.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.repository.MailOutboxRepository;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

/** Durable, encrypted outbox for tenant credentials; SMTP credentials stay in Kubernetes Secret. */
@Slf4j
@Component
public class CredentialMailOutbox {
  private static final SecureRandom RANDOM = new SecureRandom();
  /** Chỉ chạm bảng `mail_outbox` và `tenant_provisioning_steps` ở MASTER DB qua repository. */
  private final MailOutboxRepository mailOutbox;
  private final JavaMailSender mailSender;
  private final String from;
  private final byte[] aesKey;
  private final boolean enabled;

  public CredentialMailOutbox(MailOutboxRepository mailOutbox, JavaMailSender mailSender,
      @Value("${sflow.mail.from:lienhe@sflow.io.vn}") String from,
      @Value("${sflow.mail.app-aes-key-base64:}") String keyBase64,
      @Value("${sflow.mail.enabled:false}") boolean enabled) {
    this.mailOutbox = mailOutbox;
    this.mailSender = mailSender;
    this.from = from;
    this.enabled = enabled;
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
    mailOutbox.enqueue(tenantId, recipient, "Thông tin đăng nhập SFLOW — " + tenantName,
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
  }

  /**
   * Xếp thư thông tin tài khoản NHÂN VIÊN vào hàng đợi — hàng đợi ở MASTER DB, `tenant_id` để NULL để `deliver()`
   * không đụng tới `tenant_provisioning_steps` (chỉ dành cho thư khởi tạo doanh nghiệp).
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
    mailOutbox.enqueue(null, recipient, "Thông tin đăng nhập SFLOW — " + tenantName,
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
    mailOutbox.enqueue(null, recipient,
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
    mailOutbox.enqueue(null, recipient, "Hoá đơn " + invoiceNo + " — SFLOW",
        encrypt(body + "\n--SFLOW-HTML--\n" + html));
    return true;
  }

  @Scheduled(fixedDelayString = "${SFLOW_MAIL_POLL_DELAY_MS:15000}")
  public void deliverPendingMessages() {
    if (!enabled) return;
    mailOutbox.resetStuck();
    List<Map<String, Object>> claimed = mailOutbox.claimNext();
    if (claimed.isEmpty()) return;
    deliver(claimed.getFirst());
  }

  /** Sends one selected pending or failed message synchronously for an authorized admin request. */
  public Map<String, Object> sendNow(long id) {
    if (!enabled) throw new BusinessException("MSG-52", "Gửi thư hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    List<Map<String, Object>> claimed = mailOutbox.claim(id);
    if (claimed.isEmpty()) {
      List<String> states = mailOutbox.status(id);
      if (states.isEmpty()) throw new BusinessException("MSG-32", "Không tìm thấy thư trong hàng đợi", HttpStatus.NOT_FOUND);
      if ("SENT".equals(states.getFirst())) return Map.of("id", id, "status", "SENT");
      throw new BusinessException("MSG-58", "Thư đang được gửi hoặc chưa thể gửi lại", HttpStatus.CONFLICT);
    }
    markProvisioningMail(claimed.getFirst(), "RUNNING");
    deliver(claimed.getFirst());
    String status = mailOutbox.status(id).getFirst();
    return Map.of("id", id, "status", status);
  }

  /** Claims and sends the oldest due message immediately, without waiting for the scheduler. */
  public Map<String, Object> sendNextNow() {
    if (!enabled) throw new BusinessException("MSG-52", "Gửi thư hiện chưa được bật", HttpStatus.SERVICE_UNAVAILABLE);
    List<Map<String, Object>> claimed = mailOutbox.claimNext();
    if (claimed.isEmpty()) return Map.of("status", "EMPTY", "message", "Không có thư đến hạn gửi");
    Map<String, Object> row = claimed.getFirst();
    deliver(row);
    long id = ((Number) row.get("id")).longValue();
    String status = mailOutbox.status(id).getFirst();
    return Map.of("id", id, "status", status);
  }

  private void deliver(Map<String, Object> row) {
    long id = ((Number) row.get("id")).longValue();
    try {
      String content = decrypt(row.get("encrypted_body").toString());
      int htmlSeparator = content.indexOf("\n--SFLOW-HTML--\n");
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
      helper.setFrom(from, "SFLOW");
      helper.setTo(row.get("recipient_email").toString());
      helper.setSubject(row.get("subject").toString());
      if (htmlSeparator < 0) helper.setText(content, false);
      else helper.setText(content.substring(0, htmlSeparator),
          content.substring(htmlSeparator + "\n--SFLOW-HTML--\n".length()));
      mailSender.send(message);
      mailOutbox.markSent(id);
      completeProvisioningMail(row, "DONE");
    } catch (Exception ex) {
      int attempts = ((Number) row.get("attempts")).intValue();
      int delaySeconds = Math.min(3600, attempts * 60);
      String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
      if (error.length() > 1000) error = error.substring(0, 1000);
      mailOutbox.markFailed(id, attempts >= 8 ? "FAILED" : "PENDING", delaySeconds, error);
      if (attempts >= 8) completeProvisioningMail(row, "FAILED");
      log.error("Tenant credential mail delivery failed; outboxId={} attempt={}", id, attempts, ex);
    }
  }

  private void completeProvisioningMail(Map<String, Object> row, String state) {
    Object tenantId = row.get("tenant_id");
    if (tenantId instanceof Number id) mailOutbox.updateProvisioningStep(id.longValue(), state);
  }

  private void markProvisioningMail(Map<String, Object> row, String state) {
    Object tenantId = row.get("tenant_id");
    if (tenantId instanceof Number id) mailOutbox.updateProvisioningStep(id.longValue(), state);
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

  private String decrypt(String encoded) throws Exception {
    byte[] payload = Base64.getDecoder().decode(encoded);
    if (payload.length < 12 + 16) throw new IllegalArgumentException("Invalid encrypted outbox payload");
    ByteBuffer buffer = ByteBuffer.wrap(payload);
    byte[] nonce = new byte[12];
    buffer.get(nonce);
    byte[] encrypted = new byte[buffer.remaining()];
    buffer.get(encrypted);
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(128, nonce));
    return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
  }
}

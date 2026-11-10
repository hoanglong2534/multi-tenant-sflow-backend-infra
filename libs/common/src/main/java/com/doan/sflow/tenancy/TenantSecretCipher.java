package com.doan.sflow.tenancy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM với định dạng khoá dùng chung của hợp đồng `rag-service` (§2.2):
 * base64(nonce 12 byte ‖ bản mã ‖ thẻ xác thực 16 byte), khoá lấy thẳng từ
 * biến môi trường `SFLOW_APP_AES_KEY_BASE64` (đúng 32 byte sau giải base64).
 * Bên Python giải mã bằng thư viện `cryptography` với cùng định dạng.
 */
public final class TenantSecretCipher {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final byte[] key;

  public TenantSecretCipher(String base64Key) {
    if (base64Key == null || base64Key.isBlank())
      throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 is required");
    byte[] decoded;
    try {
      decoded = Base64.getDecoder().decode(base64Key.trim());
    } catch (IllegalArgumentException ex) {
      throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 must be valid Base64", ex);
    }
    if (decoded.length != 32)
      throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 must decode to exactly 32 bytes");
    this.key = decoded;
  }

  /** Mã hoá một chuỗi bí mật, trả về base64(nonce ‖ bản mã ‖ thẻ). */
  public String encrypt(String plainText) {
    try {
      byte[] nonce = new byte[NONCE_BYTES];
      RANDOM.nextBytes(nonce);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
      byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
      return Base64.getEncoder()
          .encodeToString(
              ByteBuffer.allocate(nonce.length + encrypted.length)
                  .put(nonce)
                  .put(encrypted)
                  .array());
    } catch (Exception ex) {
      throw new IllegalStateException("Cannot encrypt tenant secret", ex);
    }
  }

  /** Giải mã chuỗi đã mã hoá (dùng để phục hồi thông số kết nối khi cấp CSDL riêng cho tenant). */
  public String decrypt(String encoded) {
    try {
      byte[] payload = Base64.getDecoder().decode(encoded);
      if (payload.length < NONCE_BYTES + 16)
        throw new IllegalArgumentException("Encrypted payload too short");
      ByteBuffer buffer = ByteBuffer.wrap(payload);
      byte[] nonce = new byte[NONCE_BYTES];
      buffer.get(nonce);
      byte[] encrypted = new byte[buffer.remaining()];
      buffer.get(encrypted);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
      return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    } catch (Exception ex) {
      throw new IllegalStateException("Cannot decrypt tenant secret", ex);
    }
  }
}

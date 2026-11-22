package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LoginResult")
@JsonPropertyOrder({
  "token",
  "expiresAt",
  "mustChangePassword",
  "privacyNoticeRequired",
  "user"
})
@Getter
public class LoginResult {

  private final String token;
  private final String expiresAt;
  private final boolean mustChangePassword;
  private final boolean privacyNoticeRequired;
  private final LoginUser user;

  public LoginResult(
      String token,
      String expiresAt,
      boolean mustChangePassword,
      boolean privacyNoticeRequired,
      LoginUser user) {
    this.token = token;
    this.expiresAt = expiresAt;
    this.mustChangePassword = mustChangePassword;
    this.privacyNoticeRequired = privacyNoticeRequired;
    this.user = user;
  }

}

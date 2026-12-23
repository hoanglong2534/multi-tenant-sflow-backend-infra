package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
public class LoginResult {

  private final String token;
  private final String expiresAt;
  @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  private final String refreshToken;
  private final boolean mustChangePassword;
  private final boolean privacyNoticeRequired;
  private final LoginUser user;

}

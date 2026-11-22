package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "PlatformLoginResult")
@JsonPropertyOrder({"token", "expiresAt", "user"})
@Getter
public class PlatformLoginResult {

  private final String token;
  private final String expiresAt;
  private final PlatformUser user;

  public PlatformLoginResult(String token, String expiresAt, PlatformUser user) {
    this.token = token;
    this.expiresAt = expiresAt;
    this.user = user;
  }

}

package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "PlatformLoginResult")
@JsonPropertyOrder({"token", "expiresAt", "user"})
@Getter
@RequiredArgsConstructor
public class PlatformLoginResult {

  private final String token;
  private final String expiresAt;
  @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
  private final String refreshToken;
  private final PlatformUser user;

}

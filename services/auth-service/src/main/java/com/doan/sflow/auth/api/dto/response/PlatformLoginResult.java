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
  private final PlatformUser user;

}

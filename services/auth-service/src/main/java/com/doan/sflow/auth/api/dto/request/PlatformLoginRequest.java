package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class PlatformLoginRequest {

  @NotBlank private String username;

  @NotBlank private String password;

  private boolean includeRefreshToken;

  public PlatformLoginRequest() {}

  public PlatformLoginRequest(String username, String password) {
    this.username = username;
    this.password = password;
  }

}

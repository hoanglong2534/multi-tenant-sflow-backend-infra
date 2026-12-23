package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Getter
@Setter
public class LoginRequest {

  @NotBlank
  @Size(max = 100)
  private String username;

  @NotBlank
  @Size(max = 256)
  private String password;

  private boolean includeRefreshToken;

  public LoginRequest() {}

  public LoginRequest(String username, String password) {
    this.username = username;
    this.password = password;
  }

}

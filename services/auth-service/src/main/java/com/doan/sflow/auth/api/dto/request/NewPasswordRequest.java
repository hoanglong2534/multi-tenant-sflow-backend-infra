package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class NewPasswordRequest {

  @NotBlank private String token;

  @NotBlank private String newPassword;

  @NotBlank private String confirmPassword;

  public NewPasswordRequest() {}

  public NewPasswordRequest(String token, String newPassword, String confirmPassword) {
    this.token = token;
    this.newPassword = newPassword;
    this.confirmPassword = confirmPassword;
  }

}

package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class ChangePasswordRequest {

  @NotBlank private String currentPassword;

  @NotBlank private String newPassword;

  @NotBlank private String confirmPassword;

  public ChangePasswordRequest() {}

  public ChangePasswordRequest(
      String currentPassword, String newPassword, String confirmPassword) {
    this.currentPassword = currentPassword;
    this.newPassword = newPassword;
    this.confirmPassword = confirmPassword;
  }

}

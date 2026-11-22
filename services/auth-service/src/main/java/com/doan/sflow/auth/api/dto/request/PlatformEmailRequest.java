package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class PlatformEmailRequest {

  @NotBlank @Email private String email;

  public PlatformEmailRequest() {}

  public PlatformEmailRequest(String email) {
    this.email = email;
  }

}

package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class ResetTokenRequest {

  @NotBlank private String token;

  public ResetTokenRequest() {}

  public ResetTokenRequest(String token) {
    this.token = token;
  }

}

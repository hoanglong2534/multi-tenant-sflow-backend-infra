package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"valid", "expiresAt"})
@Getter
public class ResetTokenStatus {

  private final boolean valid;
  private final String expiresAt;

  public ResetTokenStatus(boolean valid, String expiresAt) {
    this.valid = valid;
    this.expiresAt = expiresAt;
  }

}

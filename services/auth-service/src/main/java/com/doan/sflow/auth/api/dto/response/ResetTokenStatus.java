package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"valid", "expiresAt"})
@Getter
@RequiredArgsConstructor
public class ResetTokenStatus {

  private final boolean valid;
  private final String expiresAt;

}

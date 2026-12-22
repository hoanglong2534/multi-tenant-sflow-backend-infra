package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.doan.sflow.response.ApiError;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LoginInfoResponse")
@JsonPropertyOrder({"success", "data", "meta", "error"})
@Getter
@RequiredArgsConstructor
public class LoginInfoEnvelope {

  private final boolean success;
  private final LoginInfo data;
  private final Object meta;
  private final ApiError error;

}

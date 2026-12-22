package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.doan.sflow.response.ApiError;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LoginResponse")
@JsonPropertyOrder({"success", "data", "meta", "error"})
@Getter
@RequiredArgsConstructor
public class LoginEnvelope {

  private final boolean success;
  private final LoginResult data;
  private final Object meta;
  private final ApiError error;

}

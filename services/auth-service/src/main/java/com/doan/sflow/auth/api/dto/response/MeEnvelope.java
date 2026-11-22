package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.doan.sflow.response.ApiError;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "MeResponse")
@JsonPropertyOrder({"success", "data", "meta", "error"})
@Getter
public class MeEnvelope {

  private final boolean success;
  private final Me data;
  private final Object meta;
  private final ApiError error;

  public MeEnvelope(boolean success, Me data, Object meta, ApiError error) {
    this.success = success;
    this.data = data;
    this.meta = meta;
    this.error = error;
  }

}

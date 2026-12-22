package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "LoginInfo")
@JsonPropertyOrder({
  "tenantCode",
  "displayName",
  "logoUrl",
  "primaryColor",
  "defaultLanguage"
})
@Getter
@RequiredArgsConstructor
public class LoginInfo {

  private final String tenantCode;
  private final String displayName;
  private final String logoUrl;
  private final String primaryColor;
  private final String defaultLanguage;

}

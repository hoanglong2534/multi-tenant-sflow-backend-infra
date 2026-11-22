package com.doan.sflow.auth.api.dto.response;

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
public class LoginInfo {

  private final String tenantCode;
  private final String displayName;
  private final String logoUrl;
  private final String primaryColor;
  private final String defaultLanguage;

  public LoginInfo(
      String tenantCode,
      String displayName,
      String logoUrl,
      String primaryColor,
      String defaultLanguage) {
    this.tenantCode = tenantCode;
    this.displayName = displayName;
    this.logoUrl = logoUrl;
    this.primaryColor = primaryColor;
    this.defaultLanguage = defaultLanguage;
  }

}

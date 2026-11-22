package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"code", "displayName", "logoUrl", "primaryColor"})
@Getter
public class TenantBranding {

  private final String code;
  private final String displayName;
  private final String logoUrl;
  private final String primaryColor;

  public TenantBranding(String code, String displayName, String logoUrl, String primaryColor) {
    this.code = code;
    this.displayName = displayName;
    this.logoUrl = logoUrl;
    this.primaryColor = primaryColor;
  }

}

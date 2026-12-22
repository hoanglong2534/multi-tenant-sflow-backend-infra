package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"code", "displayName", "logoUrl", "primaryColor"})
@Getter
@RequiredArgsConstructor
public class TenantBranding {

  private final String code;
  private final String displayName;
  private final String logoUrl;
  private final String primaryColor;

}

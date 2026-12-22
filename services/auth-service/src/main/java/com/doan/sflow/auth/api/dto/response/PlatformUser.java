package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"id", "username", "fullName", "scope", "mustChangePassword"})
@Getter
@RequiredArgsConstructor
public class PlatformUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String scope;
  private final boolean mustChangePassword;

}

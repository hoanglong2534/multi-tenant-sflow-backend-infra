package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"id", "username", "fullName", "scope", "mustChangePassword"})
@Getter
public class PlatformUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String scope;
  private final boolean mustChangePassword;

  public PlatformUser(
      long id, String username, String fullName, String scope, boolean mustChangePassword) {
    this.id = id;
    this.username = username;
    this.fullName = fullName;
    this.scope = scope;
    this.mustChangePassword = mustChangePassword;
  }

}

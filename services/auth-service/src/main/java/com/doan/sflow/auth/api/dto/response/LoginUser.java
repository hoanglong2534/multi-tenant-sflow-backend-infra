package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"id", "username", "fullName", "language"})
@Getter
public class LoginUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String language;

  public LoginUser(long id, String username, String fullName, String language) {
    this.id = id;
    this.username = username;
    this.fullName = fullName;
    this.language = language;
  }

}

package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"id", "username", "fullName", "language"})
@Getter
@RequiredArgsConstructor
public class LoginUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String language;

}

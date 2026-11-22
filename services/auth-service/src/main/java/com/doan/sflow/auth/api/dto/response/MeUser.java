package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({
  "id",
  "username",
  "fullName",
  "avatarUrl",
  "language",
  "departmentId",
  "positionId"
})
@Getter
public class MeUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String avatarUrl;
  private final String language;
  private final long departmentId;
  private final Long positionId;

  public MeUser(
      long id,
      String username,
      String fullName,
      String avatarUrl,
      String language,
      long departmentId,
      Long positionId) {
    this.id = id;
    this.username = username;
    this.fullName = fullName;
    this.avatarUrl = avatarUrl;
    this.language = language;
    this.departmentId = departmentId;
    this.positionId = positionId;
  }

}

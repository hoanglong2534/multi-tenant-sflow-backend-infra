package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
public class MeUser {

  private final long id;
  private final String username;
  private final String fullName;
  private final String avatarUrl;
  private final String language;
  private final long departmentId;
  private final Long positionId;

}

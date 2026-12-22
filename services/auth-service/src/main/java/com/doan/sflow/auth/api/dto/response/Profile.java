package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

@JsonPropertyOrder({
  "userId",
  "username",
  "fullName",
  "email",
  "phone",
  "gender",
  "dob",
  "avatarUrl",
  "departmentName",
  "positionName",
  "roleNames",
  "language"
})
@Getter
@RequiredArgsConstructor
public class Profile {

  private final long userId;
  private final String username;
  private final String fullName;
  private final String email;
  private final String phone;
  private final String gender;
  private final String dob;
  private final String avatarUrl;
  private final String departmentName;
  private final String positionName;
  private final List<String> roleNames;
  private final String language;

}

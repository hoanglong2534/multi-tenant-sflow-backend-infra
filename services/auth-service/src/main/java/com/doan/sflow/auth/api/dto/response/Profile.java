package com.doan.sflow.auth.api.dto.response;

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

  public Profile(
      long userId,
      String username,
      String fullName,
      String email,
      String phone,
      String gender,
      String dob,
      String avatarUrl,
      String departmentName,
      String positionName,
      List<String> roleNames,
      String language) {
    this.userId = userId;
    this.username = username;
    this.fullName = fullName;
    this.email = email;
    this.phone = phone;
    this.gender = gender;
    this.dob = dob;
    this.avatarUrl = avatarUrl;
    this.departmentName = departmentName;
    this.positionName = positionName;
    this.roleNames = roleNames;
    this.language = language;
  }

}

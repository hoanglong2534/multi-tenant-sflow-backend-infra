package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProfileUpdate {

  private String phone;
  private String gender;
  private String birthDate;
  private String language;

  public ProfileUpdate() {}

  public ProfileUpdate(String phone, String gender, String birthDate, String language) {
    this.phone = phone;
    this.gender = gender;
    this.birthDate = birthDate;
    this.language = language;
  }

}

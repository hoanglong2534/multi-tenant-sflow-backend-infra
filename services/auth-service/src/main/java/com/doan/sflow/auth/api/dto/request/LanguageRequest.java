package com.doan.sflow.auth.api.dto.request;

import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;

@Getter
@Setter
public class LanguageRequest {

  @NotBlank private String language;

  public LanguageRequest() {}

  public LanguageRequest(String language) {
    this.language = language;
  }

}

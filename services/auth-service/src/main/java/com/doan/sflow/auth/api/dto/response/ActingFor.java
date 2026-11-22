package com.doan.sflow.auth.api.dto.response;

import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"fullName", "toDate"})
@Getter
public class ActingFor {

  private final String fullName;
  private final String toDate;

  public ActingFor(String fullName, String toDate) {
    this.fullName = fullName;
    this.toDate = toDate;
  }

}

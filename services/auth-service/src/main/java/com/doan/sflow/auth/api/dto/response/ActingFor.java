package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"fullName", "toDate"})
@Getter
@RequiredArgsConstructor
public class ActingFor {

  private final String fullName;
  private final String toDate;

}

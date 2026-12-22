package com.doan.sflow.auth.api.dto.response;

import lombok.RequiredArgsConstructor;
import lombok.Getter;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

@Schema(name = "CurrentIdentity")
@JsonPropertyOrder({
  "user",
  "tenant",
  "permissions",
  "isTenantAdmin",
  "managedDepartmentIds",
  "actingFor",
  "modules",
  "mustChangePassword",
  "privacyNoticeRequired"
})
@Getter
@RequiredArgsConstructor
public class Me {

  private final MeUser user;
  private final TenantBranding tenant;
  private final List<String> permissions;
  private final boolean isTenantAdmin;
  private final List<Long> managedDepartmentIds;
  private final List<ActingFor> actingFor;
  private final Map<String, Boolean> modules;
  private final boolean mustChangePassword;
  private final boolean privacyNoticeRequired;

  @JsonProperty("isTenantAdmin")
  public boolean isTenantAdmin() {
    return isTenantAdmin;
  }

}

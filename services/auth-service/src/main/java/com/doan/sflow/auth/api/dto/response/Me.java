package com.doan.sflow.auth.api.dto.response;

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

  public Me(
      MeUser user,
      TenantBranding tenant,
      List<String> permissions,
      boolean isTenantAdmin,
      List<Long> managedDepartmentIds,
      List<ActingFor> actingFor,
      Map<String, Boolean> modules,
      boolean mustChangePassword,
      boolean privacyNoticeRequired) {
    this.user = user;
    this.tenant = tenant;
    this.permissions = permissions;
    this.isTenantAdmin = isTenantAdmin;
    this.managedDepartmentIds = managedDepartmentIds;
    this.actingFor = actingFor;
    this.modules = modules;
    this.mustChangePassword = mustChangePassword;
    this.privacyNoticeRequired = privacyNoticeRequired;
  }

  @JsonProperty("isTenantAdmin")
  public boolean isTenantAdmin() {
    return isTenantAdmin;
  }

}

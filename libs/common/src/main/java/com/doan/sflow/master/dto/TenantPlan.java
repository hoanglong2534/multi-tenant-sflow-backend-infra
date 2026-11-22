package com.doan.sflow.master.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Thông tin gói hiện hiệu lực của tenant, dùng cho quota và bật/tắt module. */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantPlan {

  private String packageName;
  private Integer maxUsers;
  private Integer maxTicketsPerMonth;
  private boolean ticketsEnabled;
  private boolean reportEnabled;
  private boolean aiEnabled;
}

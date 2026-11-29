package com.doan.sflow.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PageMeta {

  private int page;
  private int size;
  private long totalElements;
  private int totalPages;
  private String sort;
  private Object summary;
  private Object quota;
  private Object overview;
  /** Bộ lọc bổ sung cho trang hàng đợi việc chung (BE-118); chỉ có khi máy chủ trả. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  private Object filters;
}

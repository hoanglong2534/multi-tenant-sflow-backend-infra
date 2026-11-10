package com.doan.sflow.response;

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
}

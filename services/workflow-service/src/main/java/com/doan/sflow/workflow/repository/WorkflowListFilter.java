package com.doan.sflow.workflow.repository;

import java.util.Set;
import lombok.Getter;

/** Tiêu chí lọc/phân trang do service đưa xuống repository; repository tự dựng HQL. */
@Getter
public class WorkflowListFilter {
  private final Set<String> statuses;
  private final String q;
  private final String like;
  private final int page;
  private final int size;
  private final String sortKey;
  private final String sortDirection;

  public WorkflowListFilter(
      Set<String> statuses,
      String q,
      String like,
      int page,
      int size,
      String sortKey,
      String sortDirection) {
    this.statuses = statuses;
    this.q = q;
    this.like = like;
    this.page = page;
    this.size = size;
    this.sortKey = sortKey;
    this.sortDirection = sortDirection;
  }
}

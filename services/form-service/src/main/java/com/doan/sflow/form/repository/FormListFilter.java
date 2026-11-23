package com.doan.sflow.form.repository;

import java.util.List;
import java.util.Set;
import lombok.Getter;

/** Tiêu chí lọc/formRow do service đưa xuống repository; repository tự dựng HQL. */
@Getter
public class FormListFilter {
  private final Set<String> statuses;
  private final List<Long> selectedCategories;
  private final String formType;
  private final Long workflowId;
  private final String like;
  private final String sortKey;
  private final String sortDirection;
  private final int page;
  private final int size;

  public FormListFilter(
      Set<String> statuses,
      List<Long> selectedCategories,
      String formType,
      Long workflowId,
      String like,
      String sortKey,
      String sortDirection,
      int page,
      int size) {
    this.statuses = statuses;
    this.selectedCategories = selectedCategories;
    this.formType = formType;
    this.workflowId = workflowId;
    this.like = like;
    this.sortKey = sortKey;
    this.sortDirection = sortDirection;
    this.page = page;
    this.size = size;
  }
}

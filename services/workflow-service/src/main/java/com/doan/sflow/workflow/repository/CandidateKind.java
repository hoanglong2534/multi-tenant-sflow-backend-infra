package com.doan.sflow.workflow.repository;

/** Cách xác định ứng viên; repository tự chọn truy vấn tương ứng. */
public enum CandidateKind {
  SPECIFIC_USER,
  SPECIFIC_ROLE,
  DEPARTMENT_POOL,
  DEPARTMENT_MANAGER,
  RANK_THRESHOLD
}

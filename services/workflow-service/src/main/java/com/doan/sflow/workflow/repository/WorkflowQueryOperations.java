package com.doan.sflow.workflow.repository;

import java.util.List;
import java.util.Map;

/** Truy vấn tenant của workflow: service không thấy HQL hay EntityManager. */
public interface WorkflowQueryOperations {

  List<Map<String, Object>> findWorkflowPage(WorkflowListFilter filter);

  long countWorkflows(WorkflowListFilter filter);

  /** Trả về null khi không có dòng; service tự quyết định lỗi MSG-32. */
  Map<String, Object> findWorkflowRow(long id);

  List<Map<String, Object>> findStepRows(long workflowId);

  List<Map<String, Object>> findWorkflowForms(long id);

  List<Map<String, Object>> findFormsUsingWorkflow(long id);

  long countRunningTickets(long id);

  /** Trả về null khi quy trình chưa có mẫu đơn. */
  Long findLatestFormId(long workflowId);

  List<Map<String, Object>> findConditionFields(long formId);

  List<Map<String, Object>> findApproverCandidates(List<Long> ids);

  List<Long> findCandidateIds(CandidateKind kind, Object arg);

  boolean hasPermission(long actor, String code);

  List<Long> findActiveUserId(long userId);

  List<Long> findRoleMemberIds(long roleId);

  List<Long> findManagerId(long submitterId);

  List<Long> findDepartmentChain(long submitterId);

  <T> T getReference(Class<T> type, Object id);

  <T> T save(T entity);
}

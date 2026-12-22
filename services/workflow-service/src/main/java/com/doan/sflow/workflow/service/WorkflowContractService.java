package com.doan.sflow.workflow.service;

import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.Workflow;
import com.doan.sflow.domain.entity.WorkflowStep;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.FieldErrorDetail;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.workflow.repository.ApproverRepository;
import com.doan.sflow.workflow.repository.DepartmentRepository;
import com.doan.sflow.workflow.repository.RoleRepository;
import com.doan.sflow.workflow.repository.TenantAuditLogRepository;
import com.doan.sflow.workflow.repository.WorkflowContractRepository;
import com.doan.sflow.workflow.repository.WorkflowRepository;
import com.doan.sflow.workflow.repository.WorkflowStepRepository;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

public interface WorkflowContractService {
  public PageResult<Map<String, Object>> list( int page, int size, String q, String status, String sort);

  public Map<String, Object> detail(long id);

  public List<Map<String, Object>> forms(long id);

  public Map<String, Object> validation(long id);

  public Map<String, Object> diagram(long id);

  public Map<String, Object> create(Map<String, Object> req);

  public Map<String, Object> update(long id, Map<String, Object> req);

  public void delete(long id);

  public Map<String, Object> setActive(long id, boolean active);

  public Map<String, Object> setActive(long id, boolean active, long actor);

  public Map<String, Object> duplicate(long id, Map<String, Object> request);

  public List<Map<String, Object>> steps(long workflowId);

  public Map<String, Object> step(long workflowId, long stepId);

  public List<Map<String, Object>> conditionFields(long workflowId);

  public Map<String, Object> assignmentRule(long workflowId, long stepId, Map<String, Object> req);

  public Map<String, Object> delegate(long workflowId, long stepId, Map<String, Object> req);

  public List<Map<String, Object>> candidatesPreview(long workflowId, Map<String, Object> req);

  public Map<String, Object> setConditions(long workflowId, long stepId, Map<String, Object> req);

  public Map<String, Object> evaluateConditions( long workflowId, long stepId, Map<String, Object> req);

  public Map<String, Object> createStep(long workflowId, Map<String, Object> req);

  public Map<String, Object> updateStep(long workflowId, long stepId, Map<String, Object> req);

  public void deleteStep(long workflowId, long stepId);

  public List<Map<String, Object>> reorder(long workflowId, List<Map<String, Object>> order);
}

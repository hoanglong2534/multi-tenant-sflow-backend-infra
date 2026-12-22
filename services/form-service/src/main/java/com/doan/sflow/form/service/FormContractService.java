package com.doan.sflow.form.service;

import com.doan.sflow.domain.entity.FormCategory;
import com.doan.sflow.domain.entity.FormField;
import com.doan.sflow.domain.entity.FormTemplate;
import com.doan.sflow.domain.entity.FormVersion;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.Workflow;
import com.doan.sflow.domain.entity.WorkflowStep;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.form.repository.FormCategoryRepository;
import com.doan.sflow.form.repository.FormContractRepository;
import com.doan.sflow.form.repository.FormFieldRepository;
import com.doan.sflow.form.repository.FormTemplateRepository;
import com.doan.sflow.form.repository.FormVersionRepository;
import com.doan.sflow.form.repository.TenantAuditLogRepository;
import com.doan.sflow.form.repository.TicketLookupRepository;
import com.doan.sflow.form.repository.UserLookupRepository;
import com.doan.sflow.form.repository.WorkflowLookupRepository;
import com.doan.sflow.form.repository.WorkflowStepRepository;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.util.QueryResultSupport;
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

public interface FormContractService {
  public List<Map<String, Object>> categories();

  public Map<String, Object> createCategory(Map<String, Object> req);

  public Map<String, Object> category(long id);

  public Map<String, Object> updateCategory(long id, Map<String, Object> req);

  public void reorderCategories(List<Map<String, Object>> items);

  public void deleteCategory(long id);

  public PageResult<Map<String, Object>> list( int page, int size, List<String> requestedStatuses, List<Long> categoryIds, String formType, Long workflowId, String q, String sort);

  public Map<String, Object> create(Map<String, Object> req, long actor);

  public Map<String, Object> detail(long id);

  public Map<String, Object> update(long id, Map<String, Object> req);

  public void delete(long id);

  public Map<String, Object> replaceFields(long id, List<Map<String, Object>> fields);

  public List<Map<String, Object>> publishCheck(long id);

  public Map<String, Object> workflowCheck(long id, Long workflowId);

  public int workflowLinked(long id);

  public List<Map<String, Object>> fieldReferences(long id, String fieldKey);

  public Map<String, Object> publish(long id, long actor);

  public Map<String, Object> archive(long id);

  public Map<String, Object> archive(long id, String reason);

  public Map<String, Object> archive(long id, String reason, long actor);

  public Map<String, Object> duplicate(long id, long actor, Map<String, Object> request);

  public List<Map<String, Object>> versions(long id);

  public Map<String, Object> restore(long id, int version);

  public Map<String, Object> restoreSourceVersion(long id, long sourceVersionId);
}

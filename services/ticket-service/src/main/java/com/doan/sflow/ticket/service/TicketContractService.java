package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.ticket.repository.CodeSequenceRepository;
import com.doan.sflow.ticket.repository.TenantAuditLogRepository;
import com.doan.sflow.ticket.repository.TicketApprovalLogRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketQueueContractRepository;
import com.doan.sflow.ticket.repository.TicketSubmissionHistoryRepository;
import com.doan.sflow.ticket.repository.UserRepository;
import com.doan.sflow.ticket.repository.WorkflowStepRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

public interface TicketContractService {
  public Map<String, Object> create(long actor, Map<String, Object> req);

  public long internalKnowledgeFileStorage();

  public Map<String, Object> update(long id, long actor, Map<String, Object> req);

  public void delete(long id, long actor);

  public Map<String, Object> submit(long id, long actor, Map<String, Object> req);

  public List<Map<String, Object>> forwardCandidates( long ticketId, long actor, String mode, String q);

  public Map<String, Object> forward(long ticketId, long actor, Map<String, Object> request);

  public List<Map<String, Object>> reassignCandidates(long ticketId, long actor, String q);

  public Map<String, Object> reassign(long ticketId, long actor, Map<String, Object> request);

  public List<Map<String, Object>> pathPreview(long actor, Map<String, Object> req);

  public Map<String, Object> recall(long id, long actor);

  public Map<String, Object> cancelRevision(long id, long actor);

  public Map<String, Object> resubmit(long id, long actor, Map<String, Object> req);

  public Map<String, Object> action(long id, long actor, String action, String comment);

  public Map<String, Object> requireOwnedTicket(long id, long actor);

  public Map<String, Object> detail(long id, long actor, boolean enforceOwner);

  public Map<String, Object> get(long id, long actor);

  public void validateDepartmentScope(long actor, String ids);
}

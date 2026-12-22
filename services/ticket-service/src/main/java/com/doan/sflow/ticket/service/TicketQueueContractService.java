package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.WorkflowStepRepository;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

public interface TicketQueueContractService {
  public PageResult<Map<String, Object>> queue(long actor, int page, int size, Long formId);

  public PageResult<Map<String, Object>> queue( long actor, int page, int size, Collection<Long> departmentIds, Collection<Long> formIds, boolean nearDueOnly);

  public Map<String, Object> claim(long ticketId, long actor);

  public Map<String, Object> release(long ticketId, long actor);
}

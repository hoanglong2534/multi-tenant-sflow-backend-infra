package com.doan.sflow.ticket.service;

import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

public interface TicketCatalogContractService {
  public List<Map<String, Object>> formCatalog(long actor, String query, Long categoryId);

  public Map<String, Object> ticketQuota();

  public Map<String, Object> formCatalogDetail(long formId, long actor);

  public List<Map<String, Object>> frontendFormFields(long formId);

  public Map<String, Object> requester(long actor);
}

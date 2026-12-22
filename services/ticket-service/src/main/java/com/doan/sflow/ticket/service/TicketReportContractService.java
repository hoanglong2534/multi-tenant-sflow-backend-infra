package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketReportContractRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;

public interface TicketReportContractService {
  public Map<String, Object> reportDashboard(long actor);

  public Map<String, Object> reportDashboard(long actor, Long selectedDepartmentId);

  public Map<String, Object> reportTickets(long actor, Map<String, String> filters);

  public byte[] exportTicketReport(long actor, Map<String, String> filters);
}

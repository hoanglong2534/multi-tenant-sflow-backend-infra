package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import com.doan.sflow.ticket.repository.TicketSearchContractRepository;
import com.doan.sflow.ticket.repository.UserRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;

public interface TicketSearchContractService {
  public PageResult<Map<String, Object>> list(int page, int size, String status, String q, String sort, Map<String,String> filters, long actor);

  public PageResult<Map<String, Object>> mine(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters);

  public PageResult<Map<String, Object>> related(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters);

  public Map<String, Object> export(long actor, String status, String q);

  public byte[] exportTickets( long actor, String scope, String statuses, String q, String sort, Map<String, String> filters);

  public PageResult<Map<String, Object>> assigned(long actor, int page, int size, String status, String q, String sort, Map<String,String> filters);

  public PageResult<Map<String, Object>> department(long actor, int page, int size, String status, String q, String departmentIds, String sort, Map<String,String> filters);

  public List<Map<String, Object>> timeline(long id, long actor);
}

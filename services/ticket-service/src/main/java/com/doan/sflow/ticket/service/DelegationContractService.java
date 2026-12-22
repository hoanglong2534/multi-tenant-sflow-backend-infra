package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.Delegation;
import com.doan.sflow.domain.entity.Notification;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.ticket.repository.DelegationContractRepository;
import com.doan.sflow.ticket.repository.NotificationContractRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

public interface DelegationContractService {
  public List<Map<String, Object>> list(long actor, String state);

  public Map<String, Object> overview(long actor, String state);

  public List<Map<String, Object>> candidates(long actor, String query);

  public Map<String, Object> create(long actor, Map<String, Object> input);

  public Map<String, Object> update(long id, long actor, Map<String, Object> input);

  public Map<String, Object> cancel(long id, long actor);

  public void delete(long id, long actor);
}

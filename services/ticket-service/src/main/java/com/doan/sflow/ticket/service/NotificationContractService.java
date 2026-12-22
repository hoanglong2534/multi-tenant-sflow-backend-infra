package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.NotificationContractRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationContractService {
  public PageResult<Map<String, Object>> notifications( long actor, int page, int size, List<String> types, Boolean read);

  public long unreadCount(long actor);

  public Map<String, Object> markNotificationRead(long id, long actor);

  public int markAllNotificationsRead(long actor);

  public void notifyUser(long userId, String type, String title, long ticketId);
}

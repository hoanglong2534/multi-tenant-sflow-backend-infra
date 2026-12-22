package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.*;
import com.doan.sflow.ticket.repository.*;
import java.nio.file.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class TicketQueueAccess {
  private final TicketQueueContractRepository queueRepository;
  private final ObjectMapper mapper;

  boolean eligibleQueueCandidate(WorkflowStep step, long actor) {
    if (!"ROLE".equals(step.getAssignmentType())) return false;
    Long roleId = jsonRoleId(step.getAssignmentValue());
    return roleId != null && isActiveUser(actor) && roleIds(actor).contains(roleId);
  }

  Long jsonRoleId(Object raw) {
    Object decoded = raw;
    try {
      if (raw instanceof String s) decoded = mapper.readValue(s, Object.class);
    } catch (Exception ignored) {
    }
    if (decoded instanceof Map<?, ?> m) decoded = m.get("roleId");
    if (decoded instanceof Number n) return n.longValue();
    // Khớp cast ::bigint của SQL cũ: chấp nhận cả {"roleId":"5"} và assignment_value scalar "5".
    if (decoded instanceof String s) {
      try { return Long.valueOf(s.trim()); }
      catch (NumberFormatException ignored) { return null; }
    }
    return null;
  }

  boolean isActiveUser(long actor) {
    Boolean active = queueRepository.isUserActive(actor);
    return Boolean.TRUE.equals(active);
  }

  Set<Long> roleIds(long user) {
    Set<Long> result = new HashSet<>(queueRepository.findDirectRoles(user));
    result.addAll(queueRepository.findPositionRoles(user));
    return result;
  }
}

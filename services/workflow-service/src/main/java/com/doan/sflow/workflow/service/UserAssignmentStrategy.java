package com.doan.sflow.workflow.service;

import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class UserAssignmentStrategy implements AssignmentStrategy {
  private final WorkflowJpaSupport jpa;

  public UserAssignmentStrategy(WorkflowJpaSupport jpa) {
    this.jpa = jpa;
  }

  public boolean supports(String type) {
    return "USER".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    Object user = value instanceof Map<?, ?> m ? m.get("userId") : value;
    if (!(user instanceof Number n)) return List.of();
    return jpa.findActiveUserId(n.longValue());
  }
}

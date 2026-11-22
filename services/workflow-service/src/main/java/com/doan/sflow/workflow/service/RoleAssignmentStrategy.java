package com.doan.sflow.workflow.service;

import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class RoleAssignmentStrategy implements AssignmentStrategy {
  private final WorkflowJpaSupport jpa;

  public RoleAssignmentStrategy(WorkflowJpaSupport jpa) {
    this.jpa = jpa;
  }

  public boolean supports(String type) {
    return "ROLE".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    Object role = value instanceof Map<?, ?> m ? m.get("roleId") : value;
    if (!(role instanceof Number n)) return List.of();
    return jpa.findRoleMemberIds(n.longValue());
  }
}

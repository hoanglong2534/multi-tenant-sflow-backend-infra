package com.doan.sflow.workflow.service;

import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DirectManagerStrategy implements AssignmentStrategy {
  private final WorkflowJpaSupport jpa;

  public DirectManagerStrategy(WorkflowJpaSupport jpa) {
    this.jpa = jpa;
  }

  public boolean supports(String type) {
    return "DIRECT_MANAGER".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    return jpa.findManagerId(submitterId);
  }
}

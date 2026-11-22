package com.doan.sflow.workflow.service;

import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DepartmentHeadStrategy implements AssignmentStrategy {
  private final WorkflowJpaSupport jpa;

  public DepartmentHeadStrategy(WorkflowJpaSupport jpa) {
    this.jpa = jpa;
  }

  public boolean supports(String type) {
    return "DEPARTMENT_HEAD".equals(type) || "SUBMITTER_DEPT_HEAD".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    return jpa.findDepartmentChain(submitterId);
  }
}

package com.doan.sflow.workflow.service;

import java.util.List;

public interface AssignmentStrategy {
  boolean supports(String assignmentType);

  List<Long> resolve(long submitterId, Object assignmentValue);
}

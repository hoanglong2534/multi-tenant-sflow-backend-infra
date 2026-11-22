package com.doan.sflow.workflow.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.doan.sflow.workflow.repository.WorkflowJpaSupport;
import com.doan.sflow.workflow.repository.WorkflowRepository;
import com.doan.sflow.workflow.repository.WorkflowStepRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class WorkflowServiceValidationTest {
  @Test
  void createRejectsMissingRequestBeforePersistence() {
    WorkflowService service =
        new WorkflowService(
            mock(WorkflowJpaSupport.class),
            mock(WorkflowRepository.class),
            mock(WorkflowStepRepository.class),
            List.of(),
            new ObjectMapper());

    assertThrows(RuntimeException.class, () -> service.create(null));
  }
}

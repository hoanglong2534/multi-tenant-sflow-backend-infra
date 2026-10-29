package com.doan.sflow.workflow.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

class WorkflowServiceValidationTest {
  @Test
  void createRejectsMissingRequestBeforePersistence() {
    WorkflowService service =
        new WorkflowService(mock(JdbcTemplate.class), List.of(), new ObjectMapper());

    assertThrows(RuntimeException.class, () -> service.create(null));
  }
}

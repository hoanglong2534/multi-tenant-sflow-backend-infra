package com.doan.sflow.ticket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

class TicketApplicationServiceFrontendStepsTest {
  @Test
  void frontendStepsHandlesNullAssignmentMetadata() {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    DataSource tenantPool = mock(DataSource.class);
    ObjectProvider<RagStorageClient> ragStorageClient = mock(ObjectProvider.class);
    when(ragStorageClient.getIfAvailable()).thenReturn(null);

    Map<String, Object> row = new HashMap<>();
    row.put("id", 1L);
    row.put("status", "PENDING");
    row.put("step_order", 1);
    row.put("step_name", "Approval");
    row.put("step_type", "APPROVAL");
    row.put("assigned_by_rule", null);
    row.put("created_from", null);
    when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(row));

    TicketApplicationService service =
        new TicketApplicationService(jdbc, tenantPool, new ObjectMapper(), ragStorageClient);

    Map<String, Object> step = service.frontendSteps(1).getFirst();

    assertNull(step.get("assignedByRule"));
    assertEquals("RULE", step.get("createdFrom"));
  }
}

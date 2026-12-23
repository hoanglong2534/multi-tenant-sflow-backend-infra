package com.doan.sflow.ticket.service;

import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.CodeSequenceRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import tools.jackson.databind.ObjectMapper;

class TicketApplicationServiceFrontendStepsTest {
  @Test
  void frontendStepsHandlesNullAssignmentMetadata() {

    CodeSequenceRepository codeSequences = mock(CodeSequenceRepository.class);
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
    var repository = mock(com.doan.sflow.ticket.repository.TicketContractRepository.class);
    when(repository.findTicketSteps(1L)).thenReturn(List.of(row));

    TicketContractServiceImpl service =
        new TicketContractServiceImpl(
            mock(TicketQueueAccess.class),
            mock(NotificationContractService.class),
            repository,
            mock(TicketQueueContractRepository.class),
            mock(WorkflowStepRepository.class),
            mock(UserRepository.class),
            mock(TenantAuditLogRepository.class),
            mock(TicketApprovalLogRepository.class),
            mock(TicketSubmissionHistoryRepository.class),
            codeSequences,
            mock(TicketCatalogContractService.class),
            new ObjectMapper(),
            ragStorageClient);

    Map<String, Object> step = service.frontendSteps(1).getFirst();

    assertNull(step.get("assignedByRule"));
    assertEquals("RULE", step.get("createdFrom"));
  }
}

package com.doan.sflow.workflow.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.doan.sflow.workflow.repository.ApproverRepository;
import com.doan.sflow.workflow.repository.DepartmentRepository;
import com.doan.sflow.workflow.repository.RoleRepository;
import com.doan.sflow.workflow.repository.TenantAuditLogRepository;
import com.doan.sflow.workflow.repository.WorkflowContractRepository;
import com.doan.sflow.workflow.repository.WorkflowRepository;
import com.doan.sflow.workflow.repository.WorkflowStepRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class WorkflowServiceValidationTest {
  @Test
  void createRejectsMissingRequestBeforePersistence() {
    WorkflowContractService service =
        new WorkflowContractServiceImpl(
            mock(WorkflowContractRepository.class),
            mock(WorkflowRepository.class),
            mock(WorkflowStepRepository.class),
            mock(ApproverRepository.class),
            mock(DepartmentRepository.class),
            mock(RoleRepository.class),
            mock(TenantAuditLogRepository.class),
            mock(ApproverOrchestrator.class),
            new ObjectMapper());

    assertThrows(RuntimeException.class, () -> service.create(null));
  }
}

package com.doan.sflow.form.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.doan.sflow.form.repository.FormCategoryRepository;
import com.doan.sflow.form.repository.FormFieldRepository;
import com.doan.sflow.form.repository.FormContractRepository;
import com.doan.sflow.form.repository.FormTemplateRepository;
import com.doan.sflow.form.repository.FormVersionRepository;
import com.doan.sflow.form.repository.TenantAuditLogRepository;
import com.doan.sflow.form.repository.TicketLookupRepository;
import com.doan.sflow.form.repository.UserLookupRepository;
import com.doan.sflow.form.repository.WorkflowLookupRepository;
import com.doan.sflow.form.repository.WorkflowStepRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class FormServiceValidationTest {
  @Test
  void createRejectsMissingRequestBeforePersistence() {
    FormContractService service =
        new FormContractServiceImpl(
            mock(FormCategoryRepository.class),
            mock(FormTemplateRepository.class),
            mock(FormFieldRepository.class),
            mock(FormVersionRepository.class),
            mock(WorkflowLookupRepository.class),
            mock(WorkflowStepRepository.class),
            mock(UserLookupRepository.class),
            mock(TicketLookupRepository.class),
            mock(TenantAuditLogRepository.class),
            mock(FormContractRepository.class),
            new ObjectMapper());

    assertThrows(RuntimeException.class, () -> service.create(null, 7L));
  }
}

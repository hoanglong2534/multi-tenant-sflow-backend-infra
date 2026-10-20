package com.doan.sflow.form.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

class FormServiceValidationTest {
  @Test
  void createRejectsMissingRequestBeforePersistence() {
    FormService service = new FormService(mock(JdbcTemplate.class), new ObjectMapper());

    assertThrows(RuntimeException.class, () -> service.create(null, 7L));
  }
}

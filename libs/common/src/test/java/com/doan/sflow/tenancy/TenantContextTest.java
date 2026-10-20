package com.doan.sflow.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TenantContextTest {

  @AfterEach
  void clearContext() {
    TenantContext.clear();
  }

  @Test
  void storesAndClearsTenantCodePerThread() {
    TenantContext.set("acme-01");

    assertEquals("acme-01", TenantContext.current());

    TenantContext.clear();

    assertNull(TenantContext.current());
  }

  @Test
  void rejectsUnsafeTenantCode() {
    assertThrows(IllegalArgumentException.class, () -> TenantContext.set("Acme/01"));
  }
}

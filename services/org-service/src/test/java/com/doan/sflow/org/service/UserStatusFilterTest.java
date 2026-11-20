package com.doan.sflow.org.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doan.sflow.exception.BusinessException;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserStatusFilterTest {

  @Test
  void inactiveIsAnAcceptedUserStatus() {
    assertEquals(
        List.of("ACTIVE", "INACTIVE"),
        OrganizationService.normalizeUserStatuses(List.of("ACTIVE", "INACTIVE")));
  }

  @Test
  void allStatusesShownByTheUiAreAccepted() {
    assertEquals(
        List.of("ACTIVE", "INACTIVE", "LOCKED"),
        OrganizationService.normalizeUserStatuses(List.of("ACTIVE", "INACTIVE", "LOCKED")));
  }

  @Test
  void emptyFilterDefaultsToActive() {
    assertEquals(List.of("ACTIVE"), OrganizationService.normalizeUserStatuses(null));
    assertEquals(List.of("ACTIVE"), OrganizationService.normalizeUserStatuses(List.of("  ")));
  }

  @Test
  void unknownStatusStillFailsWithMsg58() {
    BusinessException ex =
        assertThrows(
            BusinessException.class,
            () -> OrganizationService.normalizeUserStatuses(List.of("ACTIVE", "RESIGNED")));
    assertEquals("MSG-58", ex.getCode());
    assertTrue(ex.getMessage().contains("status không hợp lệ"));
  }
}

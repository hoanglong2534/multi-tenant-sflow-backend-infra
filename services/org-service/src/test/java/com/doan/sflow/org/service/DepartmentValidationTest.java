package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** BE-110: direct API calls must not be able to blank required department fields. */
class DepartmentValidationTest {

  @Test
  void qaPayloadReportsEveryInvalidField() {
    assertThatThrownBy(() -> OrganizationServiceImpl.validateDepartmentInput(null, null, null, null, false))
        .isInstanceOfSatisfying(
            BusinessException.class,
            ex -> {
              assertThat(ex.getCode()).isEqualTo("MSG-58");
              assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
              assertThat(ex.getFields())
                  .extracting("key")
                  .containsExactlyInAnyOrder("deptName", "deptCode", "levelId", "parentId");
            });
  }

  @Test
  void nameMustHaveBetweenThreeAndTwoHundredCharacters() {
    List<String> shortNameKeys =
        keysOf(() -> OrganizationServiceImpl.validateDepartmentInput("ab", "CODE", 101L, 100L, false));
    assertThat(shortNameKeys).containsExactly("deptName");

    String tooLong = "a".repeat(201);
    List<String> longNameKeys =
        keysOf(() -> OrganizationServiceImpl.validateDepartmentInput(tooLong, "CODE", 101L, 100L, false));
    assertThat(longNameKeys).containsExactly("deptName");
  }

  @Test
  void onlyRootMayHaveNoParent() {
    assertThatThrownBy(() -> OrganizationServiceImpl.validateDepartmentInput("Phòng A", "PA", 101L, null, false))
        .isInstanceOfSatisfying(
            BusinessException.class,
            ex -> assertThat(ex.getFields()).extracting("key").containsExactly("parentId"));

    OrganizationServiceImpl.DepartmentInput root =
        OrganizationServiceImpl.validateDepartmentInput("Công ty", "ROOT", 100L, null, true);
    assertThat(root.name()).isEqualTo("Công ty");
    assertThat(root.code()).isEqualTo("ROOT");
    assertThat(root.levelId()).isEqualTo(100L);
  }

  @Test
  void numericStringLevelIdIsAccepted() {
    OrganizationServiceImpl.DepartmentInput input =
        OrganizationServiceImpl.validateDepartmentInput("  Phòng A  ", " PA ", "101", 100L, false);
    assertThat(input.name()).isEqualTo("Phòng A");
    assertThat(input.code()).isEqualTo("PA");
    assertThat(input.levelId()).isEqualTo(101L);
  }

  private static List<String> keysOf(Runnable validation) {
    try {
      validation.run();
    } catch (BusinessException ex) {
      assertThat(ex.getCode()).isEqualTo("MSG-58");
      return ex.getFields().stream().map(field -> field.getKey()).toList();
    }
    throw new AssertionError("Expected BusinessException MSG-58");
  }
}

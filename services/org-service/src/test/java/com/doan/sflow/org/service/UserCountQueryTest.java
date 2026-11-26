package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.org.repository.OrgQueryText;
import org.junit.jupiter.api.Test;

/** BE-17 / BE-78: one user-count definition across lists, detail, usage and display counters. */
class UserCountQueryTest {

  @Test
  void onlyAnonymizedUsersAreExcluded() {
    assertThat(OrgQueryText.Q_24).contains("u.status<>'ANONYMIZED'");
    assertThat(OrgQueryText.Q_130)
        .contains("u.status<>'ANONYMIZED'")
        .doesNotContain("u.status='ACTIVE'");
    assertThat(OrgQueryText.Q_144)
        .contains("u.status<>'ANONYMIZED'")
        .doesNotContain("u.status='ACTIVE'");
  }
}

package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.repository.MasterQueryRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional("masterTransactionManager")
@Sql("/org-test-schema.sql")
class PlatformContractsIntegrationTest {
  private static final long ADMIN = 8249;
  private static final long TENANT = 8250;

  @Autowired private OrganizationService service;
  @Autowired private MasterQueryRepository master;

  @BeforeEach
  void seedMaster() {
    master.nativeUpdate("insert into system_admins(id,username,full_name,status) values (?,'qa-admin','QA','ACTIVE')", ADMIN);
    master.nativeUpdate("insert into service_packages(id,package_code,package_name,price,duration_months)"
        + " values (8251,'QA_CURRENT','Current',1000,12),(8252,'QA_UP','Upgrade',2000,12),"
        + "(8253,'QA_DOWN','Downgrade',500,12)");
    master.nativeUpdate("insert into tenants(id,code,display_name,status,package_id,effective_date,expire_date)"
        + " values (?,'qa-contract','QA Contract','ACTIVE',8251,?,?)",
        TENANT, LocalDate.now().minusDays(10), LocalDate.now().plusDays(9));
    addPeriod(8254, LocalDate.now().minusDays(10), LocalDate.now().plusDays(9), "ACTIVE");
  }

  private void addPeriod(long id, LocalDate start, LocalDate end, String status) {
    master.nativeUpdate("insert into tenant_subscriptions(id,tenant_id,package_id,start_date,end_date,price,status)"
        + " values (?,?,8251,?,?,1000,?)", id, TENANT, start, end, status);
  }

  @Test
  void inspectionNormalizesLegacyVersionAndKeepsFileAndTargetCountsSeparate() {
    String snapshot = """
        {"tenantCode":"qa-contract","schemaVersion":"V17","backedUpAt":"2026-12-17T12:00:00Z",
         "tables":{"users":[{"id":1}],"tickets":[{"id":2},{"id":3}]}}
        """;
    var file = new MockMultipartFile("file", "backup.json", "application/json",
        snapshot.getBytes(StandardCharsets.UTF_8));
    assertThat(service.inspectRestore(ADMIN, TENANT, file))
        .containsEntry("schemaVersion", "17")
        .containsEntry("fileSummary", Map.of("users", 1, "tickets", 2, "documents", 0))
        .containsEntry("currentSummary", Map.of("users", 0L, "tickets", 0L, "documents", 0L));
    assertThatThrownBy(() -> service.restoreUpload(ADMIN, TENANT, "invalid", "qa-contract", true))
        .isInstanceOf(BusinessException.class);
    assertThat(service.backups(ADMIN, TENANT, 0, 10).getData()).isEmpty();
  }
}

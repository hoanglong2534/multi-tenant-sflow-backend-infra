package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.master.repository.MasterQueryRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.util.ReflectionTestUtils;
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
  void upgradeUsesCurrentPeriodAndChangesPackageOnlyAfterPayment() {
    LocalDate today = LocalDate.now();
    LocalDate end = today.plusDays(9);
    addPeriod(8255, end.plusDays(1), end.plusYears(1), "PENDING");
    Map<String, Object> upgrade = service.createSubscription(ADMIN, TENANT,
        Map.of("kind", "CHANGE_PACKAGE", "packageId", 8252));
    long id = ((Number) upgrade.get("id")).longValue();
    assertThat(upgrade).containsEntry("status", "PENDING")
        .containsEntry("startDate", today.toString()).containsEntry("endDate", end.toString());
    assertThat(new BigDecimal(upgrade.get("price").toString())).isEqualByComparingTo("500");
    assertThat(service.tenantDetail(ADMIN, TENANT)).containsEntry("effective_package_id", 8251L);
    assertThatThrownBy(() -> service.createSubscription(ADMIN, TENANT,
        Map.of("kind", "CHANGE_PACKAGE", "packageId", 8252)))
        .isInstanceOfSatisfying(BusinessException.class, error -> {
          assertThat(error.getCode()).isEqualTo("MSG-66");
          assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        });

    master.nativeUpdate("insert into invoices(id,tenant_id,subscription_id,invoice_number,amount,status)"
        + " values(8256,?,?,'QA-8256',500,'PENDING')", TENANT, id);
    assertThat(service.markInvoicePaid(ADMIN, 8256L, "Đã đối soát"))
        .containsEntry("newExpireDate", end.toString());
    assertThat(service.tenantDetail(ADMIN, TENANT)).containsEntry("effective_package_id", 8252L);
    assertThat(master.nativeScalar("select status from tenant_subscriptions where id=8254", String.class))
        .isEqualTo("CANCELLED");
    assertThat(master.nativeScalar("select status from tenant_subscriptions where id=8255", String.class))
        .isEqualTo("PENDING");
  }

  @Test
  void downgradeAndRenewalUseConsecutiveInclusiveDatesAndIgnoreCancelledPeriods() {
    LocalDate end = LocalDate.now().plusDays(9);
    addPeriod(8255, end.plusDays(1), end.plusYears(1), "CANCELLED");
    Map<String, Object> downgrade = service.createSubscription(ADMIN, TENANT,
        Map.of("kind", "CHANGE_PACKAGE", "packageId", 8253));
    assertThat(downgrade).containsEntry("status", "PENDING")
        .containsEntry("startDate", end.plusDays(1).toString())
        .containsEntry("endDate", end.plusDays(1).plusMonths(12).minusDays(1).toString());
    assertThat(service.tenantDetail(ADMIN, TENANT)).containsEntry("effective_package_id", 8251L);
    Map<String, Object> renew = service.createSubscription(ADMIN, TENANT,
        Map.of("kind", "RENEW", "cycles", 2));
    assertThat(renew).containsEntry("startDate", LocalDate.parse(downgrade.get("endDate").toString()).plusDays(1).toString());
    assertThat(new BigDecimal(renew.get("price").toString())).isEqualByComparingTo("2000");
  }

  @Test
  void schedulerActivatesDueDowngradeAndExpiresTheEndedPeriod() {
    LocalDate today = LocalDate.now();
    master.nativeUpdate("update tenant_subscriptions set end_date=? where id=8254", today.minusDays(1));
    master.nativeUpdate("insert into tenant_subscriptions(id,tenant_id,package_id,start_date,end_date,price,status)"
        + " values (8255,?,8253,?,?,500,'PENDING')", TENANT, today, today.plusDays(20));
    service.activateDueSubscriptions();
    assertThat(master.nativeScalar("select package_id from tenants where id=8250", Long.class)).isEqualTo(8253L);
    assertThat(master.nativeScalar("select status from tenant_subscriptions where id=8254", String.class))
        .isEqualTo("EXPIRED");
    assertThat(master.nativeScalar("select status from tenant_subscriptions where id=8255", String.class))
        .isEqualTo("ACTIVE");
  }

  @Test
  void gatewaySettlesUpgradeOnceAndRetainsAnAlreadyPurchasedExpiry() {
    LocalDate prepaidEnd = LocalDate.now().plusYears(1);
    master.nativeUpdate("update tenants set expire_date=? where id=8250", prepaidEnd);
    Map<String, Object> upgrade = service.createSubscription(ADMIN, TENANT,
        Map.of("kind", "CHANGE_PACKAGE", "packageId", 8252));
    long id = ((Number) upgrade.get("id")).longValue();
    master.nativeUpdate("insert into invoices(id,tenant_id,subscription_id,invoice_number,amount,status)"
        + " values(8256,?,?,'QA-8256',500,'PROCESSING')", TENANT, id);
    master.nativeUpdate("insert into payment_transactions(id,invoice_id,txn_ref,amount,status)"
        + " values(8258,8256,'qa-ref',500,'INITIATED')");
    Object previousSecret = ReflectionTestUtils.getField(service, "vnpaySecret");
    ReflectionTestUtils.setField(service, "vnpaySecret", "qa-payment-signing");
    try {
      Map<String, String> callback = new HashMap<>(Map.of(
          "vnp_TxnRef", "qa-ref", "vnp_Amount", "50000", "vnp_ResponseCode", "00", "vnp_TransactionNo", "1"));
      callback.put("vnp_SecureHash", ReflectionTestUtils.invokeMethod(service, "signIpn", callback));
      assertThat(service.processPaymentIpn(callback)).containsEntry("RspCode", "00");
      assertThat(service.processPaymentIpn(callback)).containsEntry("RspCode", "02");
      assertThat(service.tenantDetail(ADMIN, TENANT)).containsEntry("effective_package_id", 8252L);
      assertThat(service.paymentReturn(callback)).containsEntry("newExpireDate", prepaidEnd.toString());
    } finally {
      ReflectionTestUtils.setField(service, "vnpaySecret", previousSecret);
    }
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

  @Test
  void onlyNewConsultationRequestsInWindowAppearInSystemAdminBell() {
    master.nativeUpdate("insert into contact_requests(id,company_name,status,created_at)"
        + " values(8257,'New organization','NEW',current_timestamp),"
        + "(8258,'Handled organization','CONTACTED',current_timestamp),"
        + "(8259,'Old organization','NEW',current_timestamp - interval '8' day)");
    assertThat(service.platformNotifications(ADMIN, 7))
        .filteredOn(alert -> "CONTACT_REQUEST_NEW".equals(alert.get("type")))
        .singleElement().satisfies(alert -> assertThat(alert)
            .containsEntry("title", "Đăng ký tư vấn mới: New organization")
            .containsEntry("link", "/contact-requests?requestId=8257"));
    assertThatThrownBy(() -> service.platformNotifications(99991, 7))
        .isInstanceOf(BusinessException.class);
  }
}

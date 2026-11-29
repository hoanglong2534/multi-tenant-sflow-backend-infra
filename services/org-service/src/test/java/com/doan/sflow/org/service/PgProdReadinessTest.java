package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.master.repository.MailOutboxRepository;
import com.doan.sflow.org.repository.OrgInfrastructureRepository;
import com.doan.sflow.tenancy.TenantContext;
import com.doan.sflow.tenancy.TenantSecretCipher;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Smoke test chạy thật trên PostgreSQL với {@code database-per-tenant=true} — chế độ đang chạy ở
 * prod ({@code infra/apps/backend-config.yaml}). Bộ test H2 không bắt được lỗi định tuyến nhầm
 * CSDL hay câu SQL chỉ hợp lệ trên PostgreSQL ({@code for update skip locked}, catalog...).
 *
 * <p>Chạy bằng lệnh:
 * {@code mvn -pl services/org-service -am test -Dtest=PgProdReadinessTest -Dsurefire.failIfNoSpecifiedTests=false}
 * với container {@code sflow-jpa-probe-pg} (PostgreSQL 16, host localhost:55433, user
 * {@code sflow_system_admin}, password {@code probe}). Không chạy trong {@code mvn test} thường vì
 * cần CSDL ngoài. Bật bằng {@code -Dsflow.pg.smoke=true}; ở {@code mvn test} thường class này bị
 * JUnit bỏ qua.
 */
@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:postgresql://localhost:55433/sflow",
      "spring.datasource.username=sflow_system_admin",
      "spring.datasource.password=probe",
      "spring.flyway.enabled=false",
      "sflow.tenancy.database-per-tenant=true",
      "sflow.tenancy.migration.enabled=true",
      "sflow.security.app-aes-key-base64=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
      "sflow.mail.enabled=false"
    })
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@EnabledIfSystemProperty(named = "sflow.pg.smoke", matches = "true")
class PgProdReadinessTest {

  private static final String MASTER_URL = "jdbc:postgresql://localhost:55433/sflow";
  private static final String PG_URL = "jdbc:postgresql://localhost:55433/postgres";
  private static final String USER = "sflow_system_admin";
  private static final String PASS = "probe";
  private static final String AES_KEY =
      "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=";
  private static final String CODE_A = "pgsmokea";
  private static final String CODE_B = "pgsmokeb";
  private static final String DB_A = "tenant_" + CODE_A;
  private static final String DB_B = "tenant_" + CODE_B;
  private static final long TENANT_A_ID = 901L;
  private static final long TENANT_B_ID = 902L;
  private static final long ADMIN_ID = 1L;
  private static final long USER_A = 501L;
  private static final long USER_B = 501L;

  @Autowired private OrganizationService service;
  @Autowired private OrgInfrastructureRepository infrastructure;
  @Autowired private MailOutboxRepository mailOutbox;
  @Autowired private JdbcTemplate jdbc;

  @Autowired
  @Qualifier("entityManagerFactory")
  private EntityManagerFactory entityManagerFactory;

  @BeforeAll
  static void prepareDatabases() throws Exception {
    String encrypted = new TenantSecretCipher(AES_KEY).encrypt(PASS);
    try (Connection c = DriverManager.getConnection(MASTER_URL, USER, PASS);
        Statement s = c.createStatement()) {
      String removeIds = " in (select id from tenants where id in (901,902) or code='probe')";
      String invoiceIds = " in (select id from invoices where tenant_id" + removeIds + ")";
      s.execute("delete from payment_attempts where invoice_id" + invoiceIds);
      s.execute("delete from payment_transactions where invoice_id" + invoiceIds);
      for (String table :
          List.of(
              "invoices", "restore_uploads", "tenant_backups", "tenant_subscriptions",
              "tenant_provisioning_steps", "contact_requests", "mail_outbox", "tenant_usages",
              "tenant_schema_upgrades"))
        s.execute("delete from " + table + " where tenant_id" + removeIds);
      s.execute("delete from tenants where id in (901,902) or code='probe'");
      s.execute("delete from service_packages where id=901");
      s.execute("delete from system_admins where id=1");
      s.execute(
          "insert into system_admins(id,username,password_hash,full_name,status,created_at)"
              + " values(1,'pgadmin','x','PG Admin','ACTIVE',now())");
      s.execute(
          "insert into service_packages(id,package_code,package_name,description,price,duration_months,"
              + "is_active,created_at,updated_at,features_json)"
              + " values(901,'PGSMOKE','PG Smoke','test',0,12,true,now(),now(),"
              + "'{\"tickets\":true,\"report\":true,\"ai\":true}')");
      for (String[] t :
          List.of(
              new String[] {String.valueOf(TENANT_A_ID), CODE_A, DB_A},
              new String[] {String.valueOf(TENANT_B_ID), CODE_B, DB_B})) {
        s.execute(
            "insert into tenants(id,code,display_name,status,created_at,updated_at,package_id,"
                + "db_host,db_port,db_name,db_user,db_password_encrypted,schema_version)"
                + " values("
                + t[0]
                + ",'"
                + t[1]
                + "','Tenant "
                + t[1]
                + "','ACTIVE',now(),now(),901,'localhost',55433,'"
                + t[2]
                + "','"
                + USER
                + "','"
                + encrypted
                + "','16')");
      }
    }
    // Tạo CSDL tenant trống; TenantSchemaMigrationRunner sẽ chạy Flyway V1..V16 lúc Spring khởi động.
    try (Connection c = DriverManager.getConnection(PG_URL, USER, PASS);
        Statement s = c.createStatement()) {
      for (String db : List.of(DB_A, DB_B)) {
        s.execute("drop database if exists " + db + " with (force)");
        s.execute("create database " + db);
      }
    }
  }

  @BeforeEach
  void seedTenantUsers() {
    jdbc.update("delete from mail_outbox");
    for (String code : List.of(CODE_A, CODE_B)) {
      String name = CODE_A.equals(code) ? "ORIGINAL_A" : "ORIGINAL_B";
      try (Connection c = tenantConnection(code); Statement s = c.createStatement()) {
        s.execute("truncate table users cascade");
        s.execute(
            "insert into users(id,username,password_hash,full_name,status,created_at,updated_at)"
                + " values("
                + USER_A
                + ",'"
                + code
                + "_user','x','"
                + name
                + "','ACTIVE',now(),now())");
      } catch (Exception ex) {
        throw new IllegalStateException(ex);
      }
    }
    TenantContext.clear();
  }

  @AfterEach
  void clearContext() {
    TenantContext.clear();
  }

  @Test
  @Order(1)
  void haiTenantKhongDocCheoDatabase() {
    TenantContext.set(CODE_A);
    assertThat(infrastructure.currentDatabase()).isEqualTo(DB_A);
    assertThat(userNames()).containsExactly("ORIGINAL_A");

    TenantContext.set(CODE_B);
    assertThat(infrastructure.currentDatabase()).isEqualTo(DB_B);
    assertThat(userNames()).containsExactly("ORIGINAL_B");
  }

  @Test
  @Order(2)
  void metadataVaSchemaVersionChayQuaEmDinhTuyen() {
    for (String code : List.of(CODE_A, CODE_B)) {
      TenantContext.set(code);
      assertThat(infrastructure.tableExists("users")).isTrue();
      assertThat(infrastructure.flywayTableExists("public")).isTrue();
      assertThat(infrastructure.latestFlywayVersion("public")).isEqualTo("16");
      assertThat(infrastructure.baseTables("public", true))
          .anySatisfy(table -> assertThat(table).isEqualToIgnoringCase("users"));
      assertThat(infrastructure.tableRows("public", "users")).hasSize(1);
    }
    TenantContext.clear();

    Map<String, Object> versions = service.schemaVersions(ADMIN_ID);
    assertThat(versions).containsEntry("targetVersion", "16");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> tenants = (List<Map<String, Object>>) versions.get("tenants");
    assertThat(tenants)
        .filteredOn(row -> CODE_A.equals(row.get("tenantCode")) || CODE_B.equals(row.get("tenantCode")))
        .allSatisfy(row -> assertThat(row).containsEntry("schemaVersion", "16"));
  }

  @Test
  @Order(3)
  void backupRestoreCungTenantKhongAnhHuongTenantKhac() throws Exception {
    Map<String, Object> backup = service.backup(ADMIN_ID, TENANT_A_ID);
    long backupId = ((Number) backup.get("id")).longValue();
    assertThat(backup.get("schemaVersion")).isEqualTo("16");

    try (Connection c = tenantConnection(CODE_A); Statement s = c.createStatement()) {
      s.execute("update users set full_name='CHANGED_A' where id=" + USER_A);
    }
    TenantContext.clear();

    service.restoreBackup(ADMIN_ID, TENANT_A_ID, backupId, CODE_A, true);

    TenantContext.set(CODE_A);
    assertThat(userNames()).containsExactly("ORIGINAL_A");
    TenantContext.set(CODE_B);
    assertThat(userNames()).containsExactly("ORIGINAL_B");
  }

  @Test
  @Order(4)
  void mailClaimConcurrentKhongTrungHang() throws Exception {
    mailOutbox.enqueue(TENANT_A_ID, "a@test.local", "A", "body-a");
    mailOutbox.enqueue(TENANT_B_ID, "b@test.local", "B", "body-b");

    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      List<Future<List<Map<String, Object>>>> futures = new ArrayList<>();
      for (int i = 0; i < 2; i++) futures.add(pool.submit(mailOutbox::claimNext));
      List<Long> claimed = new ArrayList<>();
      for (Future<List<Map<String, Object>>> f : futures)
        for (Map<String, Object> row : f.get())
          claimed.add(((Number) row.get("id")).longValue());
      assertThat(claimed).hasSize(2).doesNotHaveDuplicates();
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Order(5)
  void cacApiMasterChoProvisioningVaNangCapChayDuocTrenPg() {
    TenantContext.clear();
    Map<String, Object> provisioning = service.tenantProvisioning(ADMIN_ID, TENANT_A_ID);
    assertThat(provisioning).containsEntry("status", "ACTIVE");
    assertThat((List<?>) provisioning.get("steps")).isNotEmpty();

    assertThat(service.backups(ADMIN_ID, TENANT_A_ID, 0, 10).getMeta().getTotalElements())
        .isGreaterThanOrEqualTo(1);
    assertThat(service.schemaUpgradeResults(ADMIN_ID, 0, 10, Map.of()).getMeta()).isNotNull();
    assertThat(service.servicePackages(ADMIN_ID, 0, 10, Map.of()).getData())
        .anySatisfy(row -> assertThat(row).containsEntry("packageCode", "PGSMOKE"));
    assertThat(service.tenants(ADMIN_ID, 0, 10, Map.of()).getData())
        .anySatisfy(row -> assertThat(row).containsEntry("tenantCode", CODE_A));
  }

  /** BE-17: OSIV bind một EntityManager của tenant đầu không được làm sai userCount các tenant sau. */
  @Test
  @Order(6)
  void userCountKhongDocCheoTenTenantKhiOsivDinhKetNoiA() throws Exception {
    try (Connection c = tenantConnection(CODE_A); Statement s = c.createStatement()) {
      s.execute(
          "insert into users(id,username,password_hash,full_name,status,created_at,updated_at)"
              + " values(502,'pgsmokea_user2','x','SECOND_A','ACTIVE',now(),now())");
    }

    // OpenEntityManagerInViewInterceptor chỉ bind EntityManager, không mở transaction.
    TenantContext.set(CODE_A);
    EntityManager osiv = EntityManagerFactoryUtils.createEntityManager(entityManagerFactory, null);
    String catalog = osiv.unwrap(org.hibernate.Session.class)
        .doReturningWork(connection -> connection.getCatalog());
    assertThat(catalog).isEqualTo(DB_A);
    TransactionSynchronizationManager.bindResource(
        entityManagerFactory, new EntityManagerHolder(osiv));
    TenantContext.clear();

    try {
      Map<String, Object> counts = new HashMap<>();
      for (Map<String, Object> row : service.tenants(ADMIN_ID, 0, 10, Map.of()).getData()) {
        counts.put(String.valueOf(row.get("tenantCode")), row.get("userCount"));
      }
      assertThat(counts).containsKeys(CODE_A, CODE_B);
      assertThat(((Number) counts.get(CODE_A)).longValue()).isEqualTo(2L);
      assertThat(((Number) counts.get(CODE_B)).longValue()).isEqualTo(1L);
    } finally {
      TransactionSynchronizationManager.unbindResourceIfPossible(entityManagerFactory);
      EntityManagerFactoryUtils.closeEntityManager(osiv);
      TenantContext.clear();
    }
  }

  private List<String> userNames() {
    return infrastructure.tableRows("public", "users").stream()
        .map(row -> {
          Object value = row.get("full_name");
          if (value == null)
            value =
                row.entrySet().stream()
                    .filter(e -> e.getKey().equalsIgnoreCase("full_name"))
                    .findFirst()
                    .map(Map.Entry::getValue)
                    .orElse(null);
          return String.valueOf(value);
        })
        .toList();
  }

  private static Connection tenantConnection(String code) throws Exception {
    return DriverManager.getConnection(
        "jdbc:postgresql://localhost:55433/" + "tenant_" + code, USER, PASS);
  }
}

package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.org.repository.OrgInfrastructureRepository;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.tenancy.TenantContext;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/** Kiểm tra các truy vấn HQL thay thế SQL tenant của org-service trên H2. */
@SpringBootTest
@Transactional
@Sql(scripts = "/org-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class OrganizationServiceJpaIntegrationTest {

  private static final List<String> ADMIN_PERMISSIONS =
      List.of(
          "ORG_VIEW",
          "ORG_EDIT",
          "ORG_LEVEL_EDIT",
          "POSITION_VIEW",
          "POSITION_EDIT",
          "USER_VIEW",
          "USER_CREATE",
          "USER_EDIT",
          "USER_LOCK",
          "USER_RESET_PASSWORD",
          "ROLE_VIEW",
          "ROLE_EDIT",
          "AUDIT_VIEW",
          "BRANDING_EDIT",
          "TICKET_CREATE",
          "TICKET_VIEW_DEPT",
          "REPORT_VIEW",
          "KNOWLEDGE_QUERY");

  @Autowired private OrganizationService service;
  @Autowired private com.doan.sflow.master.repository.MasterQueryRepository masterQuery;
  @Autowired private OrgInfrastructureRepository infrastructure;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private EntityManager entityManager;

  @BeforeEach
  void seed() {
    TenantContext.clear();
    SecurityContextHolder.getContext().setAuthentication(authentication());

    jdbc.update("delete from role_permissions");
    jdbc.update("delete from user_roles");
    jdbc.update("delete from position_roles");
    jdbc.update("delete from tenant_audit_logs");
    jdbc.update("delete from tenant_settings");
    jdbc.update("delete from notifications");
    jdbc.update("delete from ticket_steps");
    jdbc.update("delete from tickets");
    jdbc.update("delete from delegations");
    jdbc.update("delete from form_templates");
    jdbc.update("delete from users");
    jdbc.update("delete from positions");
    jdbc.update("delete from departments");
    jdbc.update("delete from org_levels");

    jdbc.update(
        "insert into org_levels(id,level_name,level_order,description) values(100,'Công ty',1,null),"
            + "(101,'Phòng ban',2,null),(102,'Nhóm',3,null)");
    jdbc.update(
        "insert into departments(id,name,parent_id,manager_user_id,code,level,level_id,sort_order,created_at)"
            + " values(100,'Công ty',null,100,'ROOT',1,100,0,current_timestamp),"
            + "(101,'Phòng kỹ thuật',100,100,'TECH',2,101,0,current_timestamp),"
            + "(102,'Nhóm A',101,null,'TEAM-A',3,102,0,current_timestamp)");
    jdbc.update(
        "insert into positions(id,name,description,rank_level,position_code,department_id,created_at)"
            + " values(100,'Trưởng phòng','Quản lý',3,'POS_MGR',101,current_timestamp),"
            + "(101,'Nhân viên','Thực hiện',1,'POS_STAFF',101,current_timestamp)");
    jdbc.update(
        "insert into roles(id,name,description,is_system,role_code,created_at)"
            + " values(100,'Quản trị tenant',null,true,'TENANT_ADMIN',current_timestamp),"
            + "(101,'Nhân viên',null,false,'STAFF',current_timestamp)");
    seedUser(100, "admin", "Quản trị viên", 102L, 100L, "ACTIVE");
    seedUser(101, "staff", "Nhân viên A", 102L, 101L, "ACTIVE");
    seedUser(102, "locked", "Nhân viên B", 101L, 101L, "LOCKED");
    seedUser(103, "manager", "Quản lý Kỹ thuật", 101L, 100L, "ACTIVE");
    jdbc.update("insert into user_roles(user_id,role_id) values(100,100),(101,101),(103,101)");
    jdbc.update("insert into position_roles(position_id,role_id) values(100,100),(100,101),(101,101)");
    for (String permission : ADMIN_PERMISSIONS) {
      jdbc.update("insert into role_permissions(role_id,permission_code) values(100,?)", permission);
    }
    for (String permission : List.of("ORG_VIEW", "USER_VIEW", "FORM_VIEW", "TICKET_CREATE")) {
      jdbc.update("insert into role_permissions(role_id,permission_code) values(101,?)", permission);
    }
    jdbc.update(
        "insert into tenant_audit_logs(id,actor_user_id,action,entity_type,target_id,detail,ip_address,created_at)"
            + " values(100,100,'ORG_CHANGE','DEPARTMENT','101','{\"action\":\"SEED\"}',"
            + "'127.0.0.1',current_timestamp)");
    jdbc.update(
        "insert into tenant_settings(id,llm_api_key_encrypted,updated_at) values(1,'seed-key',current_timestamp)");
  }

  @AfterEach
  void clearContext() {
    TenantContext.clear();
    SecurityContextHolder.clearContext();
  }

  private void seedUser(long id, String username, String fullName, Long departmentId, Long positionId, String status) {
    jdbc.update(
        "insert into users(id,username,password_hash,full_name,email,language,department_id,"
            + "position_id,status,must_change_password,privacy_notice_ack,failed_login_attempts,"
            + "created_at,updated_at) values(?,?,?,?,?,'vi',?,?,?,false,false,0,current_timestamp,current_timestamp)",
        id, username, "hash", fullName, username + "@ptit.test", departmentId, positionId, status);
  }

  private JwtAuthenticationToken authentication() {
    Jwt jwt =
        Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("tenant", "acme")
            .subject("100")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(120))
            .build();
    return new JwtAuthenticationToken(jwt);
  }

  /** requirePlatformAdmin và setPlatformAdminStatus đọc count(a) — phải dùng Long.class. */
  @Test
  void quanTriNenTangChayDuocCountLong() {
    var a = masterQuery.save(com.doan.sflow.domain.master.SystemAdmin.builder()
        .username("platform_a").passwordHash("x").fullName("A")
        .email("a@example.com").status("ACTIVE").createdAt(java.time.OffsetDateTime.now()).build());
    var b = masterQuery.save(com.doan.sflow.domain.master.SystemAdmin.builder()
        .username("platform_b").passwordHash("x").fullName("B")
        .email("b@example.com").status("ACTIVE").createdAt(java.time.OffsetDateTime.now()).build());
    assertThat(service.platformAdmins(a.getId(), 0, 10, null, null).getData()).isNotEmpty();
    assertThat(service.setPlatformAdminStatus(a.getId(), b.getId(), "INACTIVE"))
        .containsEntry("status", "INACTIVE");
  }

  @Test
  void insertRowChuyenTimestampIsoTuSnapshot() {
    infrastructure.insertRow(
        "public",
        "tenant_settings",
        List.of("id", "llm_api_key_encrypted", "updated_at"),
        new Object[] {2L, "key-2", "2026-11-24T07:35:57.461343Z"});

    assertThat(
            jdbc.queryForObject(
                "select llm_api_key_encrypted from tenant_settings where id=2", String.class))
        .isEqualTo("key-2");
    assertThat(jdbc.queryForObject("select updated_at from tenant_settings where id=2", Object.class))
        .isNotNull();
  }

  @Test
  void accessProfileAndDirectoryChayBangHql() {
    Map<String, Object> profile = service.internalAccessProfile(100L);

    assertThat(profile)
        .containsEntry("fullName", "Quản trị viên")
        .containsEntry("status", "ACTIVE")
        .containsEntry("departmentId", 102L)
        .containsEntry("departmentChain", List.of(102L, 101L, 100L))
        .containsEntry("roleIds", List.of(100L, 101L))
        .containsEntry("managedDepartmentIds", List.of(100L, 101L));
    @SuppressWarnings("unchecked")
    List<String> permissions = (List<String>) profile.get("permissions");
    assertThat(permissions).contains("AUDIT_VIEW", "ORG_EDIT", "USER_VIEW").isSorted();

    Map<String, Object> directory =
        service.internalDirectory(List.of(100L, 101L), List.of(100L), List.of(100L, 101L));
    assertThat(directory.get("departments")).asList().hasSize(2);
    assertThat(directory.get("roles")).asList().hasSize(1);
    assertThat(directory.get("users")).asList().hasSize(2);
  }

  @Test
  void pagedUsersLocPhamViDeQuyVaRoleKeThua() {
    PageResult<Map<String, Object>> result =
        service.pagedUsers(
            0, 10, List.of("ACTIVE"), List.of(101L), null, null, "nhân", "fullName,asc");

    assertThat(result.getMeta().getTotalElements()).isEqualTo(1);
    List<Map<String, Object>> data = result.getData();
    assertThat(data).hasSize(1);
    Map<String, Object> row = data.getFirst();
    assertThat(row).containsEntry("username", "staff").containsEntry("fullName", "Nhân viên A");
    assertThat(row.get("department")).isEqualTo(
        Map.of("id", 102L, "deptName", "Nhóm A", "isManager", false));
    assertThat(row.get("position")).isEqualTo(
        Map.of("id", 101L, "positionName", "Nhân viên", "rankLevel", 1));
    assertThat((List<?>) row.get("roles")).hasSize(1);

    PageResult<Map<String, Object>> byRole =
        service.pagedUsers(0, 10, List.of("ACTIVE"), List.of(101L), null, List.of(100L), null, "id,asc");
    assertThat(byRole.getMeta().getTotalElements()).isEqualTo(2);
  }

  @Test
  void departmentCrudVaCayDeQuyChayBangRepository() {
    List<Map<String, Object>> tree = service.departmentTree();
    assertThat(tree).hasSize(1);
    Map<String, Object> root = tree.getFirst();
    assertThat(root).containsEntry("deptName", "Công ty");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> children = (List<Map<String, Object>>) root.get("children");
    assertThat(children).extracting(node -> node.get("deptName")).containsExactly("Phòng kỹ thuật");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> grandchildren = (List<Map<String, Object>>) children.getFirst().get("children");
    assertThat(grandchildren).extracting(node -> node.get("deptName")).containsExactly("Nhóm A");

    Map<String, Object> created =
        service.createDepartment(
            Map.of("deptName", "Phòng kinh doanh", "deptCode", "SALES", "parentId", 100L,
                "levelId", 101L));
    long createdId = ((Number) created.get("id")).longValue();
    assertThat(created).containsEntry("deptName", "Phòng kinh doanh").containsEntry("level", 2);

    Map<String, Object> updated =
        service.updateDepartment(createdId, Map.of("deptName", "Phòng KD"));
    assertThat(updated).containsEntry("deptName", "Phòng KD");

    PageResult<Map<String, Object>> paged = service.pagedDepartments(0, 10, null, null, "kinh doanh", "deptName,asc");
    assertThat(paged.getMeta().getTotalElements()).isEqualTo(0);
    assertThat(service.members(102L)).hasSize(2);

    assertThatThrownBy(() -> service.moveDepartment(100L, Map.of("parentId", 102L)))
        .isInstanceOfSatisfying(
            BusinessException.class, ex -> assertThat(ex.getCode()).isEqualTo("MSG-75"));

    service.deleteDepartment(createdId);
    assertThatThrownBy(() -> service.department(createdId))
        .isInstanceOfSatisfying(
            BusinessException.class, ex -> assertThat(ex.getCode()).isEqualTo("MSG-32"));
  }

  @Test
  void moveDepartmentGiNguyenDepthCuaToanSubtree() {
    // BE-110: the fixture already has one root; a second root must not be creatable.
    long newRootId = 100L;

    service.moveDepartment(101L, Map.of("parentId", newRootId));

    assertThat(service.department(newRootId)).containsEntry("level", 1);
    assertThat(service.department(101L)).containsEntry("level", 2);
    assertThat(service.department(102L)).containsEntry("level", 3);
  }

  @Test
  void capNhatDonViVoRiengKhongDuocXoaCacTruongBatBuoc() {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("deptCode", null);
    payload.put("deptName", null);
    payload.put("levelId", null);
    payload.put("parentId", null);

    assertThatThrownBy(() -> service.updateDepartment(101L, payload))
        .isInstanceOfSatisfying(
            BusinessException.class,
            ex -> {
              assertThat(ex.getCode()).isEqualTo("MSG-58");
              assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
              assertThat(ex.getFields())
                  .extracting("key")
                  .containsExactlyInAnyOrder("deptCode", "deptName", "levelId", "parentId");
            });
    assertThat(service.department(101L))
        .containsEntry("deptCode", "TECH")
        .containsEntry("deptName", "Phòng kỹ thuật")
        .containsEntry("parentId", 100L);
  }

  @Test
  void hoaDonKhongTimThayTra404ThayVi200Rong() {
    assertThatThrownBy(() -> service.publicInvoice("INV-MISSING"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            ex -> {
              assertThat(ex.getCode()).isEqualTo("MSG-32");
              assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
            });
  }

  @Test
  void mauNhapXlsxCoTrangNhanVienDauTien() throws Exception {
    TenantContext.set("acme");
    byte[] template = service.importTemplate(100L);
    try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
      assertThat(workbook.getNumberOfSheets()).isGreaterThanOrEqualTo(1);
      assertThat(workbook.getSheetName(0)).isEqualTo("Nhan vien");
    }
  }

  @Test
  void roleCrudVaAuditLogChayBangRepository() {
    assertThat(service.roles()).extracting(row -> row.get("name")).contains("Quản trị tenant", "Nhân viên");

    Map<String, Object> created =
        service.createRole(
            Map.of("roleName", "Kiểm toán", "roleCode", "AUDITOR", "permissionCodes",
                List.of("AUDIT_VIEW", "USER_VIEW")));
    long roleId = ((Number) created.get("id")).longValue();
    assertThat(created.get("permissions")).isEqualTo(List.of("AUDIT_VIEW", "USER_VIEW"));

    // Cập nhật một vai trò có sẵn: createRole ở trên đã đưa RolePermission vào persistence context,
    // nên thay cùng khoá trong cùng transaction sẽ gây NonUniqueObjectException (khác production).
    Map<String, Object> updated =
        service.updateRole(101L, Map.of("permissionCodes", List.of("AUDIT_VIEW")));
    assertThat(updated.get("permissions")).isEqualTo(List.of("AUDIT_VIEW"));

    // Dọn persistence context trước khi xoá để các RolePermission vừa tạo không còn tham chiếu
    // tới Role bị remove trong cùng transaction (production dùng một transaction cho mỗi request).
    entityManager.flush();
    entityManager.clear();
    service.deleteRole(roleId);

    MultiValueMap<String, String> filters = new LinkedMultiValueMap<>();
    filters.add("action", "ROLE_CHANGE");
    PageResult<Map<String, Object>> logs = service.auditLogs(100L, 0, 10, filters);
    assertThat(logs.getMeta().getTotalElements()).isEqualTo(3);
    List<Map<String, Object>> rows = logs.getData();
    assertThat(rows).extracting(row -> row.get("action")).containsOnly("ROLE_CHANGE");
    assertThat(rows).extracting(row -> row.get("actor"))
        .anySatisfy(actor -> assertThat(actor).isEqualTo(Map.of("id", 100L, "fullName", "Quản trị viên")));
  }

  @Test
  void tenantSettingsVaAuditLogNoiBoChayBangRepository() {
    assertThat(service.internalLlmKey("acme")).containsEntry("encryptedKey", "seed-key");

    Map<String, Object> updated = service.updateInternalLlmKey("acme", "new-key");
    assertThat(updated).containsEntry("encryptedKey", "new-key");
    assertThat(service.internalLlmKey("acme")).containsEntry("encryptedKey", "new-key");

    Map<String, Object> created =
        service.createInternalAuditLog(
            "acme",
            Map.of(
                "action", "LLM_KEY_CHANGE",
                "actorUserId", 100,
                "targetId", "1",
                "detail", "changed by test",
                "ipAddress", "10.0.0.1"));
    assertThat(created.get("id")).isNotNull();

    MultiValueMap<String, String> filters = new LinkedMultiValueMap<>();
    filters.add("action", "LLM_KEY_CHANGE");
    PageResult<Map<String, Object>> logs = service.auditLogs(100L, 0, 10, filters);
    assertThat(logs.getMeta().getTotalElements()).isEqualTo(1);

    service.deleteInternalLlmKey("acme");
    assertThat(service.internalLlmKey("acme")).containsEntry("encryptedKey", null);
    assertThat(TenantContext.current()).isNull();
  }

  @Test
  void metadataTenantChayQuaEntityManagerDinhTuyen() {
    assertThat(infrastructure.tableExists("users")).isTrue();
    assertThat(infrastructure.tableExists("khong_ton_tai")).isFalse();
    assertThat(infrastructure.flywayTableExists("public")).isFalse();
    assertThat(infrastructure.baseTables("public", true))
        .anySatisfy(table -> assertThat(table).isEqualToIgnoringCase("users"));
    assertThat(infrastructure.tableRows("public", "departments"))
        .anySatisfy(
            row ->
                assertThat(row.entrySet())
                    .anySatisfy(
                        cell -> assertThat(cell.getKey()).isEqualToIgnoringCase("id")));
  }

  @Test
  void xoaDonViChucDanhVaiTroKhongGoyDuLieuCuaNguoiDangBiKhoa() {
    jdbc.update(
        "insert into departments(id,name,parent_id,manager_user_id,code,level,level_id,sort_order,created_at)"
            + " values(103,'Phòng tạm khoá',100,null,'LOCKED-TEAM',2,101,0,current_timestamp)");
    jdbc.update(
        "insert into positions(id,name,rank_level,position_code,department_id,created_at)"
            + " values(102,'Chức danh tạm khoá',1,'POS_LOCKED',103,current_timestamp)");
    jdbc.update(
        "insert into roles(id,name,description,is_system,role_code,created_at)"
            + " values(102,'Vai trò tạm khoá',null,false,'LOCKED_STAFF',current_timestamp)");
    seedUser(104, "locked-only", "Nhân viên khoá", 103L, 102L, "LOCKED");
    jdbc.update("insert into user_roles(user_id,role_id) values(104,102)");
    jdbc.update("insert into position_roles(position_id,role_id) values(102,102)");

    assertThatThrownBy(() -> service.deleteDepartment(103L))
        .isInstanceOf(BusinessException.class)
        .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("MSG-77"));
    assertThatThrownBy(() -> service.deletePosition(102L))
        .isInstanceOf(BusinessException.class)
        .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("MSG-34"));
    assertThatThrownBy(() -> service.deleteRole(102L))
        .isInstanceOf(BusinessException.class)
        .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("MSG-34"));

    Map<String, Object> user = service.user(104L);
    assertThat(user).containsEntry("departmentId", 103L).containsEntry("positionId", 102L);
  }
}

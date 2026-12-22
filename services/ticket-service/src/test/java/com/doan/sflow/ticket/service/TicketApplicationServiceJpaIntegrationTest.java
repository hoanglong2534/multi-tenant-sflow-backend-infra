package com.doan.sflow.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.ticket.repository.TicketReportContractRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.jdbc.Sql;
import tools.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra các truy vấn HQL thay thế SQL tenant của ticket-service. */
@SpringBootTest
@Transactional
@Sql(scripts = "/ticket-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(statements = "delete from code_sequences", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class TicketApplicationServiceJpaIntegrationTest {

  @Autowired private TicketAttachmentContractService attachments;
  @Autowired private TicketQueueContractService queueService;
  @Autowired private TicketCatalogContractService catalog;
  @Autowired private TicketContractService tickets;
  @Autowired private TicketSearchContractService search;
  @Autowired private NotificationContractService notifications;
  @Autowired private DelegationContractService delegations;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void seed() {
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(7,'submitter','Người gửi',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(8,'approver','Người duyệt',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(9,'delegate','Người nhận uỷ quyền',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into roles(id,name,role_code,is_system,created_at) values(1,'Xử lý đơn','APPROVER',false,current_timestamp)");
    jdbc.update("insert into user_roles(user_id,role_id) values(7,1)");
    jdbc.update("insert into user_roles(user_id,role_id) values(8,1)");
    jdbc.update("insert into user_roles(user_id,role_id) values(9,1)");
    for (String permission :
        List.of(
            "TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_VIEW_ALL", "TICKET_VIEW_DEPT",
            "TICKET_APPROVE", "TICKET_PROCESS", "TICKET_FORWARD", "DELEGATION_MANAGE")) {
      jdbc.update("insert into role_permissions(role_id,permission_code) values(1,?)", permission);
    }
    jdbc.update(
        "insert into positions(id,name,rank_level,position_code,created_at,department_id)"
            + " values(1,'Nhân viên',2,'POS_TEST',current_timestamp,1)");
    jdbc.update(
        "insert into departments(id,name,manager_user_id,level,created_at)"
            + " values(1,'Phòng thử',8,1,current_timestamp)");
    jdbc.update(
        "insert into workflows(id,name,workflow_code,status,created_by,form_id,created_at,updated_at)"
            + " values(1,'Quy trình thử','WF_TEST','PUBLISHED',7,10,current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into form_templates(id,form_code,name,status,current_version,version,form_type,created_by,"
            + "workflow_id,created_at,updated_at) values(10,'FORM_TEST','Mẫu thử','PUBLISHED',1,1,'APPROVAL',7,1,"
            + "current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into form_versions(form_id,version_number,fields_snapshot,published_at,published_by)"
            + " values(10,1,'[]',current_timestamp,7)");
    jdbc.update(
        "insert into form_fields(id,form_id,field_key,field_type,label,required,sort_order,validation_rules,options)"
            + " values(1,10,'title','TEXT','Tiêu đề',true,1,'{\"maxLength\":50}','[]')");
    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_type,assignment_type,assignment_value,step_order,"
            + "can_delegate,created_at,approver_type,assignment_strategy)"
            + " values(100,1,'Bước một','APPROVAL','USER','{\"userId\":8}',1,true,current_timestamp,"
            + "'SPECIFIC_USER','ROUND_ROBIN')");
  }

  @Autowired private TicketReportContractRepository reportsRepository;

  /** HQL cảnh báo cấu hình dashboard phải join đúng root (TicketStep left join WorkflowStep). */
  @Test
  void dashboardConfigWarningsChayDuocHql() {
    assertThat(reportsRepository.findConfigurationWarnings(7L)).isNotNull();
    assertThat(reportsRepository.findUnassignedSteps()).isNotNull();
  }

  /** Báo cáo phải chạy được HQL join phòng ban theo đường dẫn entity (u.department.id). */
  @Test
  void reportRowsChayDuocHql() {
    assertThat(reportsRepository.findReportRows(true, java.util.Set.of(), true, List.of(),
        null, null, true, List.of(), true, List.of())).isNotNull();
  }

  /** Form không tồn tại phải trả MSG-32/404, không phải 200 object rỗng làm RAG lỗi parse. */
  @Test
  void formCatalogKhongTimThayTra404() {
    assertThatThrownBy(() -> catalog.formCatalogDetail(99999L, 7L))
        .isInstanceOf(com.doan.sflow.exception.BusinessException.class)
        .satisfies(error -> {
          com.doan.sflow.exception.BusinessException business =
              (com.doan.sflow.exception.BusinessException) error;
          assertThat(business.getCode()).isEqualTo("MSG-32");
          assertThat(business.getStatus()).isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
        });
  }

  /** Yêu cầu hiệu chỉnh đọc submissionRound (Integer) — trước đây ép Long gây 500. */
  @Test
  void requestRevisionKhongLoiKieuScalar() {
    Map<String, Object> created =
        tickets.create(7, Map.of("formId", 10, "values", Map.of("title", "Đơn thử")));
    long id = ((Number) created.get("id")).longValue();
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn thử")));
    assertThat(tickets.action(id, 8, "REVISION_REQUESTED", "Xin bổ sung"))
        .containsEntry("status", "REVISION_REQUESTED");
  }

  @Test
  void ticketSearchKeepsOwnerScopeAndPaginationMetadata() {
    for (long submitter : List.of(7L, 8L, 7L, 7L)) {
      tickets.create(submitter, Map.of("formId", 10, "values", Map.of("title", "Phân trang")));
    }
    var first = search.mine(7, 0, 2, "DRAFT", null, "id,asc", Map.of());
    var second = search.mine(7, 1, 2, "DRAFT", null, "id,asc", Map.of());

    assertThat(first.getData()).hasSize(2);
    assertThat(second.getData()).hasSize(1);
    assertThat(second.getMeta().getPage()).isEqualTo(1);
    assertThat(second.getMeta().getSize()).isEqualTo(2);
    assertThat(second.getMeta().getTotalElements()).isEqualTo(3);
    assertThat(second.getMeta().getTotalPages()).isEqualTo(2);
    assertThat(second.getMeta().getSort()).isEqualTo("id,asc");
    assertThat(ids(first)).doesNotContainAnyElementsOf(ids(second));
    assertThat(search.mine(8, 0, 2, "DRAFT", null, "id,asc", Map.of()).getMeta().getTotalElements())
        .isEqualTo(1);
  }

  @Test
  void readingOtherUsersNotificationDoesNotMarkItRead() {
    long id = ((Number) tickets.create(7, Map.of("formId", 10)).get("id")).longValue();
    notifications.notifyUser(8, "TICKET_ASSIGNED", "Đã giao việc", id);
    var page = notifications.notifications(8, 0, 10, List.of("TICKET_ASSIGNED"), false);
    long notificationId = ((Number) page.getData().getFirst().get("id")).longValue();

    assertThatThrownBy(() -> notifications.markNotificationRead(notificationId, 7))
        .isInstanceOf(com.doan.sflow.exception.BusinessException.class);
    assertThat(notifications.unreadCount(8)).isEqualTo(1);
    notifications.markNotificationRead(notificationId, 8);
    assertThat(notifications.unreadCount(8)).isZero();
  }

  @Test
  void createSubmitDetailListTimelineAndNotificationsChayDuocHql() {
    Map<String, Object> created =
        tickets.create(7, Map.of("formId", 10, "values", Map.of("title", "Đơn thử")));
    long id = ((Number) created.get("id")).longValue();
    assertThat(created).containsEntry("status", "DRAFT");

    Map<String, Object> submitted =
        tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn thử")));
    assertThat(submitted).containsEntry("status", "PENDING");
    assertThat(((String) submitted.get("ticketCode"))).startsWith("FORM_TEST-");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) submitted.get("steps");
    assertThat(steps).hasSize(1);
    @SuppressWarnings("unchecked")
    Map<String, Object> assignee = (Map<String, Object>) steps.getFirst().get("assignee");
    assertThat(assignee).containsEntry("id", 8L);

    assertThat(tickets.get(id, 7)).containsEntry("status", "PENDING");
    PageResult<Map<String, Object>> page =
        search.list(0, 10, null, null, "submittedAt,desc", Map.of(), 7);
    List<Map<String, Object>> data = page.getData();
    assertThat(data).extracting(row -> ((Number) row.get("id")).longValue()).contains(id);

    List<Map<String, Object>> assigned =
        notifications.notifications(8, 0, 10, List.of("TICKET_ASSIGNED"), false).getData();
    assertThat(assigned).isNotEmpty();

    assertThat(tickets.action(id, 8, "APPROVE", "Đồng ý")).containsEntry("status", "APPROVED");
    List<Map<String, Object>> timeline = search.timeline(id, 8);
    assertThat(timeline).extracting(row -> row.get("action")).contains("SUBMIT", "APPROVE");
  }

  @Test
  void cacTruyVanDanhSachVaNhanTraViecChayDuocHql() {
    assertThat(search.mine(7, 0, 10, null, null, "submittedAt,desc", Map.of()).getData()).isNotNull();
    assertThat(search.related(8, 0, 10, null, null, "createdAt,desc", Map.of()).getData()).isNotNull();
    assertThat(search.assigned(8, 0, 10, null, null, "submittedAt,desc", Map.of()).getData())
        .isNotNull();
    assertThat(search.department(8, 0, 10, null, null, null, "submittedAt,desc", Map.of()).getData())
        .isNotNull();
    assertThat(tickets.pathPreview(7, Map.of("formId", 10))).isNotNull();
    assertThat(catalog.formCatalog(7, null, null)).isNotNull();
    assertThat(catalog.formCatalogDetail(10, 7)).containsEntry("formCode", "FORM_TEST");

    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_type,assignment_type,assignment_value,"
            + "step_order,can_delegate,created_at,approver_type,assignment_strategy)"
            + " values(101,1,'Hàng đợi','TASK','ROLE','{\"roleId\":1}',2,true,current_timestamp,"
            + "'SPECIFIC_ROLE','QUEUE')");
    jdbc.update(
        "insert into tickets(id,form_id,form_version_id,submitter_id,status,data,created_at,updated_at,"
            + "priority,revision_count,submission_round,current_version)"
            + " values(50,10,1,7,'PENDING','{}',current_timestamp,current_timestamp,'NORMAL',0,1,1)");
    jdbc.update(
        "insert into ticket_steps(id,ticket_id,workflow_step_id,status,step_order,created_from)"
            + " values(200,50,101,'PENDING',2,'WORKFLOW')");

    List<Map<String, Object>> queue = queueService.queue(8, 0, 10, 10L).getData();
    assertThat(queue).extracting(row -> ((Number) row.get("ticketId")).longValue()).contains(50L);
    assertThat(queueService.claim(50, 8)).containsEntry("status", "PENDING");
    assertThat(queueService.release(50, 8)).containsEntry("status", "PENDING");
  }

  @Test
  void delegationCreateListOverviewAndCancelChayDuocHql() {
    LocalDate from = LocalDate.now();
    LocalDate to = from.plusDays(7);
    Map<String, Object> created =
        delegations.create(
            7,
            Map.of(
                "toUserId", 8,
                "fromDate", from.toString(),
                "toDate", to.toString(),
                "reason", "Ủy quyền thử"));
    long id = ((Number) created.get("id")).longValue();
    assertThat(created).containsEntry("state", "ACTIVE");

    assertThat(delegations.list(7, "ACTIVE"))
        .extracting(row -> ((Number) row.get("id")).longValue())
        .contains(id);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> given =
        (List<Map<String, Object>>) delegations.overview(7, "ACTIVE").get("given");
    assertThat(given).extracting(row -> ((Number) row.get("id")).longValue()).contains(id);

    // list/get dùng biểu thức state cũ: mọi trạng thái không ACTIVE đều là ENDED.
    assertThat(delegations.cancel(id, 7)).containsEntry("state", "ENDED");
  }

  @Test
  void sinhMaTicketTangDanKhongTrung() {
    long first = createDraft("Đơn số 1");
    long second = createDraft("Đơn số 2");

    String firstCode =
        (String) tickets.submit(first, 7, Map.of("values", Map.of("title", "Đơn số 1"))).get("ticketCode");
    String secondCode =
        (String) tickets.submit(second, 7, Map.of("values", Map.of("title", "Đơn số 2"))).get("ticketCode");

    assertThat(firstCode).matches("FORM_TEST-\\d{6}-\\d{4}");
    assertThat(secondCode).matches("FORM_TEST-\\d{6}-\\d{4}");
    assertThat(secondCode).isNotEqualTo(firstCode);
  }

  @Test
  void queueVanNhanRoleIdDangChuoi() {
    jdbc.update(
        "update workflow_steps set assignment_type='ROLE', assignment_value='{\"roleId\":\"1\"}',"
            + " assignment_strategy='QUEUE' where id=100");
    long id = createDraft("Đơn hàng đợi");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn hàng đợi")));

    assertThat(queueService.queue(8, 0, 10, null).getData())
        .extracting(row -> ((Number) row.get("ticketId")).longValue())
        .contains(id);
  }

  @Test
  void buocKhongGiaiDuocNguoiThiGiaoQuanTriDoanhNghiep() {
    jdbc.update("update users set status='LOCKED' where id=8");
    jdbc.update(
        "insert into roles(id,name,role_code,is_system,created_at)"
            + " values(2,'Quản trị tenant','TENANT_ADMIN',true,current_timestamp)");
    jdbc.update("insert into user_roles(user_id,role_id) values(9,2)");
    jdbc.update("insert into role_permissions(role_id,permission_code) values(2,'TICKET_REASSIGN')");

    long id = createDraft("Đơn không có người xử lý");
    Map<String, Object> submitted =
        tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn không có người xử lý")));

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) submitted.get("steps");
    @SuppressWarnings("unchecked")
    Map<String, Object> assignee = (Map<String, Object>) steps.getFirst().get("assignee");
    assertThat(assignee).containsEntry("id", 9L);
    Integer fallback =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where ticket_id=? and created_from='ADMIN_FALLBACK'",
            Integer.class,
            id);
    assertThat(fallback).isEqualTo(1);

    // BE-99: ngay cả khi bước không có người giữ, quản trị vẫn phải ghi đè được.
    jdbc.update("update ticket_steps set assignee_user_id=null where ticket_id=?", id);
    assertThat(tickets.reassignCandidates(id, 9, null))
        .extracting(row -> ((Number) row.get("id")).longValue())
        .contains(7L);
  }

  /** BE-108: q phải chạy được trên mọi danh sách và tìm được cả mã lẫn tiêu đề trong data JSON. */
  @Test
  void searchQTrenMoiDanhSachTimTheoMaVaTieuDe() {
    long id = createDraft("QA tiêu đề tìm kiếm");
    String code =
        (String)
            tickets
                .submit(id, 7, Map.of("values", Map.of("title", "QA tiêu đề tìm kiếm")))
                .get("ticketCode");
    String byTitle = "qa tiêu đề";
    String byCode = code.toLowerCase(Locale.ROOT);

    assertThat(ids(search.list(0, 10, null, byTitle, null, Map.of(), 7))).contains(id);
    assertThat(ids(search.mine(7, 0, 10, null, byCode, null, Map.of()))).contains(id);
    assertThat(ids(search.related(7, 0, 10, null, byTitle, null, Map.of()))).contains(id);
    assertThat(ids(search.assigned(8, 0, 10, null, byTitle, null, Map.of()))).contains(id);
    assertThat(
            ids(search.department(8, 0, 10, null, byCode, null, "submittedAt,desc", Map.of())))
        .contains(id);
  }

  /** BE-113: bước QUEUE phải giữ chưa giao để vào hàng đợi, không bị fallback tự gán admin. */
  @Test
  @SuppressWarnings("unchecked")
  void queueKhongBiFallbackGanAdmin() {
    jdbc.update(
        "update workflow_steps set step_type='TASK',assignment_type='ROLE',"
            + "assignment_value='{\"roleId\":\"1\"}',assignment_strategy='QUEUE' where id=100");
    long id = createDraft("Đơn hàng đợi không fallback");
    Map<String, Object> submitted =
        tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn hàng đợi không fallback")));
    List<Map<String, Object>> steps = (List<Map<String, Object>>) submitted.get("steps");
    assertThat(steps.getFirst().get("assignee")).isNull();
    assertThat(queueService.queue(8, 0, 10, null).getData())
        .extracting(row -> ((Number) row.get("ticketId")).longValue())
        .contains(id);
  }

  /** BE-118: dòng hàng đợi phải khớp QueueRow của giao diện, kể cả meta.filters. */
  @Test
  @SuppressWarnings("unchecked")
  void hangDoiTraDungHopDongQueueRowVaFilters() {
    jdbc.update(
        "update workflow_steps set step_type='TASK',assignment_type='ROLE',"
            + "assignment_value='{\"roleId\":1}',assignment_strategy='QUEUE',"
            + "handling_department_id=1,sla_hours=24 where id=100");
    long id = createDraft("Đơn hàng đợi đúng contract");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Tiêu đề hàng đợi")));
    jdbc.update(
        "update ticket_steps set due_date=?,started_at=? where ticket_id=?",
        java.time.OffsetDateTime.now().minusHours(2),
        java.time.OffsetDateTime.now().minusHours(3),
        id);

    PageResult<Map<String, Object>> page =
        queueService.queue(8, 0, 10, java.util.Set.of(1L), java.util.Set.of(10L), false);
    assertThat(page.getData()).hasSize(1);
    Map<String, Object> row = page.getData().getFirst();
    assertThat(row).containsKeys(
        "ticketId", "ticketCode", "version", "formName", "creator", "submittedAt",
        "enteredAt", "stepName", "department", "summary", "dueDate", "overdue",
        "priority", "candidateCount");
    assertThat(row)
        .containsEntry("ticketId", id)
        .containsEntry("formName", "Mẫu thử")
        .containsEntry("summary", "Tiêu đề hàng đợi")
        .containsEntry("priority", "NORMAL")
        .containsEntry("overdue", "OVERDUE")
        .containsEntry("candidateCount", 3);
    assertThat((Map<String, Object>) row.get("creator")).containsEntry("id", 7L);
    assertThat((Map<String, Object>) row.get("department")).containsEntry("id", 1L);

    Map<String, Object> filters = (Map<String, Object>) page.getMeta().getFilters();
    assertThat(filters).containsEntry("isQueueMember", true);
    assertThat((List<Map<String, Object>>) filters.get("departments"))
        .extracting(department -> ((Number) department.get("id")).longValue())
        .contains(1L);
    assertThat((List<Map<String, Object>>) filters.get("forms"))
        .extracting(form -> ((Number) form.get("id")).longValue())
        .contains(10L);
    assertThat(queueService.queue(8, 0, 10, java.util.Set.of(), java.util.Set.of(), true).getData())
        .hasSize(1);
  }

  /** BE-119: ứng viên hàng đợi mở được đơn trước khi nhận, người ngoài vẫn bị chặn. */
  @Test
  void ungVienHangDoiMoDuocDonTruocKhiNhan() {
    jdbc.update(
        "update workflow_steps set step_type='TASK',assignment_type='ROLE',"
            + "assignment_value='{\"roleId\":1}',assignment_strategy='QUEUE' where id=100");
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(11,'ngoai','Người ngoài',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    long id = createDraft("Đơn cho ứng viên xem");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn cho ứng viên xem")));

    Map<String, Object> detail = tickets.get(id, 8);
    assertThat(detail).containsEntry("id", id);
    assertThat(actions(detail)).contains("CLAIM");
    assertThatThrownBy(() -> tickets.get(id, 11))
        .isInstanceOf(BusinessException.class)
        .satisfies(error -> assertThat(((BusinessException) error).getCode()).isEqualTo("MSG-32"));
  }

  /** BE-112: workflow lưu bước thực hiện là INFO; FE chuẩn hoá thành TASK rồi dùng TICKET_PROCESS. */
  @Test
  void buocInfoDungQuyenTicketProcess() {
    jdbc.update("update workflow_steps set step_type='INFO' where id=100");
    long id = createDraft("Đơn bước INFO");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn bước INFO")));
    assertThat(tickets.action(id, 8, "APPROVE", "Đồng ý")).containsEntry("status", "APPROVED");
  }

  /** BE-115: quyền ghi đè người xử lý không phụ thuộc vào việc đang giữ bước. */
  @Test
  @SuppressWarnings("unchecked")
  void nguoiKhongGiuBVanThayReassign() {
    jdbc.update("insert into role_permissions(role_id,permission_code) values(1,'TICKET_REASSIGN')");
    long id = createDraft("Đơn ghi đè người xử lý");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "Đơn ghi đè người xử lý")));
    assertThat((List<String>) tickets.detail(id, 9, false).get("allowedActions"))
        .contains("REASSIGN");
  }

  /** BE-114: EP-08-13 phải trả tệp xlsx theo đúng tab, không phải JSON. */
  @Test
  void exportDanhSachTraTepXlsx() throws Exception {
    jdbc.update("insert into role_permissions(role_id,permission_code) values(1,'REPORT_EXPORT')");
    long id = createDraft("QA xuất Excel");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA xuất Excel")));

    byte[] bytes = search.exportTickets(7, "mine", "PENDING", null, null, Map.of());
    java.util.Set<String> entries = new java.util.HashSet<>();
    try (java.util.zip.ZipInputStream zip =
        new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes))) {
      java.util.zip.ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) entries.add(entry.getName());
    }
    assertThat(entries).contains("xl/workbook.xml", "xl/worksheets/sheet1.xml");
  }

  /** BE-76: thông báo gửi đơn phải nêu mã đơn thật và trạng thái PENDING, không phải "#id ... nháp". */
  @Test
  void thongBaoLucGuiCoMaVaTrangThai() {
    long id = createDraft("QA thông báo");
    String code =
        (String)
            tickets.submit(id, 7, Map.of("values", Map.of("title", "QA thông báo"))).get("ticketCode");

    assertThat(notifications.notifications(8, 0, 10, List.of("TICKET_ASSIGNED"), false).getData())
        .anySatisfy(
            notification -> {
              String title = (String) notification.get("title");
              assertThat(title).contains(code, "đang chờ xử lý");
              assertThat(title).doesNotContain("nháp", "#" + id);
            });
  }

  /** BE-109: nhiều form PUBLISHED dùng chung một workflow phải cùng hiện trong danh mục tạo đơn. */
  @Test
  @SuppressWarnings("unchecked")
  void formCatalogChoPhepNhieuFormCungWorkflow() {
    // workflows.form_id legacy vẫn trỏ tới form 10; liên kết authoritative là f.workflow.id.
    jdbc.update(
        "insert into form_templates(id,form_code,name,status,current_version,version,form_type,created_by,"
            + "workflow_id,created_at,updated_at) values(15,'QA-SHARED','Mẫu dùng chung','PUBLISHED',1,1,"
            + "'APPROVAL',7,1,current_timestamp,current_timestamp)");

    List<Long> catalogIds =
        catalog.formCatalog(7, null, null).stream()
            .flatMap(group -> ((List<Map<String, Object>>) group.get("forms")).stream())
            .map(form -> ((Number) form.get("id")).longValue())
            .toList();
    assertThat(catalogIds).contains(10L, 15L);
    assertThat(catalog.formCatalogDetail(10, 7)).containsEntry("formCode", "FORM_TEST");
    assertThat(catalog.formCatalogDetail(15, 7)).containsEntry("formCode", "QA-SHARED");
  }

  /** BE-105: options.forms[] của báo cáo phải có categoryId để nhóm theo lĩnh vực. */
  @Test
  void reportOptionsFormsCoCategoryId() {
    jdbc.update("insert into form_categories(id,name,sort_order) values(1,'Lĩnh vực thử',1)");
    jdbc.update("update form_templates set category_id=1 where id=10");

    List<Map<String, Object>> forms = reportsRepository.findReportForms();
    assertThat(forms).isNotEmpty();
    assertThat(forms.getFirst()).containsKey("categoryId");
    assertThat(((Number) forms.getFirst().get("categoryId")).longValue()).isEqualTo(1L);
  }

  /** BE-90: endpoint approve truyền "APPROVED" nhưng timeline phải ghi "APPROVE". */
  @Test
  void timelineGhiDungApproveKhiEndpointTruyenApproved() {
    long id = createDraft("QA duyệt");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA duyệt")));
    tickets.action(id, 8, "APPROVED", "Đồng ý");

    assertThat(search.timeline(id, 8))
        .extracting(row -> row.get("action"))
        .contains("SUBMIT", "APPROVE")
        .doesNotContain("REQUEST_REVISION");
  }

  /** BE-74: bước sau không được giữ người ngay lúc gửi, và phải loại người vừa xử lý bước trước. */
  @Test
  void buocSauChiDuocGiaoNguoiKhiToiLuot() {
    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_type,assignment_type,assignment_value,"
            + "step_order,can_delegate,created_at,approver_type,assignment_strategy,sla_hours)"
            + " values(101,1,'Bước hai','TASK','ROLE','{\"roleId\":1}',2,true,current_timestamp,"
            + "'SPECIFIC_ROLE','ROUND_ROBIN',2)");
    long id = createDraft("QA hai bước");
    Map<String, Object> submitted =
        tickets.submit(id, 7, Map.of("values", Map.of("title", "QA hai bước")));

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) submitted.get("steps");
    assertThat(steps).hasSize(2);
    assertThat(steps.get(1)).containsEntry("status", "WAITING");
    assertThat(steps.get(1).get("assignee")).isNull();
    assertThat(steps.get(1).get("dueDate")).isNull();

    tickets.action(id, 8, "APPROVED", "Đồng ý");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> after = (List<Map<String, Object>>) tickets.get(id, 7).get("steps");
    assertThat(after.get(1)).containsEntry("status", "IN_PROGRESS");
    assertThat(after.get(1).get("assignee")).isNotNull();
    assertThat(map(after.get(1).get("assignee"))).containsEntry("id", 9L);
    assertThat(after.get(1).get("dueDate")).isNotNull();
  }

  /** BE-74: uỷ quyền tạo SAU khi gửi chỉ được áp khi bước sau mở ra. */
  @Test
  void uyQuyenSauKhiGuiChiApDungKhiBuocSauToiLuot() {
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(10,'deputy','Người nhận uỷ quyền sau',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update("insert into user_roles(user_id,role_id) values(10,1)");
    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_type,assignment_type,assignment_value,"
            + "step_order,can_delegate,created_at,approver_type)"
            + " values(101,1,'Bước hai','APPROVAL','USER','{\"userId\":9}',2,true,current_timestamp,"
            + "'SPECIFIC_USER')");
    long id = createDraft("QA uỷ quyền muộn");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA uỷ quyền muộn")));

    LocalDate today = LocalDate.now();
    delegations.create(
        9,
        Map.of(
            "toUserId", 10,
            "fromDate", today.toString(),
            "toDate", today.plusDays(2).toString(),
            "reason", "Ủy quyền sau khi gửi"));
    tickets.action(id, 8, "APPROVED", "Đồng ý");

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) tickets.get(id, 7).get("steps");
    assertThat(map(steps.get(1).get("assignee"))).containsEntry("id", 10L);
    assertThat(map(steps.get(1).get("delegatedFrom"))).containsEntry("id", 9L);
  }

  /** BE-75: huỷ uỷ quyền phải trả bước đang chờ về người uỷ quyền. */
  @Test
  void huyUyQuyenTraBuocDangChoVeNguoiUyQuyen() {
    LocalDate today = LocalDate.now();
    long delegationId =
        ((Number)
                delegations
                    .create(
                        8,
                        Map.of(
                            "toUserId", 9,
                            "fromDate", today.toString(),
                            "toDate", today.plusDays(2).toString(),
                            "reason", "Ủy quyền thử"))
                    .get("id"))
            .longValue();
    long id = createDraft("QA huỷ uỷ quyền");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA huỷ uỷ quyền")));
    assertThat(currentAssignee(id)).isEqualTo(9L);

    assertThat(delegations.cancel(delegationId, 8)).containsEntry("state", "ENDED");
    assertThat(currentAssignee(id)).isEqualTo(8L);
  }

  /** BE-107: allowedActions phải khớp trạng thái, quyền và người gửi. */
  @Test
  void allowedActionsKhopEndpoint() {
    long draft = createDraft("QA nháp");
    assertThat(actions(tickets.get(draft, 7)))
        .contains("ADD_ATTACHMENT")
        .doesNotContain("RESUBMIT", "RECALL");

    long id = createDraft("QA hành động");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA hành động")));
    assertThat(actions(tickets.get(id, 7)))
        .contains("RECALL")
        .doesNotContain("RESUBMIT", "ADD_ATTACHMENT");
    assertThat(actions(tickets.get(id, 8)))
        .contains("APPROVE", "REJECT", "REQUEST_REVISION")
        .doesNotContain("RECALL", "CLAIM", "RELEASE");

    tickets.action(id, 8, "REVISION_REQUESTED", "Xin bổ sung");
    assertThat(actions(tickets.get(id, 7))).contains("RESUBMIT", "ADD_ATTACHMENT");
    assertThat(actions(tickets.get(id, 8))).doesNotContain("RESUBMIT", "ADD_ATTACHMENT");

    long recalled = createDraft("QA thu hồi");
    tickets.submit(recalled, 7, Map.of("values", Map.of("title", "QA thu hồi")));
    tickets.recall(recalled, 7);
    assertThat(actions(tickets.get(recalled, 7)))
        .contains("ADD_ATTACHMENT")
        .doesNotContain("RESUBMIT", "RECALL");
  }

  /** BE-107: người trong nhóm hàng đợi phải thấy CLAIM, rồi RELEASE sau khi nhận việc. */
  @Test
  void allowedActionsClaimReleaseChoHangDoi() {
    jdbc.update(
        "update workflow_steps set name='Hàng đợi',step_type='TASK',assignment_type='ROLE',"
            + "assignment_value='{\"roleId\":1}',assignment_strategy='QUEUE' where id=100");
    long id = createDraft("QA hàng đợi");
    tickets.submit(id, 7, Map.of("values", Map.of("title", "QA hàng đợi")));

    assertThat(actions(tickets.get(id, 8))).contains("CLAIM").doesNotContain("RELEASE");
    queueService.claim(id, 8);
    assertThat(actions(tickets.get(id, 8))).contains("RELEASE").doesNotContain("CLAIM");
  }

  /** BE-88: cấu hình maxSizeMb/allowedExtensions của trường FILE phải trả 400 MSG-84. */
  @Test
  void attachmentVuotCauHinhTra400Msg84() {
    jdbc.update(
        "update form_fields set field_type='FILE',"
            + " validation_rules='{\"maxSizeMb\":1,\"allowedExtensions\":[\"pdf\"]}' where id=1");
    long id = createDraft("QA tệp");

    byte[] tooBig = new byte[1024 * 1024 + 200];
    byte[] header = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    System.arraycopy(header, 0, tooBig, 0, header.length);
    MockMultipartFile pdf = new MockMultipartFile("file", "lon.pdf", "application/pdf", tooBig);
    assertThatThrownBy(() -> attachments.attach(id, 7, "title", pdf))
        .isInstanceOf(BusinessException.class)
        .satisfies(TicketApplicationServiceJpaIntegrationTest::assertMsg84);

    MockMultipartFile txt =
        new MockMultipartFile("file", "khongduoc.txt", "text/plain", "nội dung".getBytes(StandardCharsets.UTF_8));
    assertThatThrownBy(() -> attachments.attach(id, 7, "title", txt))
        .isInstanceOf(BusinessException.class)
        .satisfies(TicketApplicationServiceJpaIntegrationTest::assertMsg84);
  }

  /** BE-88: jsonb/PGobject đọc ra object không phải String vẫn phải parse được validation_rules. */
  @Test
  void decodeJsonChapNhanPgojectLike() {
    Object pgObject =
        new Object() {
          @Override
          public String toString() {
            return "{\"maxSizeMb\":1,\"allowedExtensions\":[\"pdf\"]}";
          }
        };
    Object decoded = TicketListSupport.decodeJson(new ObjectMapper(), pgObject);
    assertThat(decoded).isInstanceOf(Map.class);
    assertThat(map(decoded)).containsEntry("maxSizeMb", 1);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private List<String> actions(Map<String, Object> detail) {
    return (List<String>) detail.get("allowedActions");
  }

  private List<Long> ids(PageResult<Map<String, Object>> page) {
    return page.getData().stream().map(row -> ((Number) row.get("id")).longValue()).toList();
  }

  private Long currentAssignee(long ticketId) {
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> steps = (List<Map<String, Object>>) tickets.get(ticketId, 7).get("steps");
    Object assignee = steps.getFirst().get("assignee");
    return assignee instanceof Map<?, ?> map && map.get("id") instanceof Number n ? n.longValue() : null;
  }

  private static void assertMsg84(Throwable error) {
    BusinessException business = (BusinessException) error;
    assertThat(business.getCode()).isEqualTo("MSG-84");
    assertThat(business.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  private long createDraft(String title) {
    Map<String, Object> created =
        tickets.create(7, Map.of("formId", 10, "values", Map.of("title", title)));
    return ((Number) created.get("id")).longValue();
  }
}

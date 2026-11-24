package com.doan.sflow.ticket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.response.PageResult;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra các truy vấn HQL thay thế SQL tenant của ticket-service. */
@SpringBootTest
@Transactional
@Sql(scripts = "/ticket-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(statements = "delete from code_sequences", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class TicketApplicationServiceJpaIntegrationTest {

  @Autowired private TicketApplicationService tickets;
  @Autowired private DelegationService delegations;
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

  @Autowired private com.doan.sflow.ticket.repository.TicketJpaSupport ticketJpa;

  /** HQL cảnh báo cấu hình dashboard phải join đúng root (TicketStep left join WorkflowStep). */
  @Test
  void dashboardConfigWarningsChayDuocHql() {
    String hql = com.doan.sflow.ticket.repository.TicketQueryText.Q_55
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_82
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_83
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_84
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_85;
    assertThat(ticketJpa.rowsLimited(hql, 100, 7L)).isNotNull();

    String missingRule =
        com.doan.sflow.ticket.repository.TicketQueryText.Q_86
            + com.doan.sflow.ticket.repository.TicketQueryText.Q_87
            + " and s.assignmentType in ('ROLE','DEPARTMENT_HEAD','DIRECT_MANAGER','SUBMITTER_DEPT_HEAD')"
            + com.doan.sflow.ticket.repository.TicketQueryText.Q_88;
    assertThat(ticketJpa.rows(missingRule)).isNotNull();
  }

  /** Báo cáo phải chạy được HQL join phòng ban theo đường dẫn entity (u.department.id). */
  @Test
  void reportRowsChayDuocHql() {
    String hql = com.doan.sflow.ticket.repository.TicketQueryText.Q_96
        + "t.submittedAt as submittedAt,t.completedAt as completedAt,"
        + "d.id as departmentId,d.name as departmentName,u.fullName as submitterName,"
        + "f.id as formId,f.formCode as formCode,"
        + "f.name as formName,c.id as categoryId,c.name as categoryName)"
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_97
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_98
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_99
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_100
        + " where 1=1"
        + com.doan.sflow.ticket.repository.TicketQueryText.Q_101;
    assertThat(ticketJpa.rows(hql)).isNotNull();
  }

  /** Form không tồn tại phải trả MSG-32/404, không phải 200 object rỗng làm RAG lỗi parse. */
  @Test
  void formCatalogKhongTimThayTra404() {
    assertThatThrownBy(() -> tickets.formCatalogDetail(99999L, 7L))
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
        tickets.list(0, 10, null, null, "submittedAt,desc", Map.of(), 7);
    List<Map<String, Object>> data = page.getData();
    assertThat(data).extracting(row -> ((Number) row.get("id")).longValue()).contains(id);

    List<Map<String, Object>> assigned =
        tickets.notifications(8, 0, 10, List.of("TICKET_ASSIGNED"), false).getData();
    assertThat(assigned).isNotEmpty();

    assertThat(tickets.action(id, 8, "APPROVE", "Đồng ý")).containsEntry("status", "APPROVED");
    List<Map<String, Object>> timeline = tickets.timeline(id, 8);
    assertThat(timeline).extracting(row -> row.get("action")).contains("SUBMIT", "APPROVE");
  }

  @Test
  void cacTruyVanDanhSachVaNhanTraViecChayDuocHql() {
    assertThat(tickets.mine(7, 0, 10, null, null, "submittedAt,desc", Map.of()).getData()).isNotNull();
    assertThat(tickets.related(8, 0, 10, null, null, "createdAt,desc", Map.of()).getData()).isNotNull();
    assertThat(tickets.assigned(8, 0, 10, null, null, "submittedAt,desc", Map.of()).getData())
        .isNotNull();
    assertThat(tickets.department(8, 0, 10, null, null, null, "submittedAt,desc", Map.of()).getData())
        .isNotNull();
    assertThat(tickets.pathPreview(7, Map.of("formId", 10))).isNotNull();
    assertThat(tickets.formCatalog(7, null, null)).isNotNull();
    assertThat(tickets.formCatalogDetail(10, 7)).containsEntry("formCode", "FORM_TEST");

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

    List<Map<String, Object>> queue = tickets.queue(8, 0, 10, 10L).getData();
    assertThat(queue).extracting(row -> ((Number) row.get("id")).longValue()).contains(50L);
    assertThat(tickets.claim(50, 8)).containsEntry("status", "PENDING");
    assertThat(tickets.release(50, 8)).containsEntry("status", "PENDING");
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

    assertThat(tickets.queue(8, 0, 10, null).getData())
        .extracting(row -> ((Number) row.get("id")).longValue())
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

  private long createDraft(String title) {
    Map<String, Object> created =
        tickets.create(7, Map.of("formId", 10, "values", Map.of("title", title)));
    return ((Number) created.get("id")).longValue();
  }
}

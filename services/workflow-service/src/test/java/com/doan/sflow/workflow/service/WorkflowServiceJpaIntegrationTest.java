package com.doan.sflow.workflow.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.response.PageResult;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra các truy vấn HQL thay thế SQL cũ của workflow-service. */
@SpringBootTest
@Transactional
@Sql(scripts = "/workflow-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class WorkflowServiceJpaIntegrationTest {

  @Autowired private WorkflowContractService service;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void seed() {
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(7,'admin','Quản trị viên',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into users(id,username,full_name,department_id,position_id,status,created_at,updated_at)"
            + " values(8,'manager','Quản lý',1,1,'ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into roles(id,name,role_code,created_at) values(1,'Người xem','VIEWER',current_timestamp)");
    jdbc.update("insert into user_roles(user_id,role_id) values(7,1)");
    jdbc.update("insert into role_permissions(role_id,permission_code) values(1,'WORKFLOW_VIEW')");
    jdbc.update(
        "insert into positions(id,name,rank_level,position_code,created_at,department_id)"
            + " values(1,'Nhân viên',2,'POS_TEST',current_timestamp,1)");
    jdbc.update("insert into position_roles(position_id,role_id) values(1,1)");
    jdbc.update(
        "insert into departments(id,name,manager_user_id,level,created_at)"
            + " values(1,'Phòng thử',8,1,current_timestamp)");
    jdbc.update(
        "insert into workflows(id,name,workflow_code,status,created_by,created_at,updated_at)"
            + " values(1,'Quy trình thử','WF_TEST','DRAFT',7,current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into form_templates(id,form_code,name,status,current_version,version,form_type,created_by,"
            + "workflow_id,created_at,updated_at) values(10,'FORM_TEST','Mẫu thử','DRAFT',1,1,'APPROVAL',7,1,"
            + "current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_code,step_type,assignment_type,assignment_value,"
            + "step_order,conditions,can_delegate,created_at,approver_type,approver_rank_level,assignment_strategy)"
            + " values(100,1,'Bước một','STEP_TEST','APPROVAL','RANK_THRESHOLD','{\"rankLevel\":2}',1,"
            + "'[{\"fieldKey\":\"title\",\"operator\":\"EQ\",\"value\":\"x\"}]',true,current_timestamp,"
            + "'RANK_THRESHOLD',2,'ROUND_ROBIN')");
    jdbc.update(
        "insert into tickets(id,form_id,form_version_id,submitter_id,status,data,created_at,updated_at)"
            + " values(1,10,1,7,'PENDING','{}',current_timestamp,current_timestamp)");

    Jwt jwt =
        Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "7")
            .build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
  }

  @AfterEach
  void clearSecurity() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void detailVaListChayDuocHql() {
    Map<String, Object> detail = service.detail(1);

    assertThat(detail)
        .containsKeys("workflowCode", "createdBy", "formId", "formCount", "runningTicketCount", "steps");
    assertThat(detail.get("workflowCode")).isEqualTo("WF_TEST");
    @SuppressWarnings("unchecked")
    Map<String, Object> creator = (Map<String, Object>) detail.get("createdBy");
    assertThat(creator).containsEntry("id", 7L);
    assertThat(((List<?>) detail.get("steps"))).hasSize(1);
    assertThat(((Number) detail.get("formCount")).intValue()).isEqualTo(1);
    assertThat(((Number) detail.get("runningTicketCount")).intValue()).isEqualTo(1);

    PageResult<Map<String, Object>> page = service.list(0, 10, null, null, null);
    List<Map<String, Object>> data = page.getData();
    assertThat(data).hasSize(1);
    assertThat(data.getFirst())
        .containsKeys("workflowCode", "createdBy", "formId", "formCount", "stepCount");
    assertThat(page.getMeta().getTotalElements()).isEqualTo(1);
  }

  @Test
  void createStepVaCapNhatChayDuocHql() {
    Map<String, Object> created =
        service.createStep(
            1,
            Map.of(
                "stepName", "Bước hai",
                "stepCode", "STEP_NEW",
                "stepType", "TASK",
                "approverType", "SPECIFIC_USER",
                "approverUserId", 8,
                "conditions", List.of()));
    assertThat(created).containsEntry("stepCode", "STEP_NEW");
    assertThat(created).containsEntry("stepType", "TASK");
    long stepId = ((Number) created.get("id")).longValue();

    assertThat(service.assignmentRule(1, stepId, Map.of("assignmentRuleType", "QUEUE")))
        .containsEntry("assignmentRuleType", "QUEUE");
    assertThat(service.delegate(1, stepId, Map.of("canDelegate", false)))
        .containsEntry("canDelegate", false);
    assertThat(
            service.setConditions(
                1,
                stepId,
                Map.of("conditions", List.of(Map.of("fieldKey", "title", "operator", "EQ", "value", "a")))))
        .containsKey("conditions");

    List<Map<String, Object>> reordered =
        service.reorder(
            1, List.of(Map.of("id", stepId), Map.of("id", 100)));
    assertThat(reordered).hasSize(2);
    assertThat(reordered.getFirst()).containsEntry("id", stepId);
  }

  @Test
  void diagramTraVeConditionsCuaNode() {
    Map<String, Object> diagram = service.diagram(1);

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> nodes = (List<Map<String, Object>>) diagram.get("nodes");
    assertThat(nodes).hasSize(1);
    // FE đọc nodes[].conditions để vẽ điều kiện chuyển bước (contract của bản deploy).
    assertThat(nodes.getFirst()).containsKey("conditions");
    assertThat((List<?>) nodes.getFirst().get("conditions")).hasSize(1);
  }

  @Test
  void candidatesPreviewChayDuocHql() {
    assertThat(
            service.candidatesPreview(
                1, Map.of("approverType", "RANK_THRESHOLD", "approverRankLevel", 2)))
        .hasSize(2);
    assertThat(service.candidatesPreview(1, Map.of("approverType", "SPECIFIC_ROLE", "approverRoleId", 1)))
        .hasSize(2);
    assertThat(
            service.candidatesPreview(
                1, Map.of("approverType", "DEPARTMENT_POOL", "handlingDepartmentId", 1)))
        .hasSize(2);
  }

  /** BE-73: liên kết authoritative là form_templates.workflow_id, nhiều mẫu dùng chung một quy trình. */
  @Test
  void nhieuFormDungChungQuyTrinh() {
    jdbc.update(
        "insert into form_templates(id,form_code,name,status,current_version,version,form_type,created_by,"
            + "workflow_id,created_at,updated_at) values(11,'FORM_TEST_2','Mẫu thử 2','DRAFT',1,1,"
            + "'APPROVAL',7,1,current_timestamp,current_timestamp)");

    Map<String, Object> detail = service.detail(1);

    assertThat(((Number) detail.get("formCount")).intValue()).isEqualTo(2);
    assertThat(service.forms(1))
        .extracting(row -> row.get("formCode"))
        .containsExactlyInAnyOrder("FORM_TEST", "FORM_TEST_2");
  }
}

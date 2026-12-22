package com.doan.sflow.form.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.response.PageResult;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

/** Kiểm tra các truy vấn HQL thay thế SQL cũ vẫn chạy và trả về đúng hợp đồng frontend. */
@SpringBootTest
@Transactional
@Sql(scripts = "/form-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class FormServiceJpaIntegrationTest {

  @Autowired private FormContractService service;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void seed() {
    jdbc.update(
        "insert into users(id,username,full_name,status,created_at,updated_at)"
            + " values(7,'admin','Quản trị viên','ACTIVE',current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into form_categories(id,name,level,sort_order,category_code)"
            + " values(1,'Lĩnh vực thử',1,0,'CAT_TEST')");
    jdbc.update(
        "insert into workflows(id,name,status,workflow_code)"
            + " values(1,'Quy trình thử','PUBLISHED','WF_TEST')");
    jdbc.update(
        "insert into form_templates(id,form_code,category_id,name,status,current_version,version,"
            + "form_type,created_by,workflow_id,created_at,updated_at)"
            + " values(100,'FORM_TEST',1,'Mẫu thử','DRAFT',1,1,'APPROVAL',7,1,"
            + "current_timestamp,current_timestamp)");
    jdbc.update(
        "insert into form_fields(id,form_id,field_key,field_type,label,required,sort_order,validation_rules,options)"
            + " values(1000,100,'title','TEXT','Tiêu đề',true,0,'{\"minLength\":3}','[\"a\",\"b\"]')");
    jdbc.update(
        "insert into workflow_steps(id,workflow_id,name,step_type,step_order,step_code,conditions,can_delegate,created_at)"
            + " values(1,1,'Bước một','APPROVAL',1,'STEP_TEST','[{\"fieldKey\":\"missing\"}]',false,current_timestamp)");
  }

  /** Khôi phục snapshot trùng field_key với bản hiện tại phải xoá rồi flush trước khi chèn. */
  @Test
  void restoreSnapshotTrungFieldKeyKhongLoiUnique() {
    jdbc.update("update form_templates set status='PUBLISHED' where id=100");
    jdbc.update(
        "insert into form_versions(form_id,version_number,fields_snapshot,published_at,published_by)"
            + " values(100,1,?,current_timestamp,7)",
        "[{\"fieldKey\":\"title\",\"fieldType\":\"TEXT\",\"label\":\"Tiêu đề cũ\","
            + "\"required\":true,\"sortOrder\":0,\"validationRules\":{},\"options\":[]}]");

    Map<String, Object> restored = service.restore(100, 1);
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> fields = (List<Map<String, Object>>) restored.get("fields");
    assertThat(fields).extracting(field -> field.get("fieldKey")).containsExactly("title");
    assertThat(fields.getFirst()).containsEntry("fieldLabel", "Tiêu đề cũ");
  }

  @Test
  void detailTraVeDayDuHopDong() {
    Map<String, Object> detail = service.detail(100);

    assertThat(detail)
        .containsKeys("formCode", "fields", "category", "workflow", "createdBy");
    assertThat(detail.get("formCode")).isEqualTo("FORM_TEST");
    assertThat((List<?>) detail.get("fields")).hasSize(1);
    @SuppressWarnings("unchecked")
    Map<String, Object> workflow = (Map<String, Object>) detail.get("workflow");
    assertThat(workflow).containsEntry("id", 1L);
    @SuppressWarnings("unchecked")
    Map<String, Object> category = (Map<String, Object>) detail.get("category");
    assertThat(category).containsEntry("categoryName", "Lĩnh vực thử");
  }

  @Test
  void listVaCategoriesChayDuocHql() {
    PageResult<Map<String, Object>> page =
        service.list(0, 10, null, null, null, null, null, "updatedAt,desc");

    List<Map<String, Object>> data = page.getData();
    assertThat(data).hasSize(1);
    assertThat(data.getFirst()).containsKeys("formCode", "workflow", "category", "ticketCount");

    assertThat(service.categories()).hasSize(1);
  }

  @Test
  void listPhanTrangKhongTraToanBoBang() {
    jdbc.update(
        "insert into form_templates(id,form_code,category_id,name,status,current_version,version,"
            + "form_type,created_by,workflow_id,created_at,updated_at) values"
            + "(101,'FORM_TEST_2',1,'Mẫu thử 2','DRAFT',1,1,'APPROVAL',7,1,"
            + "current_timestamp,current_timestamp),"
            + "(102,'FORM_TEST_3',1,'Mẫu thử 3','DRAFT',1,1,'APPROVAL',7,1,"
            + "current_timestamp,current_timestamp)");

    PageResult<Map<String, Object>> first = service.list(0, 2, null, null, null, null, null, "id,asc");
    PageResult<Map<String, Object>> second = service.list(1, 2, null, null, null, null, null, "id,asc");

    assertThat(first.getData()).hasSize(2);
    assertThat(second.getData()).hasSize(1);
    assertThat(first.getMeta().getTotalElements()).isEqualTo(3);
    assertThat(second.getMeta().getTotalPages()).isEqualTo(2);
    assertThat(first.getData())
        .extracting(row -> ((Number) row.get("id")).longValue())
        .doesNotContain(((Number) second.getData().getFirst().get("id")).longValue());
  }

  @Test
  void createReplaceFieldsVaPublishCheckChayDuoc() {
    Map<String, Object> created =
        service.create(Map.of("formName", "Mẫu mới", "formCode", "FORM_NEW"), 7L);

    long id = ((Number) created.get("id")).longValue();
    assertThat(created).containsEntry("formCode", "FORM_NEW");

    Map<String, Object> updated =
        service.replaceFields(
            id,
            List.of(
                Map.of(
                    "fieldKey", "note",
                    "fieldType", "TEXTAREA",
                    "label", "Ghi chú",
                    "validationRules", Map.of("maxLength", 200))));
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> updatedFields = (List<Map<String, Object>>) updated.get("fields");
    assertThat(updatedFields).hasSize(1);
    @SuppressWarnings("unchecked")
    Map<String, Object> rules = (Map<String, Object>) updatedFields.getFirst().get("validationRules");
    assertThat(rules).containsEntry("maxLength", 200);

    assertThat(service.publishCheck(100)).hasSize(5);
  }

  @Test
  void publishCheckDocTrangThaiQuyTrinhTuKhoiWorkflow() {
    List<Map<String, Object>> checks = service.publishCheck(100);

    assertThat(checks).hasSize(5);
    // BE-98: workflowStatus bị normalizeFormRow xoá; phải đọc workflow.status.
    assertThat(checks.get(2))
        .containsEntry("no", 3)
        .containsEntry("passed", true);
    assertThat(checks.get(3)).containsEntry("no", 4).containsEntry("passed", false);
  }

  /** BE-104: ô lý do để trống là hợp lệ; Map.of(reason=null) từng đẩy ra 500. */
  @Test
  void archiveKhongCoLyDoVanThanhCong() {
    Map<String, Object> archived = service.archive(100, null, 7L);

    assertThat(archived).containsEntry("status", "ARCHIVED");
    assertThat(jdbc.queryForObject("select archive_reason from form_templates where id=100", String.class))
        .isNull();
  }

  /** BE-73: giao diện luôn gửi workflowId khi sửa mẫu đã xuất bản. */
  @Test
  void suaFormDaXuatBanKemWorkflowIdTaoDraftMoi() {
    jdbc.update("update form_templates set status='PUBLISHED' where id=100");

    Map<String, Object> result = service.update(100, Map.of("name", "Mẫu thử sửa", "workflowId", 1));

    long newId = ((Number) result.get("id")).longValue();
    assertThat(result).containsEntry("redirectedFromId", 100L).containsEntry("formCode", "FORM_TEST");
    assertThat(newId).isNotEqualTo(100L);
    assertThat(jdbc.queryForObject("select status from form_templates where id=100", String.class))
        .isEqualTo("PUBLISHED");
    assertThat(jdbc.queryForObject("select status from form_templates where id=?", String.class, newId))
        .isEqualTo("DRAFT");
    assertThat(jdbc.queryForObject("select workflow_id from form_templates where id=?", Long.class, newId))
        .isEqualTo(1L);
  }

  /** BE-73: một quy trình đã xuất bản được dùng chung bởi nhiều mẫu đơn. */
  @Test
  void haiFormDungChungQuyTrinh() {
    jdbc.update(
        "insert into form_templates(id,form_code,category_id,name,status,current_version,version,"
            + "form_type,created_by,created_at,updated_at) values"
            + "(101,'FORM_TEST_2',1,'Mẫu thử 2','DRAFT',1,1,'APPROVAL',7,"
            + "current_timestamp,current_timestamp)");

    Map<String, Object> result = service.update(101, Map.of("workflowId", 1));

    assertThat(((Number) result.get("id")).longValue()).isEqualTo(101L);
    List<Long> linked =
        jdbc.query(
            "select id from form_templates where workflow_id=1 order by id",
            (rs, row) -> rs.getLong(1));
    assertThat(linked).containsExactly(100L, 101L);
  }

  /** BE-103: repository custom trả null/Map rỗng thì chi tiết phải là 404 MSG-32. */
  @Test
  void detailKhongTimThayTra404Msg32() {
    assertThatThrownBy(() -> service.detail(9999))
        .isInstanceOf(BusinessException.class)
        .extracting(ex -> ((BusinessException) ex).getCode())
        .isEqualTo("MSG-32");
  }
}

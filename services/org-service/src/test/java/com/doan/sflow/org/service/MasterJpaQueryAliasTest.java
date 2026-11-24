package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.master.repository.MasterQueryRepository;
import com.doan.sflow.org.repository.MasterJpaQueryText;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

/**
 * Hibernate 6 không tự đặt alias cho biểu thức chọn không có {@code as}: tuple trả về khoá {@code
 * null}. regression test này khoá lại việc mọi câu HQL trả map phải alias rõ ràng (lỗi từng làm
 * {@code schemaVersions} nổ NullPointerException trên PostgreSQL).
 */
@SpringBootTest
@Sql(scripts = "/org-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class MasterJpaQueryAliasTest {

  @Autowired private MasterQueryRepository masterQuery;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void tupleCuaTruyVanMasterCoAliasTheoContract() {
    jdbc.update("delete from tenants where id=901");
    jdbc.update(
        "insert into tenants(id,code,display_name,status,created_at,updated_at)"
            + " values(901,'aliascheck','Alias Check','ACTIVE',current_timestamp,current_timestamp)");

    Map<String, Object> row =
        masterQuery.rows(MasterJpaQueryText.Q_2178).stream()
            .filter(item -> "aliascheck".equals(item.get("code")))
            .findFirst()
            .orElseThrow();

    assertThat(row)
        .containsEntry("id", 901L)
        .containsEntry("code", "aliascheck")
        .containsEntry("status", "ACTIVE");
  }
}

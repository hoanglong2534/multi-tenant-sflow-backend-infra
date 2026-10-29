package com.doan.sflow.workflow.service;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DepartmentHeadStrategy implements AssignmentStrategy {
  private final JdbcTemplate jdbc;

  public DepartmentHeadStrategy(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean supports(String type) {
    return "DEPARTMENT_HEAD".equals(type) || "SUBMITTER_DEPT_HEAD".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    List<Long> department =
        jdbc.query(
            "select department_id from users where id=?",
            (rs, i) -> {
              long id = rs.getLong(1);
              return rs.wasNull() ? null : id;
            },
            submitterId);
    if (department.isEmpty() || department.getFirst() == null) return List.of();
    long current = department.getFirst();
    for (int depth = 0; depth < 5 && current > 0; depth++) {
      List<Map<String, Object>> row =
          jdbc.queryForList(
              "select manager_user_id,parent_id from departments where id=?", current);
      if (row.isEmpty()) return List.of();
      Object manager = row.getFirst().get("manager_user_id");
      if (manager instanceof Number n) return List.of(n.longValue());
      Object parent = row.getFirst().get("parent_id");
      current = parent instanceof Number n ? n.longValue() : 0;
    }
    return List.of();
  }
}

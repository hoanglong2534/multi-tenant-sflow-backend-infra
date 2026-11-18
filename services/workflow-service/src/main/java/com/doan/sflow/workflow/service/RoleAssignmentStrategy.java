package com.doan.sflow.workflow.service;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class RoleAssignmentStrategy implements AssignmentStrategy {
  private final JdbcTemplate jdbc;

  public RoleAssignmentStrategy(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean supports(String type) {
    return "ROLE".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    Object role = value instanceof Map<?, ?> m ? m.get("roleId") : value;
    if (!(role instanceof Number n)) return List.of();
    return jdbc.query(
        "select u.id from users u where u.status='ACTIVE' and u.id in (select ur.user_id from"
            + " user_roles ur where ur.role_id=? union select holder.id from users holder join"
            + " position_roles pr on pr.position_id=holder.position_id where pr.role_id=?)"
            + " order by u.id",
        (rs, i) -> rs.getLong(1),
        n.longValue(),
        n.longValue());
  }
}

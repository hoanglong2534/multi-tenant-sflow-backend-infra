package com.doan.sflow.workflow.service;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class UserAssignmentStrategy implements AssignmentStrategy {
  private final JdbcTemplate jdbc;

  public UserAssignmentStrategy(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean supports(String type) {
    return "USER".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    Object user = value instanceof Map<?, ?> m ? m.get("userId") : value;
    if (!(user instanceof Number n)) return List.of();
    return jdbc.query(
        "select id from users where id=? and status='ACTIVE'",
        (rs, i) -> rs.getLong(1),
        n.longValue());
  }
}

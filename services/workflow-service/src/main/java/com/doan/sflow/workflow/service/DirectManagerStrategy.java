package com.doan.sflow.workflow.service;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DirectManagerStrategy implements AssignmentStrategy {
  private final JdbcTemplate jdbc;

  public DirectManagerStrategy(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public boolean supports(String type) {
    return "DIRECT_MANAGER".equals(type);
  }

  public List<Long> resolve(long submitterId, Object value) {
    return jdbc.query(
        "select manager_id from users where id=? and manager_id is not null",
        (rs, i) -> rs.getLong(1),
        submitterId);
  }
}

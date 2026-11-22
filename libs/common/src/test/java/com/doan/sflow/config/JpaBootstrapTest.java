package com.doan.sflow.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/** Kiểm tra JPA khởi động được trên DataSource định tuyến và mapping entity đúng kỳ vọng. */
@SpringJUnitConfig(classes = JpaBootstrapTest.Config.class)
@TestPropertySource(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:jpa_bootstrap_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "sflow.tenancy.schema-prefix=tenant_",
      "sflow.tenancy.database-per-tenant=false",
      "spring.jpa.properties.hibernate.session_factory.statement_inspector="
          + "com.doan.sflow.config.JpaBootstrapTest$SqlInspector"
    })
class JpaBootstrapTest {

  @Import({TenantDataSourceConfiguration.class, JpaConfiguration.class})
  @EnableConfigurationProperties(JpaProperties.class)
  static class Config {}

  /** Bắt mọi câu SQL Hibernate sinh ra để kiểm tra tiền tố schema. */
  public static class SqlInspector implements StatementInspector {
    public static final List<String> SQL = new CopyOnWriteArrayList<>();

    @Override
    public String inspect(String sql) {
      SQL.add(sql);
      return sql;
    }
  }

  @Autowired private EntityManagerFactory entityManagerFactory;
  @Autowired private DataSource dataSource;

  @BeforeAll
  static void resetCapturedSql() {
    SqlInspector.SQL.clear();
  }

  @Test
  void tatCaEntityDuocDangKyTrongMetamodel() {
    Set<String> entityNames =
        entityManagerFactory.getMetamodel().getEntities().stream()
            .map(EntityType::getName)
            .collect(Collectors.toSet());

    assertThat(entityNames)
        .contains(
            "User",
            "Department",
            "Position",
            "Role",
            "RolePermission",
            "UserRole",
            "FormCategory",
            "FormTemplate",
            "FormField",
            "FormVersion",
            "Workflow",
            "WorkflowStep",
            "Ticket",
            "TicketStep",
            "TicketAttachment",
            "Delegation",
            "Notification",
            "TenantAuditLog",
            "TicketSubmissionHistory",
            "TenantSettings",
            "TicketApprovalLog",
            "CodeSequence",
            "BulkImportJob",
            "OrgLevel",
            "PositionRole");
  }

  @Test
  void khongThemPrefixPublicVaoBangTenant() throws Exception {
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute(
          "CREATE TABLE IF NOT EXISTS users ("
              + "id BIGINT PRIMARY KEY,"
              + "username VARCHAR(100),"
              + "password_hash VARCHAR(255),"
              + "full_name VARCHAR(200),"
              + "email VARCHAR(200),"
              + "phone VARCHAR(20),"
              + "gender VARCHAR(20),"
              + "birth_date DATE,"
              + "avatar_url VARCHAR(500),"
              + "language VARCHAR(5),"
              + "department_id BIGINT,"
              + "position_id BIGINT,"
              + "manager_id BIGINT,"
              + "status VARCHAR(20),"
              + "must_change_password BOOLEAN,"
              + "privacy_notice_ack BOOLEAN,"
              + "failed_login_attempts INT,"
              + "locked_until TIMESTAMP WITH TIME ZONE,"
              + "last_login_at TIMESTAMP WITH TIME ZONE,"
              + "created_at TIMESTAMP WITH TIME ZONE,"
              + "updated_at TIMESTAMP WITH TIME ZONE,"
              + "deleted_at TIMESTAMP WITH TIME ZONE)");
    }

    SqlInspector.SQL.clear();
    try (EntityManager entityManager = entityManagerFactory.createEntityManager()) {
      entityManager
          .createQuery("select u from User u where u.username = :name", com.doan.sflow.domain.entity.User.class)
          .setParameter("name", "admin")
          .getResultList();
    }

    assertThat(SqlInspector.SQL).isNotEmpty();
    assertThat(SqlInspector.SQL.get(0)).doesNotContain("public.");
  }
}

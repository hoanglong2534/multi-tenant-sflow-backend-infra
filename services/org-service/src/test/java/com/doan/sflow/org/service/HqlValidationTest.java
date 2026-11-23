package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.org.repository.MasterJpaQueryText;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Parameter;
import jakarta.persistence.Query;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kiểm tra mọi hằng HQL trong MasterJpaQueryText không chỉ parse được mà còn render/chạy được trên
 * H2 (bind tham số mặc định theo kiểu). Bắt lỗi alias, subquery tương quan, hàm ngày tháng.
 */
@SpringBootTest
@Transactional
@Sql(scripts = "/org-test-schema.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class HqlValidationTest {

  @Autowired
  @Qualifier("masterEntityManager")
  private EntityManager entityManager;

  @Autowired private com.doan.sflow.master.repository.MasterQueryRepository master;

  @Test
  void tatCaHqlDeuChayDuoc() throws Exception {
    List<String> failures = new ArrayList<>();
    int total = 0;
    for (Field field : MasterJpaQueryText.class.getDeclaredFields()) {
      if (field.getType() != String.class) continue;
      String hql = (String) field.get(null);
      total++;
      try {
        Query query = entityManager.createQuery(hql);
        List<Object> args = new ArrayList<>();
        for (Parameter<?> parameter : query.getParameters()) {
          if (parameter.getPosition() == null) continue;
          Object value = defaultValue(parameter.getParameterType());
          query.setParameter(parameter.getPosition(), value);
          args.add(value);
        }
        String trimmed = hql.stripLeading().toLowerCase();
        if (trimmed.startsWith("select")) {
          query.getResultList();
        } else if (!trimmed.startsWith("insert")) {
          // INSERT ... VALUES(?…) không suy ra kiểu tham số từ getParameters(); chỉ parse là đủ.
          master.execute(hql, args.toArray());
        }
      } catch (Exception ex) {
        failures.add(field.getName() + " -> " + rootMessage(ex));
      }
    }
    System.out.println("HQL_TOTAL=" + total + " HQL_FAILED=" + failures.size());
    failures.forEach(f -> System.out.println("HQL_FAIL " + f));
    assertThat(failures).isEmpty();
  }

  private static Object defaultValue(Class<?> type) {
    if (type == null) return "x";
    if (type == Long.class || type == long.class) return 1L;
    if (type == Integer.class || type == int.class) return 1;
    if (type == Short.class || type == short.class) return (short) 1;
    if (type == Boolean.class || type == boolean.class) return Boolean.TRUE;
    if (type == BigDecimal.class) return BigDecimal.ONE;
    if (type == Double.class || type == double.class) return 1.0d;
    if (type == Float.class || type == float.class) return 1.0f;
    if (type == LocalDate.class) return LocalDate.now();
    if (type == OffsetDateTime.class) return OffsetDateTime.now();
    if (type == byte[].class) return new byte[0];
    if (type == java.util.UUID.class) return java.util.UUID.randomUUID();
    return "x";
  }

  private static String rootMessage(Throwable ex) {
    Throwable cur = ex;
    while (cur.getCause() != null && cur.getCause() != cur) cur = cur.getCause();
    String msg = cur.getMessage();
    return msg == null ? cur.getClass().getSimpleName() : msg.split("\n")[0];
  }
}

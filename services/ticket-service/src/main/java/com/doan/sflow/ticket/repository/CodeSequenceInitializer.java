package com.doan.sflow.ticket.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tạo bản ghi `code_sequences` nếu chưa có, ngay trong transaction đang gửi đơn.
 *
 * <p>BE-117: transaction riêng (REQUIRES_NEW) từng chiếm thêm một kết nối trong khi bể của tenant
 * chỉ có 2 kết nối — năm người gửi đồng thời làm cạn bể và hết thời gian chờ. Câu INSERT ... WHERE
 * NOT EXISTS giữ hành vi idempotent mà không cần kết nối thứ hai.
 */
@Repository
public class CodeSequenceInitializer {

  @PersistenceContext private EntityManager em;

  @Transactional
  public synchronized void ensure(String seqKey) {
    em.createNativeQuery(
            "insert into code_sequences (seq_key, last_number, created_at, updated_at) "
                + "select ?1, 0, current_timestamp, current_timestamp "
                + "where not exists (select 1 from code_sequences where seq_key = ?2)")
        .setParameter(1, seqKey)
        .setParameter(2, seqKey)
        .executeUpdate();
  }
}

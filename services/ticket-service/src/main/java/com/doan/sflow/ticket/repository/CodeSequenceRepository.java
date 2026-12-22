package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.CodeSequence;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Sinh số thứ tự hoá đơn theo mã mẫu đơn/tháng bằng JPQL so sánh optimistic, không dùng SQL thuần. */
public interface CodeSequenceRepository extends JpaRepository<CodeSequence, Long> {

  @Modifying
  @org.springframework.transaction.annotation.Transactional
  @Query("""
      insert into CodeSequence (seqKey, lastNumber, createdAt, updatedAt)
      values (?1, 0, offset datetime, offset datetime) on conflict (seqKey) do nothing
      """)
  void ensure(String seqKey);

  boolean existsBySeqKey(String seqKey);

  Optional<CodeSequence> findBySeqKey(String seqKey);

  @Query("select c.lastNumber from CodeSequence c where c.seqKey = :seqKey")
  Integer lastNumber(@Param("seqKey") String seqKey);

  /** Update chỉ khi số cũ vẫn nguyên; trả về 0 thì caller đọc lại và thử lại. */
  @Modifying(flushAutomatically = true)
  @Query(
      "update CodeSequence c set c.lastNumber = :next, c.updatedAt = :now"
          + " where c.seqKey = :seqKey and c.lastNumber = :expected")
  int advance(
      @Param("seqKey") String seqKey,
      @Param("expected") int expected,
      @Param("next") int next,
      @Param("now") OffsetDateTime now);
}

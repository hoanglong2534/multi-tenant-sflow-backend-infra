package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.CodeSequence;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Sinh số thứ tự hoá đơn theo mã mẫu đơn/tháng — khoá hàng để serialize concurrent request. */
@Transactional
public interface CodeSequenceRepository extends JpaRepository<CodeSequence, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from CodeSequence c where c.seqKey = :seqKey")
  Optional<CodeSequence> findForUpdate(@Param("seqKey") String seqKey);
}

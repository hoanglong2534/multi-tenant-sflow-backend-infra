package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.CodeSequence;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Tạo bản ghi `code_sequences` nếu chưa có, trong transaction riêng để va chạm unique không làm hỏng transaction gửi đơn. */
@Repository
public class CodeSequenceInitializer {

  private final CodeSequenceRepository codeSequences;

  public CodeSequenceInitializer(CodeSequenceRepository codeSequences) {
    this.codeSequences = codeSequences;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void ensure(String seqKey) {
    if (codeSequences.existsBySeqKey(seqKey)) return;
    OffsetDateTime now = OffsetDateTime.now();
    codeSequences.saveAndFlush(
        CodeSequence.builder()
            .seqKey(seqKey)
            .lastNumber(0)
            .createdAt(now)
            .updatedAt(now)
            .build());
  }
}

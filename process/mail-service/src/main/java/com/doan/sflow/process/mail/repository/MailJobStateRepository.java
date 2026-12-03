package com.doan.sflow.process.mail.repository;

import com.doan.sflow.domain.master.MailOutbox;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MailJobStateRepository extends JpaRepository<MailOutbox, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<MailOutbox> findByJobId(UUID jobId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("""
      select mail from MailOutbox mail
      where mail.status in :statuses
        and mail.availableAt <= :now
        and mail.attempts < :maxAttempts
      order by mail.availableAt, mail.id
      """)
  List<MailOutbox> findDueForRetry(
      @Param("statuses") Collection<String> statuses,
      @Param("now") OffsetDateTime now,
      @Param("maxAttempts") int maxAttempts,
      Pageable pageable);
}

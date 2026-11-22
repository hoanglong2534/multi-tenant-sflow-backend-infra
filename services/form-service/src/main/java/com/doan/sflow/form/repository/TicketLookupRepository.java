package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketLookupRepository extends JpaRepository<Ticket, Long> {

  long countByFormId(Long formId);

  long countByFormIdAndStatusIn(Long formId, java.util.Collection<String> statuses);
}

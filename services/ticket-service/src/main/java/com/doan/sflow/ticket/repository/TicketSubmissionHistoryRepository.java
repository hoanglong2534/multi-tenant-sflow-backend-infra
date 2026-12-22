package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.TicketSubmissionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketSubmissionHistoryRepository extends JpaRepository<TicketSubmissionHistory, TicketSubmissionHistory.TicketSubmissionHistoryId> {}

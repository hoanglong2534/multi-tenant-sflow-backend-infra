package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.TicketApprovalLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketApprovalLogRepository extends JpaRepository<TicketApprovalLog, java.util.UUID> {}

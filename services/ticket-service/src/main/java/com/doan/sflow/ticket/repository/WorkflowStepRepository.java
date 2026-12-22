package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.WorkflowStep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowStepRepository extends JpaRepository<WorkflowStep, Long> {
  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select e from WorkflowStep e where e.id = ?1")
  WorkflowStep findLockedById(long id);
}

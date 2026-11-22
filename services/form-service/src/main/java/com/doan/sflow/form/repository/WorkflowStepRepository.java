package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.WorkflowStep;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkflowStepRepository extends JpaRepository<WorkflowStep, Long> {

  long countByWorkflowId(Long workflowId);

  @Query("select s from WorkflowStep s where s.workflow.id = :workflowId order by s.stepOrder, s.id")
  List<WorkflowStep> findByWorkflowIdOrderByStepOrderAscIdAsc(@Param("workflowId") Long workflowId);
}

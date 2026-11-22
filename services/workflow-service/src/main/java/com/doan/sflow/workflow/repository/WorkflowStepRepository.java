package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.WorkflowStep;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkflowStepRepository extends JpaRepository<WorkflowStep, Long> {

  int countByWorkflowId(Long workflowId);

  boolean existsByWorkflowIdAndStepCode(Long workflowId, String stepCode);

  Optional<WorkflowStep> findByWorkflowIdAndId(Long workflowId, Long id);

  void deleteByWorkflowIdAndId(Long workflowId, Long id);

  @Query("select coalesce(max(s.stepOrder), 0) + 1 from WorkflowStep s where s.workflow.id = :workflowId")
  Integer findNextStepOrder(@Param("workflowId") Long workflowId);

  @Query(
      "select s.id from WorkflowStep s where s.workflow.id = :workflowId order by s.stepOrder, s.id")
  List<Long> findIdsByWorkflowIdOrderByStepOrder(@Param("workflowId") Long workflowId);
}

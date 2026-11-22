package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.Workflow;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRepository extends JpaRepository<Workflow, Long> {

  boolean existsByWorkflowCode(String workflowCode);

  Optional<Workflow> findByWorkflowCode(String workflowCode);
}

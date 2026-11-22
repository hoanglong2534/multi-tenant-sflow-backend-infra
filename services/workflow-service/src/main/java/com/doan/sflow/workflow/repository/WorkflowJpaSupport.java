package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.Workflow;
import org.springframework.data.repository.Repository;

/**
 * Repository workflow dùng chung. Service và các chiến lược phân công chỉ inject interface này; HQL
 * động nằm trong fragment {@link WorkflowQueryOperations}, EntityManager do implementation giữ.
 */
public interface WorkflowJpaSupport extends Repository<Workflow, Long>, WorkflowQueryOperations {}

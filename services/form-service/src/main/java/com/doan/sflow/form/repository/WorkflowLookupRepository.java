package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.Workflow;
import com.doan.sflow.domain.entity.WorkflowStep;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkflowLookupRepository extends JpaRepository<Workflow, Long> {

  @Query(
      """
      select new map(
        s.id as stepId,
        s.stepOrder as stepOrder,
        s.name as stepName,
        w.id as workflowId,
        w.name as workflowName,
        s.conditions as conditions
      )
      from WorkflowStep s join s.workflow w
      order by w.id, s.stepOrder, s.id
      """)
  List<Map<String, Object>> findAllStepReferences();

  @Modifying
  @Query("update Workflow w set w.formId = null where w.formId = :formId")
  void clearFormLink(@Param("formId") Long formId);

  @Modifying
  @Query("update Workflow w set w.formId = null where w.formId = :formId and w.id <> :workflowId")
  void clearFormLinkOnOtherWorkflows(
      @Param("formId") Long formId, @Param("workflowId") Long workflowId);

  @Modifying
  @Query("update Workflow w set w.formId = :formId where w.id = :workflowId")
  void setFormLink(@Param("formId") Long formId, @Param("workflowId") Long workflowId);
}

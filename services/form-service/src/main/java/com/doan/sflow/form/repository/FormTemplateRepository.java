package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FormTemplateRepository extends JpaRepository<FormTemplate, Long> {

  boolean existsByFormCode(String formCode);

  Optional<FormTemplate> findFirstByFormCodeAndStatusOrderByVersionDescIdDesc(
      String formCode, String status);

  List<FormTemplate> findByCategoryIdAndStatus(Long categoryId, String status);

  @Query("select coalesce(max(f.version), 0) from FormTemplate f where f.formCode = :formCode")
  Long findMaxVersion(@Param("formCode") String formCode);

  @Query("select f.id from FormTemplate f where f.formCode = :formCode order by f.version desc, f.id desc")
  List<Long> findIdsByFormCodeOrderByVersion(@Param("formCode") String formCode);

  @Query("select count(f) from FormTemplate f where f.id = :id and f.workflow is not null")
  long countLinkedById(@Param("id") Long id);

  @Query("select count(f) > 0 from FormTemplate f where f.workflow.id = :workflowId and f.id <> :formId")
  boolean existsOtherFormWithWorkflow(
      @Param("workflowId") Long workflowId, @Param("formId") Long formId);

  @Query("select count(f) > 0 from FormTemplate f where f.formCode = :formCode and f.status = 'PUBLISHED' and f.id <> :formId")
  boolean existsOtherPublishedWithCode(
      @Param("formCode") String formCode, @Param("formId") Long formId);

  @Modifying
  @Query("update FormTemplate f set f.workflow = null where f.workflow.id = :workflowId")
  void clearWorkflowLink(@Param("workflowId") Long workflowId);

  @Modifying
  @Query(
      """
      update FormTemplate f set f.status = 'ARCHIVED', f.archiveReason = 'SUPERSEDED',
          f.archivedAt = :now, f.updatedAt = :now
      where f.formCode = :formCode and f.status = 'PUBLISHED' and f.id <> :formId
      """)
  void supersedePublishedForms(
      @Param("formCode") String formCode,
      @Param("formId") Long formId,
      @Param("now") java.time.OffsetDateTime now);
}

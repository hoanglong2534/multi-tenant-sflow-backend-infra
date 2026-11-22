package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormVersion;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FormVersionRepository extends JpaRepository<FormVersion, Long> {

  List<FormVersion> findByFormIdOrderByVersionNumberDesc(Long formId);

  void deleteByFormId(Long formId);

  @Query(
      """
      select new map(
        v.id as id,
        v.versionNumber as version,
        f.status as status,
        f.archiveReason as archiveReason,
        w.name as workflowName,
        coalesce(v.publishedAt, f.createdAt) as createdAt,
        v.publishedBy as publishedBy,
        u.fullName as publishedByName,
        v.fieldsSnapshot as fieldsSnapshot
      )
      from FormVersion v
      join v.form f
      left join Workflow w on w.id = f.workflow.id
      left join User u on u.id = v.publishedBy
      where f.formCode = :formCode
      order by v.versionNumber desc
      """)
  List<Map<String, Object>> findVersionRows(@Param("formCode") String formCode);

  @Query(
      """
      select v.fieldsSnapshot from FormVersion v join v.form f
      where f.formCode = :formCode and v.versionNumber = :version
      order by v.id desc
      """)
  List<String> findSnapshots(@Param("formCode") String formCode, @Param("version") Integer version);

  @Query(
      """
      select v.versionNumber from FormVersion v join v.form f
      where v.id = :versionId and f.formCode = :formCode
      """)
  Optional<Integer> findVersionNumber(
      @Param("versionId") Long versionId, @Param("formCode") String formCode);
}

package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormField;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FormFieldRepository extends JpaRepository<FormField, Long> {

  List<FormField> findByFormIdOrderBySortOrderAscIdAsc(Long formId);

  List<FormField> findByFormId(Long formId);

  @Query("select f.fieldKey from FormField f where f.form.id = :formId")
  List<String> findFieldKeyByFormId(@Param("formId") Long formId);

  void deleteByFormId(Long formId);

  @Query(
      """
      select new map(
        f.id as id,
        f.fieldKey as fieldKey,
        f.fieldType as fieldType,
        f.label as label,
        f.label as fieldLabel,
        f.required as required,
        f.required as isRequired,
        f.sortOrder as sortOrder,
        f.placeholder as placeholder,
        f.helpText as helpText,
        f.defaultValue as defaultValue,
        f.validationRules as validationRules,
        f.validationRules as validation,
        f.options as options
      )
      from FormField f where f.form.id = :formId order by f.sortOrder, f.id
      """)
  List<java.util.Map<String, Object>> findFieldRows(@Param("formId") Long formId);

  @Modifying
  @Query(
      """
      insert into FormField(form, fieldKey, fieldType, label, required, sortOrder,
          validationRules, options, placeholder, helpText, defaultValue)
      select f, ff.fieldKey, ff.fieldType, ff.label, ff.required, ff.sortOrder,
          ff.validationRules, ff.options, ff.placeholder, ff.helpText, ff.defaultValue
      from FormField ff, FormTemplate f
      where ff.form.id = :sourceFormId and f.id = :targetFormId
      """)
  void copyFields(
      @Param("sourceFormId") Long sourceFormId, @Param("targetFormId") Long targetFormId);
}

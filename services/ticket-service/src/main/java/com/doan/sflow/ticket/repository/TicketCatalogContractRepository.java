package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.FormTemplate;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;

public interface TicketCatalogContractRepository extends Repository<FormTemplate, Long> {

  @Query("select count(t) from Ticket t where t.status<>'DRAFT' and t.submittedAt>=?1")
  Long countTicketsSince(OffsetDateTime start);

  @Query("""
      select new map(f.id as id,f.formCode as formCode,f.name as formName,f.description as
      description,f.currentVersion as version,f.category.id as categoryId,fc.name as categoryName)
      from FormTemplate f left join FormCategory fc on fc.id=f.category.id where f.id=?1 and
      f.status='PUBLISHED' and exists(select 1 from Workflow w where f.workflow.id=w.id and
      w.status='PUBLISHED') limit 1
      """)
  Map<String, Object> findCatalogForm(long formId);

  @Query("""
      select new map(f.id as id,f.fieldKey as field_key,f.label as label,f.fieldType as
      field_type,f.required as required,f.validationRules as validation_rules,f.options as options)
      from FormField f where f.form.id=?1 order by f.sortOrder,f.id
      """)
  List<Map<String, Object>> findFormFields(long formId);

  @Query("""
      select new map(u.id as id,u.fullName as fullName,u.avatarUrl as avatarUrl,d.name as
      departmentName,p.name as positionName) from User u left join Department d on
      d.id=u.department.id left join Position p on p.id=u.position.id where u.id=?1 limit 1
      """)
  Map<String, Object> findRequester(long actor);

  @Query("""
      select new map(f.id as id,f.formCode as formCode,f.name as formName,f.description as
      description,f.category.id as categoryId,fc.name as categoryName,f.currentVersion as
      version,(select count(ff) from FormField ff where ff.form.id=f.id) as fieldCount,(select
      coalesce(sum(case ff.fieldType when 'TEXT' then 0.3 when 'TEXTAREA' then 1.0 when 'NUMBER'
      then 0.2 when 'DATE' then 0.3 when 'SELECT' then 0.2 when 'CHECKBOX' then 0.2 when 'FILE'
      then 1.0 else 0 end),0) from FormField ff where ff.form.id=f.id) as estimatedMinutes,(select
      count(t) from Ticket t where t.formId=f.id and t.submitterId=?1 and t.status<>'DRAFT') as
      myTicketCount) from FormTemplate f left join FormCategory fc on fc.id=f.category.id where
      f.status='PUBLISHED' and exists(select 1 from Workflow w where f.workflow.id=w.id and
      w.status='PUBLISHED') and (?2 is null or lower(f.name) like cast(?2 as String) or lower(f.description) like cast(?2 as String)) and (?3 is null or f.category.id=?3) order by f.name,f.id
      """)
  List<Map<String, Object>> findCatalogForms(long actor, String pattern, Long categoryId);
}

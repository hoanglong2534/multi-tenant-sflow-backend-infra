package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.TicketAttachment;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

public interface TicketAttachmentContractRepository extends JpaRepository<TicketAttachment, Long> {

  @Query("select coalesce(sum(a.fileSize),0) from TicketAttachment a")
  Long sumAttachmentBytes();

  @Query("""
      select new map(f.fieldType as field_type,f.validationRules as validation_rules) from
      FormField f where f.form.id=?1 and f.fieldKey=?2
      """)
  List<Map<String, Object>> findAttachmentFields(Object form_id, String fieldKey);

}

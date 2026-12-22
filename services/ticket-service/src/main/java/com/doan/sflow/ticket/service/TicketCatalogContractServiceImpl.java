package com.doan.sflow.ticket.service;

import com.doan.sflow.master.dto.TenantPlan;
import com.doan.sflow.master.repository.TenantPlanRepository;
import com.doan.sflow.ticket.repository.*;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.doan.sflow.ticket.service.TicketListSupport.*;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class TicketCatalogContractServiceImpl implements TicketCatalogContractService {
  private final TicketCatalogContractRepository catalogRepository;
  private final TicketContractRepository ticketRepository;

  private final ObjectMapper mapper;
  private final TenantPlanRepository tenantPlans;

  public List<Map<String, Object>> formCatalog(long actor, String query, Long categoryId) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_CREATE", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    String pattern = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
    List<Map<String, Object>> forms = catalogRepository.findCatalogForms(actor, pattern, categoryId);
    for (Map<String, Object> form : forms) {
      Object estimate = form.get("estimatedMinutes");
      int minutes = estimate instanceof Number n ? (int) Math.ceil(n.doubleValue()) : 0;
      form.put("estimatedMinutes", Math.max(1, minutes));
    }
    Map<Object, Map<String, Object>> groups = new LinkedHashMap<>();
    for (Map<String, Object> form : forms) {
      Object id = form.remove("categoryId"), name = form.remove("categoryName");
      Map<String, Object> category = null;
      if (id != null) {
        category = new LinkedHashMap<>();
        category.put("id", id);
        category.put("categoryName", name);
        category.put("icon", null);
      }
      final Map<String, Object> categoryValue = category;
      String key = Objects.toString(id, "uncategorized");
      Map<String, Object> group = groups.computeIfAbsent(key, ignored -> {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("category", categoryValue);
        value.put("forms", new ArrayList<Map<String, Object>>());
        return value;
      });
      ((List<Map<String, Object>>) group.get("forms")).add(form);
    }
    return new ArrayList<>(groups.values());
  }

  public Map<String, Object> ticketQuota() {
    String tenantCode = com.doan.sflow.tenancy.TenantContext.current();
    // Gói và hạn mức lấy qua repository master; số vé dùng lấy trong DB tenant.
    TenantPlan plan = tenantPlans.findByTenantCode(tenantCode);
    long used = catalogRepository.countTicketsSince(monthStartUtc());
    Map<String, Object> quota = new LinkedHashMap<>();
    quota.put("packageName", plan.getPackageName());
    quota.put("limit", plan.getMaxTicketsPerMonth());
    quota.put("used", used);
    quota.put("month", ticketRepository.currentDate().format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM")));
    return quota;
  }

  public Map<String, Object> formCatalogDetail(long formId, long actor) {
    if (!Boolean.TRUE.equals(ticketRepository.hasPermission("TICKET_CREATE", actor)))
      throw error("MSG-30", "Thiếu quyền TICKET_CREATE", HttpStatus.FORBIDDEN);
    Map<String, Object> form =
        requireRow(
            catalogRepository.findCatalogForm(formId));
    Object categoryId = form.remove("categoryId");
    Object categoryName = form.remove("categoryName");
    form.put(
        "category",
        categoryId == null ? null : Map.of("id", categoryId, "categoryName", categoryName));
    form.put("fields", frontendFormFields(formId));
    form.put("requester", requester(actor));
    return form;
  }

  public List<Map<String, Object>> frontendFormFields(long formId) {
    List<Map<String, Object>> fields = catalogRepository.findFormFields(formId);
    for (Map<String, Object> field : fields) {
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("id", field.get("id"));
      result.put("fieldKey", field.get("field_key"));
      result.put("fieldLabel", field.get("label"));
      result.put("fieldType", field.get("field_type"));
      result.put("placeholder", null);
      result.put("helpText", null);
      result.put("defaultValue", null);
      Object options = decodeJson(mapper, field.get("options"));
      result.put("options", options instanceof List<?> values ? values : null);
      Map<String, Object> validation = new LinkedHashMap<>();
      validation.put("isRequired", Boolean.TRUE.equals(field.get("required")));
      for (String key : List.of("minLength", "maxLength", "minValue", "maxValue", "customPattern", "allowedExtensions", "maxSizeMb", "errorMessage")) validation.put(key, null);
      Object rules = decodeJson(mapper, field.get("validation_rules"));
      if (rules instanceof Map<?, ?> values) values.forEach((key, value) -> {
        if (key != null && validation.containsKey(key.toString()) && !"isRequired".equals(key.toString()))
          validation.put(key.toString(), value);
      });
      result.put("validation", validation);
      field.clear();
      field.putAll(result);
    }
    return fields;
  }

  public Map<String, Object> requester(long actor) {
    return requireRow(
        catalogRepository.findRequester(actor));
  }

  private OffsetDateTime monthStartUtc() {
    return ticketRepository.currentDate().withDayOfMonth(1).atStartOfDay().atOffset(ZoneOffset.ofHours(7));
  }
}

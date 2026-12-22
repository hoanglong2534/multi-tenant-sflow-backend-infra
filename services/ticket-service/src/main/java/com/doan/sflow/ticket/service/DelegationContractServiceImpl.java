package com.doan.sflow.ticket.service;

import com.doan.sflow.domain.entity.Delegation;
import com.doan.sflow.domain.entity.Notification;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.ticket.repository.DelegationContractRepository;
import com.doan.sflow.ticket.repository.NotificationContractRepository;
import com.doan.sflow.ticket.repository.TicketContractRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DelegationContractServiceImpl implements DelegationContractService {

  private static final ZoneOffset VN_OFFSET = ZoneOffset.ofHours(7);

  private final DelegationContractRepository delegationRepository;
  private final TicketContractRepository ticketRepository;
  private final NotificationContractRepository notifications;

  public List<Map<String, Object>> list(long actor, String state) {
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED").contains(state)) {
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    List<Map<String, Object>> rows =
        delegationRepository.findDelegations(actor);
    LocalDate today = currentDate();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      String computed = stateOf(Objects.toString(row.get("status"), ""),
          (LocalDate) row.get("fromDate"), (LocalDate) row.get("toDate"), today, false);
      row.put("state", computed);
      row.remove("status");
      row.remove("delegatorId");
      if (state != null && !state.equals(computed)) continue;
      Long fromId = ((Number) row.get("toUserId")).longValue();
      Long ownerId = actor;
      LocalDate from = (LocalDate) row.get("fromDate");
      LocalDate to = (LocalDate) row.get("toDate");
      row.put(
          "delegatedStepCount",
          delegationRepository.countDelegatedSteps(ownerId, fromId, vnStart(from), vnStart(to.plusDays(1))));
      result.add(row);
    }
    return result;
  }

  public Map<String, Object> overview(long actor, String state) {
    Long allowed =
        delegationRepository.countDelegationOverview(actor);
    if (allowed == null || allowed == 0)
      throw error("MSG-30", "Thiếu quyền DELEGATION_MANAGE", HttpStatus.FORBIDDEN);
    if (state != null && !Set.of("UPCOMING", "ACTIVE", "ENDED", "CANCELLED").contains(state))
      throw error("MSG-58", "state không hợp lệ", HttpStatus.BAD_REQUEST);
    return Map.of(
        "given",
        overviewRows(actor, state, true),
        "received",
        overviewRows(actor, state, false));
  }

  private List<Map<String, Object>> overviewRows(long actor, String state, boolean given) {
    List<Map<String, Object>> rows = given ? delegationRepository.findGiven(actor)
        : delegationRepository.findReceived(actor, currentDate());
    LocalDate today = currentDate();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      String computed =
          stateOf(Objects.toString(row.get("status"), ""),
              (LocalDate) row.get("fromDate"), (LocalDate) row.get("toDate"), today, true);
      row.put("state", computed);
      row.remove("status");
      if (state != null && !state.equals(computed)) continue;
      long ownerId = ((Number) row.get("fromId")).longValue();
      long delegateId = ((Number) row.get("toId")).longValue();
      row.put(
          "delegatedStepCount",
          delegationRepository.countDelegatedActions(ownerId, delegateId, vnStart((LocalDate) row.get("fromDate")), vnStart(((LocalDate) row.get("toDate")).plusDays(1))));
      result.add(toOverviewRow(row));
    }
    return result;
  }

  private String stateOf(
      String status, LocalDate from, LocalDate to, LocalDate today, boolean overview) {
    if (overview && "CANCELLED".equals(status)) return "CANCELLED";
    if (!overview && !"ACTIVE".equals(status)) return "ENDED";
    if (from.isAfter(today)) return "UPCOMING";
    if (to.isBefore(today)) return "ENDED";
    return "ACTIVE";
  }

  private Map<String, Object> toOverviewRow(Map<String, Object> source) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", source.get("id"));
    row.put("fromUser", person(source.get("fromId"), source.get("fromName"), source.get("fromAvatar")));
    row.put("toUser", person(source.get("toId"), source.get("toName"), source.get("toAvatar")));
    row.put("toUserLocked", !"ACTIVE".equals(source.get("toStatus")));
    row.put("fromDate", source.get("fromDate"));
    row.put("toDate", source.get("toDate"));
    row.put("reason", source.get("reason"));
    row.put("state", source.get("state"));
    row.put("delegatedStepCount", source.get("delegatedStepCount"));
    row.put("createdAt", source.get("createdAt"));
    return row;
  }

  private Map<String, Object> person(Object id, Object name, Object avatar) {
    Map<String, Object> person = new LinkedHashMap<>();
    person.put("id", id);
    person.put("fullName", name);
    person.put("avatarUrl", avatar);
    return person;
  }

  public List<Map<String, Object>> candidates(long actor, String query) {
    String like = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
    return delegationRepository.findCandidates(actor, like);
  }

  @Transactional
  public Map<String, Object> create(long actor, Map<String, Object> input) {
    long target = number(input.get("toUserId"), "toUserId");
    LocalDate from = parseDate(input.get("fromDate"));
    LocalDate to = parseDate(input.get("toDate"));
    validate(actor, target, from, to, null);
    String reason = Objects.toString(input.get("reason"), null);
    Delegation entity =
        Delegation.builder()
            .delegatorId(actor)
            .delegateId(target)
            .startDate(from)
            .endDate(to)
            .status("ACTIVE")
            .reason(reason)
            .createdAt(OffsetDateTime.now())
            .build();
    delegationRepository.saveAndFlush(entity);
    notifications.saveAndFlush(
        Notification.builder()
            .userId(target)
            .type("DELEGATION_RECEIVED")
            .title("Bạn được ủy quyền xử lý công việc")
            .body(reason == null ? "Bạn vừa nhận một ủy quyền mới." : reason)
            .referenceType("DELEGATION")
            .referenceId(entity.getId())
            .isRead(false)
            .createdAt(OffsetDateTime.now())
            .build());
    return get(entity.getId(), actor);
  }

  @Transactional
  public Map<String, Object> update(long id, long actor, Map<String, Object> input) {
    Map<String, Object> old = get(id, actor);
    LocalDate from =
        input.containsKey("fromDate")
            ? parseDate(input.get("fromDate"))
            : toDate(old.get("fromDate"));
    LocalDate to =
        input.containsKey("toDate") ? parseDate(input.get("toDate")) : toDate(old.get("toDate"));
    long target = ((Number) old.get("toUserId")).longValue();
    validate(actor, target, from, to, id);
    Delegation entity = delegationRepository.findById(id).orElse(null);
    if ("ACTIVE".equals(entity.getStatus())) {
      entity.setStartDate(from);
      entity.setEndDate(to);
      entity.setReason(Objects.toString(input.getOrDefault("reason", old.get("reason")), null));
    }
    return get(id, actor);
  }

  @Transactional
  public Map<String, Object> cancel(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"ACTIVE".equals(row.get("state")))
      throw error("MSG-34", "Chỉ có thể hủy ủy quyền đang hiệu lực", HttpStatus.CONFLICT);
    Delegation entity = delegationRepository.findById(id).orElse(null);
    entity.setStatus("CANCELLED");
    long owner = ((Number) row.get("delegatorId")).longValue();
    long delegate = ((Number) row.get("toUserId")).longValue();
    delegationRepository.restoreDelegatedSteps(OffsetDateTime.now(), owner, delegate);
    return get(id, actor);
  }

  @Transactional
  public void delete(long id, long actor) {
    Map<String, Object> row = get(id, actor);
    if (!"UPCOMING".equals(row.get("state")))
      throw error("MSG-34", "Chỉ xóa được ủy quyền sắp tới", HttpStatus.CONFLICT);
    Long used =
        delegationRepository.countStepsForDelegation(row.get("delegatorId"), row.get("toUserId"));
    if (used != null && used > 0)
      throw error("MSG-34", "Ủy quyền đã phát sinh bước xử lý", HttpStatus.CONFLICT);
    delegationRepository.deleteById(id);
  }

  private Map<String, Object> get(long id, long actor) {
    Map<String, Object> row =
        delegationRepository.findDelegation(id, actor);
    if (row == null) throw error("MSG-32", "Không tìm thấy ủy quyền", HttpStatus.NOT_FOUND);
    String status = Objects.toString(row.get("status"), "");
    LocalDate from = (LocalDate) row.get("fromDate");
    LocalDate to = (LocalDate) row.get("toDate");
    row.put("state", stateOf(status, from, to, currentDate(), false));
    return row;
  }

  private void validate(long actor, long target, LocalDate from, LocalDate to, Long exceptId) {
    if (target == actor)
      throw error("MSG-106", "Không thể tự ủy quyền cho chính mình", HttpStatus.BAD_REQUEST);
    if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > 364)
      throw error(
          "MSG-107", "Khoảng ngày ủy quyền không hợp lệ (tối đa 365 ngày)", HttpStatus.BAD_REQUEST);
    if (exceptId == null && from.isBefore(currentDate()))
      throw error("MSG-107", "Ngày bắt đầu không được ở quá khứ", HttpStatus.BAD_REQUEST);
    Boolean active =
        delegationRepository.isEligibleDelegate(target);
    if (!Boolean.TRUE.equals(active))
      throw error(
          "MSG-58",
          "Người được uỷ quyền phải đang hoạt động và có quyền xử lý bước",
          HttpStatus.BAD_REQUEST);
    Long overlap = delegationRepository.countOverlaps(actor, from, to, exceptId);
    if (overlap != null && overlap > 0)
      throw error(
          "MSG-108", "Khoảng ngày chồng lấn với một ủy quyền khác", HttpStatus.UNPROCESSABLE_ENTITY);
    if (hasCycle(actor, target, from, to, exceptId))
      throw error("MSG-109", "Ủy quyền tạo thành vòng lặp", HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private boolean hasCycle(long actor, long target, LocalDate from, LocalDate to, Long exceptId) {
    // CTE cũ đi từ người nhận (target) theo chiều ủy quyền và tìm người uỷ quyền (actor):
    // actor -> target chỉ tạo vòng khi target đã có đường đi ngược lại tới actor.
    ArrayDeque<List<Long>> paths = new ArrayDeque<>();
    paths.addLast(List.of(target));
    while (!paths.isEmpty()) {
      List<Long> path = paths.removeFirst();
      if (path.size() >= 64) continue;
      long current = path.getLast();
      for (Long id : delegationRepository.findActiveDelegates(current, from, to, exceptId)) {
        if (id == null || path.contains(id)) continue;
        if (id.longValue() == actor) return true;
        List<Long> extended = new ArrayList<>(path);
        extended.add(id);
        paths.addLast(extended);
      }
    }
    return false;
  }

  private LocalDate currentDate() {
    return ticketRepository.currentDate();
  }

  private static OffsetDateTime vnStart(LocalDate date) {
    return date.atStartOfDay().atOffset(VN_OFFSET);
  }

  private long number(Object value, String field) {
    if (value instanceof Number n) return n.longValue();
    throw error("MSG-58", field + " phải là số", HttpStatus.BAD_REQUEST);
  }

  private LocalDate parseDate(Object value) {
    if (value == null) throw error("MSG-107", "Thiếu ngày ủy quyền", HttpStatus.BAD_REQUEST);
    try {
      return LocalDate.parse(value.toString());
    } catch (RuntimeException ex) {
      throw error("MSG-107", "Ngày phải theo định dạng yyyy-MM-dd", HttpStatus.BAD_REQUEST);
    }
  }

  private LocalDate toDate(Object value) {
    if (value instanceof java.sql.Date date) return date.toLocalDate();
    if (value instanceof LocalDate date) return date;
    return LocalDate.parse(value.toString());
  }

  private BusinessException error(String code, String message, HttpStatus status) {
    return new BusinessException(code, message, status);
  }
}

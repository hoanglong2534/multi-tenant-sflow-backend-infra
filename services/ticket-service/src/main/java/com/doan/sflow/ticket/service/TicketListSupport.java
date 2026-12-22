package com.doan.sflow.ticket.service;

import org.springframework.http.HttpStatus;
import com.doan.sflow.exception.BusinessException;
import tools.jackson.databind.ObjectMapper;
import com.doan.sflow.domain.entity.*;
import java.nio.file.*;
import java.util.*;

final class TicketListSupport {
  private TicketListSupport() {}

  @SuppressWarnings("unchecked")
  static List<List<?>> table(Map<String, Object> report, String key, String... columns) {
    return table((List<Map<String, Object>>) report.get(key), columns);
  }

  static List<List<?>> table(List<Map<String, Object>> rows, String... columns) {
    List<List<?>> result = new ArrayList<>();
    result.add(Arrays.asList(columns));
    for (Map<String, Object> row : rows) {
      List<Object> values = new ArrayList<>();
      for (String col : columns) values.add(row.get(col));
      result.add(values);
    }
    return result;
  }

  static List<Long> parseIds(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    return Arrays.stream(raw.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(Long::valueOf)
        .distinct()
        .toList();
  }

  static long idOf(Object value) {
    return value instanceof Number n ? n.longValue() : 0L;
  }

  static int compareValues(Object left, Object right, String direction) {
    // SQL cũ dùng orderClause: null luôn xếp cuối, kể cả khi sort desc.
    if (left == null && right == null) return 0;
    if (left == null) return 1;
    if (right == null) return -1;
    int result;
    if (left instanceof Comparable<?> l && right instanceof Comparable<?> r) {
      result = ((Comparable<Object>) l).compareTo((Object) r);
    } else result = Objects.toString(left).compareTo(Objects.toString(right));
    return "desc".equals(direction) ? -result : result;
  }

  static Object person(Object id, Object name, Object avatar) {
    if (id == null) return null;
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", id);
    result.put("fullName", name);
    result.put("avatarUrl", avatar);
    return result;
  }

  static String overdue(Object dueValue, Object startedValue) {
    java.time.Instant due = instant(dueValue);
    if (due == null) return null;
    java.time.Instant now = java.time.Instant.now();
    if (due.isBefore(now)) return "OVERDUE";
    java.time.Instant started = instant(startedValue);
    if (started != null && now.isAfter(started.plusMillis(Math.max(1, java.time.Duration.between(started, due).toMillis() * 3 / 4)))) return "NEAR";
    return null;
  }

  static java.time.Instant instant(Object value) {
    if (value == null) return null;
    if (value instanceof java.time.OffsetDateTime d) return d.toInstant();
    if (value instanceof java.sql.Timestamp d) return d.toInstant();
    try { return java.time.OffsetDateTime.parse(value.toString()).toInstant(); }
    catch (Exception ignored) { return null; }
  }

  static Map<String, Object> requireRow(Map<String, Object> row) {
    // Repository proxy của Spring Data đổi null thành Map rỗng, nên phải kiểm tra cả hai.
    // Trả MSG-32/404 thay vì 200 với object thiếu khoá (RAG không parse được FormStructure).
    if (row == null || row.isEmpty())
      throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return row;
  }

  static Object decodeJson(ObjectMapper mapper, Object raw) {
    if (raw == null) return Map.of();
    if (raw instanceof Map<?, ?> || raw instanceof List<?>) return raw;
    // BE-88: jsonb columns may arrive as PGobject; toString() is usually the JSON value,
    // but handle getValue() explicitly to avoid silent parse failures that drop field rules.
    if (raw.getClass().getName().equals("org.postgresql.util.PGobject")) {
      try {
        Object value = raw.getClass().getMethod("getValue").invoke(raw);
        raw = value == null ? "" : value;
      } catch (Exception ignored) {
        // fall through to toString()
      }
    }
    String text = raw instanceof String s ? s : raw.toString();
    try { return mapper.readValue(text, Object.class); }
    catch (Exception ignored) { return Map.of(); }
  }

  static String priority(Object raw) {
    String value = Objects.toString(raw, "NORMAL").toUpperCase(Locale.ROOT);
    if (!Set.of("LOW", "NORMAL", "HIGH", "URGENT").contains(value))
      throw error("MSG-58", "priority không hợp lệ", HttpStatus.BAD_REQUEST);
    return value;
  }

  static BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }
}

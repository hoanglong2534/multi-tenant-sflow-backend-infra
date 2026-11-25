package com.doan.sflow.util;

import java.util.List;
import java.util.Map;

/** Trích một hàng duy nhất từ kết quả truy vấn cho các repository custom sau khi chuyển JPA. */
public final class QueryResultSupport {

  private QueryResultSupport() {}

  /**
   * Trả {@code null} khi không có hàng. Spring Data có thể trả một {@link Map} rỗng thay vì
   * {@code null} cho projection {@code new map(...)}, nên cả hai trường hợp đều được coi là
   * "không tìm thấy" để caller trả 404 thay vì 200 object rỗng hoặc 500.
   */
  public static Map<String, Object> firstRow(List<Map<String, Object>> rows) {
    if (rows == null || rows.isEmpty()) return null;
    Map<String, Object> first = rows.getFirst();
    return first == null || first.isEmpty() ? null : first;
  }
}

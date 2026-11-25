package com.doan.sflow.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** BE-103: không có hàng thì phải trả null, kể cả khi proxy Spring Data trả Map rỗng. */
class QueryResultSupportTest {

  @Test
  void danhSachRongTraNull() {
    assertThat(QueryResultSupport.firstRow(List.of())).isNull();
    assertThat(QueryResultSupport.firstRow(null)).isNull();
  }

  @Test
  void proxyTraMapRongTraNull() {
    assertThat(QueryResultSupport.firstRow(List.of(Map.of()))).isNull();
  }

  @Test
  void coMotHangTraHangDauTien() {
    Map<String, Object> row = Map.of("id", 1L, "name", "Mẫu thử");

    assertThat(QueryResultSupport.firstRow(List.of(row, Map.of("id", 2L)))).isEqualTo(row);
  }
}

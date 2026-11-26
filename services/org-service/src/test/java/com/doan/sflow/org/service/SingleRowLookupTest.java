package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.doan.sflow.master.repository.MasterQueryRepository;
import com.doan.sflow.org.repository.OrgMasterRepository;
import com.doan.sflow.util.QueryResultSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** BE-103: Spring Data may yield an empty Map instead of null for an absent single row. */
class SingleRowLookupTest {

  @Test
  void firstRowTreatsEmptyMapAsMissing() {
    assertThat(QueryResultSupport.firstRow(null)).isNull();
    assertThat(QueryResultSupport.firstRow(List.of())).isNull();
    assertThat(QueryResultSupport.firstRow(List.of(Map.of()))).isNull();

    Map<String, Object> row = Map.of("id", 1L);
    assertThat(QueryResultSupport.firstRow(List.of(row))).isSameAs(row);
  }

  @Test
  void datasourceTreatsEmptyProjectionAsAbsent() {
    MasterQueryRepository query = mock(MasterQueryRepository.class);
    when(query.rows(anyString(), eq("qa-test"))).thenReturn(List.of(Map.of()));

    assertThat(new OrgMasterRepository(query).datasource("qa-test")).isEmpty();
  }

  @Test
  void publicInvoiceTreatsEmptyProjectionAsMissing() {
    MasterQueryRepository query = mock(MasterQueryRepository.class);
    when(query.rows(anyString(), eq("INV-MISSING"))).thenReturn(List.of(Map.of()));

    assertThat(new OrgMasterRepository(query).publicInvoice("INV-MISSING")).isNull();
  }
}

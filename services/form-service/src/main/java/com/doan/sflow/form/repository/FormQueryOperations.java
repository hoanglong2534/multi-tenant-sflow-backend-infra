package com.doan.sflow.form.repository;

import java.util.List;
import java.util.Map;

/** Truy vấn tenant của form: service không thấy HQL hay EntityManager. */
public interface FormQueryOperations {

  List<Map<String, Object>> findRows(FormListFilter filter);

  long countRows(FormListFilter filter);

  /** Trả về null khi không có dòng; service tự quyết định lỗi MSG-32. */
  Map<String, Object> findRow(long id);
}

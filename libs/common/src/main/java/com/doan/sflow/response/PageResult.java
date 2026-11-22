package com.doan.sflow.response;

import java.util.List;
import lombok.Getter;

/** Kết quả phân trang có kiểu rõ ràng: service trả về, controller đọc trực tiếp không ép kiểu. */
@Getter
public class PageResult<T> {
  private final List<T> data;
  private final PageMeta meta;

  public PageResult(List<T> data, PageMeta meta) {
    this.data = data;
    this.meta = meta;
  }

  public static <T> PageResult<T> of(List<T> data, PageMeta meta) {
    return new PageResult<>(data, meta);
  }
}

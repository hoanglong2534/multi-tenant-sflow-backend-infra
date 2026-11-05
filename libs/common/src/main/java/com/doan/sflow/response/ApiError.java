package com.doan.sflow.response;

import java.util.List;
import java.util.Collections;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiError {

  private String code; // Mã MSG-* (ví dụ: MSG-10, MSG-58, MSG-32)
  private String message; // Thông báo lỗi chi tiết
  @Builder.Default
  private List<FieldErrorDetail> fields = Collections.emptyList(); // Danh sách trường bị lỗi khi validate form
  private String reference; // Mã tham chiếu lỗi 8 ký tự khi gặp 500
  private String action;
}

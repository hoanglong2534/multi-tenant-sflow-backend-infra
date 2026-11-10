package com.doan.sflow.exception;

import lombok.Data;
import org.springframework.http.HttpStatus;
import java.util.List;
import com.doan.sflow.response.FieldErrorDetail;

@Data
public class BusinessException extends RuntimeException {

  private final String code;
  private final HttpStatus status;
  private final List<FieldErrorDetail> fields;
  private final String action;

  // Khi ném lỗi nghiệp vụ mặc định (HTTP 422 - Unprocessable Entity)
  public BusinessException(String code, String message) {
    super(message);
    this.code = code;
    this.status = HttpStatus.UNPROCESSABLE_ENTITY;
    this.fields = List.of();
    this.action = null;
  }

  // Khi muốn chỉ định mã HTTP khác (ví dụ: 400, 404, 403)
  public BusinessException(String code, String message, HttpStatus status) {
    super(message);
    this.code = code;
    this.status = status;
    this.fields = List.of();
    this.action = null;
  }

  public BusinessException(String code, String message, HttpStatus status, List<FieldErrorDetail> fields) {
    super(message);
    this.code = code;
    this.status = status;
    this.fields = fields == null ? List.of() : List.copyOf(fields);
    this.action = null;
  }

  public BusinessException(String code, String message, HttpStatus status, List<FieldErrorDetail> fields, String action) {
    super(message);
    this.code = code;
    this.status = status;
    this.fields = fields == null ? List.of() : List.copyOf(fields);
    this.action = action;
  }
}

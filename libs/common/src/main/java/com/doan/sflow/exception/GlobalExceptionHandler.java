package com.doan.sflow.exception;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.FieldErrorDetail;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.MDC;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import java.time.format.DateTimeParseException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
    log.warn("Business Exception [{}]: {}", ex.getCode(), ex.getMessage());
    ApiError error = ApiError.builder().code(ex.getCode()).message(ex.getMessage())
        .fields(List.of()).action(ex.getStatus().value() == 422 || ex.getStatus().value() == 429
            ? "Kiểm tra thông tin và thử lại." : null).build();
    ResponseEntity.BodyBuilder response = ResponseEntity.status(ex.getStatus());
    if (ex.getStatus() == HttpStatus.TOO_MANY_REQUESTS) response.header("Retry-After", "600");
    return response.body(ApiResponse.fail(error));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    ApiError error = ApiError.builder().code("MSG-58").message("Tham số " + ex.getName() + " không hợp lệ")
        .fields(List.of(FieldErrorDetail.builder().key(ex.getName()).message("Giá trị không đúng định dạng").build())).build();
    return ResponseEntity.badRequest().body(ApiResponse.fail(error));
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(OptimisticLockingFailureException ex) {
    ApiError error = ApiError.builder().code("MSG-61").message("Dữ liệu vừa được thay đổi. Hãy tải lại rồi thử lại.").build();
    return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(error));
  }

  @ExceptionHandler({NumberFormatException.class, DateTimeParseException.class})
  public ResponseEntity<ApiResponse<Void>> handleInvalidParameter(RuntimeException ex) {
    ApiError error = ApiError.builder().code("MSG-58").message("Tham số yêu cầu không hợp lệ").build();
    return ResponseEntity.badRequest().body(ApiResponse.fail(error));
  }

  // 2. Bắt lỗi Validate Form (@Valid thất bại - HTTP 400 - MSG-58)
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiResponse<Void>> handleValidationException(
      MethodArgumentNotValidException ex) {
    List<FieldErrorDetail> fieldErrors = new ArrayList<>();
    for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
      fieldErrors.add(
          FieldErrorDetail.builder()
              .key(fieldError.getField())
              .message(fieldError.getDefaultMessage())
              .build());
    }
    ApiError error =
        ApiError.builder()
            .code("MSG-58")
            .message("Dữ liệu đầu vào không hợp lệ")
            .fields(fieldErrors)
            .build();
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.fail(error));
  }

  // 3. Bắt lỗi sập không lường trước (HTTP 500 - MSG-59 kèm mã ref 8 ký tự, giấu chi tiết lỗi)
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex) {
    String referenceCode = MDC.get("requestId");
    if (referenceCode == null) referenceCode = UUID.randomUUID().toString();
    log.error("Internal Server Error [Ref: {}]", referenceCode, ex);
    ApiError error =
        ApiError.builder()
            .code("MSG-59")
            .message("Đã xảy ra lỗi hệ thống. Vui lòng liên hệ quản trị viên.")
            .reference(referenceCode)
            .build();
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.fail(error));
  }
}

package com.doan.sflow.exception;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.FieldErrorDetail;
import jakarta.persistence.EntityNotFoundException;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  /** Có mặt khi chạy trong service web; trong unit test không có thì dùng mặc định 10 MB. */
  @Autowired(required = false)
  private MultipartProperties multipartProperties;

  /** BE-103: findById(...).orElseThrow() không tham số phải là 404 MSG-32, không phải 500. */
  @ExceptionHandler({NoSuchElementException.class, EntityNotFoundException.class})
  public ResponseEntity<ApiResponse<Void>> handleMissingEntity(RuntimeException ex) {
    MDC.put("errorCode", "MSG-32");
    MDC.put("errorMessage", "Không tìm thấy dữ liệu");
    ApiError error = ApiError.builder().code("MSG-32").message("Không tìm thấy dữ liệu").build();
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(error));
  }

  /**
   * BE-87/BE-88: vượt trần multipart toàn cục là lỗi dữ liệu đầu vào (400 MSG-84), không phải lỗi hệ
   * thống 500. Các trần riêng của từng ô (avatar 2 MB, tệp đính kèm theo cấu hình trường) vẫn do
   * service tương ứng kiểm tra trước khi đọc nội dung tệp.
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
    String maxSize =
        multipartProperties == null || multipartProperties.getMaxFileSize() == null
            ? "10MB"
            : multipartProperties.getMaxFileSize().toMegabytes() + "MB";
    String message = "Tệp tải lên vượt quá cỡ tối đa " + maxSize + ". Vui lòng chọn tệp nhỏ hơn.";
    MDC.put("errorCode", "MSG-84");
    MDC.put("errorMessage", message);
    ApiError error = ApiError.builder().code("MSG-84").message(message).build();
    return ResponseEntity.badRequest().body(ApiResponse.fail(error));
  }

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
    MDC.put("errorCode", ex.getCode());
    MDC.put("errorMessage", ex.getMessage());
    log.warn("API error code={} message={} status={}", ex.getCode(), ex.getMessage(), ex.getStatus().value());
    String action = ex.getAction();
    if (action == null && (ex.getStatus().value() == 422 || ex.getStatus().value() == 429)) {
      action = "Kiểm tra thông tin và thử lại.";
    }
    ApiError error = ApiError.builder().code(ex.getCode()).message(ex.getMessage())
        .fields(ex.getFields()).action(action).build();
    ResponseEntity.BodyBuilder response = ResponseEntity.status(ex.getStatus());
    if (ex.getStatus() == HttpStatus.TOO_MANY_REQUESTS) response.header("Retry-After", "600");
    return response.body(ApiResponse.fail(error));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    MDC.put("errorCode", "MSG-58");
    MDC.put("errorMessage", "Tham số " + ex.getName() + " không hợp lệ");
    ApiError error = ApiError.builder().code("MSG-58").message("Tham số " + ex.getName() + " không hợp lệ")
        .fields(List.of(FieldErrorDetail.builder().key(ex.getName()).message("Giá trị không đúng định dạng").build())).build();
    return ResponseEntity.badRequest().body(ApiResponse.fail(error));
  }

  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(OptimisticLockingFailureException ex) {
    MDC.put("errorCode", "MSG-61");
    MDC.put("errorMessage", "Dữ liệu vừa được thay đổi. Hãy tải lại rồi thử lại.");
    ApiError error = ApiError.builder().code("MSG-61").message("Dữ liệu vừa được thay đổi. Hãy tải lại rồi thử lại.").build();
    return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(error));
  }

  @ExceptionHandler({NumberFormatException.class, DateTimeParseException.class})
  public ResponseEntity<ApiResponse<Void>> handleInvalidParameter(RuntimeException ex) {
    MDC.put("errorCode", "MSG-58");
    MDC.put("errorMessage", "Tham số yêu cầu không hợp lệ");
    ApiError error = ApiError.builder().code("MSG-58").message("Tham số yêu cầu không hợp lệ").build();
    return ResponseEntity.badRequest().body(ApiResponse.fail(error));
  }

  // 2. Bắt lỗi Validate Form (@Valid thất bại - HTTP 400 - MSG-58)
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiResponse<Void>> handleValidationException(
      MethodArgumentNotValidException ex) {
    MDC.put("errorCode", "MSG-58");
    MDC.put("errorMessage", "Dữ liệu đầu vào không hợp lệ");
    List<FieldErrorDetail> fieldErrors = new ArrayList<>();
    for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
      String message = switch (fieldError.getCode() == null ? "" : fieldError.getCode()) {
        case "NotBlank", "NotEmpty" -> "Không được để trống";
        case "NotNull" -> "Bắt buộc nhập giá trị";
        case "Email" -> "Địa chỉ email không hợp lệ";
        case "Size" -> "Độ dài giá trị không hợp lệ";
        case "Pattern" -> "Giá trị không đúng định dạng";
        case "Min", "DecimalMin" -> "Giá trị nhỏ hơn mức cho phép";
        case "Max", "DecimalMax" -> "Giá trị lớn hơn mức cho phép";
        case "Positive", "PositiveOrZero" -> "Giá trị phải là số dương";
        default -> "Giá trị không hợp lệ";
      };
      fieldErrors.add(
          FieldErrorDetail.builder()
              .key(fieldError.getField())
              .message(message)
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

  // 3. Bắt lỗi sập không lường trước (HTTP 500 - MSG-50 cho thao tác đọc, MSG-59 cho thao tác ghi,
  //    kèm mã ref 8 ký tự, giấu chi tiết lỗi)
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex,
      org.springframework.web.context.request.WebRequest request) {
    boolean write = true;
    try {
      jakarta.servlet.http.HttpServletRequest servlet =
          ((org.springframework.web.context.request.ServletWebRequest) request).getRequest();
      String method = servlet == null ? null : servlet.getMethod();
      write = method == null || !("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)
          || "OPTIONS".equalsIgnoreCase(method));
    } catch (RuntimeException ignored) {
      // Không xác định được phương thức thì giữ câu báo lỗi thao tác ghi (an toàn hơn)
    }
    String code = write ? "MSG-59" : "MSG-50";
    String message = write
        ? "Đã xảy ra lỗi hệ thống nên thao tác chưa được thực hiện. Vui lòng liên hệ quản trị viên."
        : "Đã xảy ra lỗi hệ thống. Vui lòng liên hệ quản trị viên.";
    String referenceCode = MDC.get("requestId");
    if (referenceCode == null) referenceCode = UUID.randomUUID().toString();
    log.error("Internal Server Error [Ref: {}]", referenceCode, ex);
    MDC.put("errorCode", code);
    MDC.put("errorMessage", message);
    ApiError error =
        ApiError.builder()
            .code(code)
            .message(message)
            .reference(referenceCode)
            .build();
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.fail(error));
  }

  /** Đường dẫn không còn tồn tại (endpoint đã gỡ) trả 404 theo hợp đồng, không phải 500. */
  @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
  public ResponseEntity<ApiResponse<Void>> handleNoResource(
      org.springframework.web.servlet.resource.NoResourceFoundException ex) {
    MDC.put("errorCode", "MSG-32");
    MDC.put("errorMessage", "Không tìm thấy nội dung");
    ApiError error =
        ApiError.builder().code("MSG-32").message("Không tìm thấy nội dung").build();
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(error));
  }
}

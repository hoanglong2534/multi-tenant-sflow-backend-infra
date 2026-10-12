package com.doan.sflow.exception;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.FieldErrorDetail;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
@Slf4j
@RestControllerAdvice

public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
        log.warn("Business Exception [{}]: {}", ex.getCode(), ex.getMessage());
        ApiError error = ApiError.builder()
                .code(ex.getCode())
                .message(ex.getMessage())
                .build();
        return ResponseEntity.status(ex.getStatus()).body(ApiResponse.fail(error));
    }
    // 2. Bắt lỗi Validate Form (@Valid thất bại - HTTP 400 - MSG-58)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        List<FieldErrorDetail> fieldErrors = new ArrayList<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.add(FieldErrorDetail.builder()
                    .key(fieldError.getField())
                    .message(fieldError.getDefaultMessage())
                    .build());
        }
        ApiError error = ApiError.builder()
                .code("MSG-58")
                .message("Dữ liệu đầu vào không hợp lệ")
                .fields(fieldErrors)
                .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.fail(error));
    }
    // 3. Bắt lỗi sập không lường trước (HTTP 500 - MSG-59 kèm mã ref 8 ký tự, giấu chi tiết lỗi)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneralException(Exception ex) {
        String referenceCode = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.error("Internal Server Error [Ref: {}]", referenceCode, ex);
        ApiError error = ApiError.builder()
                .code("MSG-59")
                .message("Đã xảy ra lỗi hệ thống. Vui lòng liên hệ quản trị viên.")
                .reference(referenceCode)
                .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.fail(error));
    }

}

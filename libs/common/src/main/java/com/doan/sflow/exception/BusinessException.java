package com.doan.sflow.exception;

import lombok.Data;
import org.springframework.http.HttpStatus;

@Data
public class BusinessException extends RuntimeException{

    private final String code;
    private final HttpStatus status;

    // Khi ném lỗi nghiệp vụ mặc định (HTTP 422 - Unprocessable Entity)
    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
        this.status = HttpStatus.UNPROCESSABLE_ENTITY;
    }
    // Khi muốn chỉ định mã HTTP khác (ví dụ: 400, 404, 403)
    public BusinessException(String code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }
}

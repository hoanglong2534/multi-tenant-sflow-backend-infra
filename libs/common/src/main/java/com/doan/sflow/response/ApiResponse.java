package com.doan.sflow.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ApiResponse<T> {
    private Boolean success;
    private T data;
    private PageMeta meta;
    private ApiError error;

    // Helper tạo response thành công không có phân trang
    public static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .data(data)
                .meta(null)
                .error(null)
                .build();
    }
    // Helper tạo response thành công có phân trang
    public static <T> ApiResponse<T> ok(T data, PageMeta meta) {
        return ApiResponse.<T>builder()
                .success(true)
                .data(data)
                .meta(meta)
                .error(null)
                .build();
    }
    // Helper tạo response lỗi
    public static <T> ApiResponse<T> fail(ApiError error) {
        return ApiResponse.<T>builder()
                .success(false)
                .data(null)
                .meta(null)
                .error(error)
                .build();
    }

}

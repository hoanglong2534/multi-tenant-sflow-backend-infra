package com.doan.sflow.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)

public class ApiError {

    private String code;       // Mã MSG-* (ví dụ: MSG-10, MSG-58, MSG-32)
    private String message;    // Thông báo lỗi chi tiết
    private List<FieldErrorDetail> fields; // Danh sách trường bị lỗi khi validate form
    private String reference;  // Mã tham chiếu lỗi 8 ký tự khi gặp 500


}

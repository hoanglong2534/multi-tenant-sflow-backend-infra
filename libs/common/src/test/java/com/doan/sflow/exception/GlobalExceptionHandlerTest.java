package com.doan.sflow.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.response.ApiError;
import com.doan.sflow.response.ApiResponse;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Kiểm tra các đường lỗi dùng chung: 404 MSG-32 và 400 MSG-84 khi vượt trần upload. */
class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void khongTimThayEntityTra404Msg32() {
    ResponseEntity<?> response = handler.handleMissingEntity(new NoSuchElementException());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isInstanceOf(ApiResponse.class);
    assertThat(((ApiResponse<?>) response.getBody()).getError().getCode()).isEqualTo("MSG-32");
  }

  @Test
  void vuotTranUploadTra400Msg84VaNeuMaxSize() {
    ResponseEntity<?> response = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(10L * 1024 * 1024));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ApiError error = ((ApiResponse<?>) response.getBody()).getError();
    assertThat(error.getCode()).isEqualTo("MSG-84");
    assertThat(error.getMessage()).contains("10MB").contains("tối đa");
  }

  @Test
  void thongBaoDungTranCauHinhCuaService() {
    MultipartProperties properties = new MultipartProperties();
    properties.setMaxFileSize(DataSize.ofMegabytes(5));
    ReflectionTestUtils.setField(handler, "multipartProperties", properties);

    ResponseEntity<?> response = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(5L * 1024 * 1024));

    assertThat(((ApiResponse<?>) response.getBody()).getError().getMessage()).contains("5MB");
  }
}

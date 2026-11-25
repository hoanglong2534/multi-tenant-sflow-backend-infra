package com.doan.sflow.config;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Trần multipart mặc định dùng chung cho mọi service (BE-87/BE-88). Boot mặc định chỉ 1 MB nên ảnh
 * đại diện 1,5 MB và tệp đính kèm vào khoảng 1 MB bị đẩy thành 500 trước khi service kịp kiểm tra.
 * Đặt ở property source cuối cùng để cấu hình của từng service hoặc biến môi trường vẫn ghi đè.
 */
public class MultipartDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

  public static final String PROPERTY_SOURCE_NAME = "sflowMultipartDefaults";
  public static final String DEFAULT_MAX_SIZE = "10MB";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    environment
        .getPropertySources()
        .addLast(
            new MapPropertySource(
                PROPERTY_SOURCE_NAME,
                Map.of(
                    "spring.servlet.multipart.max-file-size", DEFAULT_MAX_SIZE,
                    "spring.servlet.multipart.max-request-size", DEFAULT_MAX_SIZE)));
  }
}

package com.doan.sflow.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** BE-87/BE-88: trần mặc định 10 MB nhưng vẫn để service ghi đè. */
class MultipartDefaultsEnvironmentPostProcessorTest {

  private final MultipartDefaultsEnvironmentPostProcessor processor =
      new MultipartDefaultsEnvironmentPostProcessor();

  @Test
  void apDungTranMacDinh() {
    MockEnvironment environment = new MockEnvironment();

    processor.postProcessEnvironment(environment, null);

    assertThat(environment.getProperty("spring.servlet.multipart.max-file-size")).isEqualTo("10MB");
    assertThat(environment.getProperty("spring.servlet.multipart.max-request-size")).isEqualTo("10MB");
  }

  @Test
  void cauHinhCuaServiceDuocUuTien() {
    MockEnvironment environment = new MockEnvironment();
    environment.setProperty("spring.servlet.multipart.max-file-size", "20MB");

    processor.postProcessEnvironment(environment, null);

    assertThat(environment.getProperty("spring.servlet.multipart.max-file-size")).isEqualTo("20MB");
    assertThat(environment.getProperty("spring.servlet.multipart.max-request-size")).isEqualTo("10MB");
  }
}

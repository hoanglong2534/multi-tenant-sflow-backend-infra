package com.doan.sflow.process.mail.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.doan.sflow.messaging.MailJobPublisher;
import com.doan.sflow.process.mail.api.MailJobListener;
import com.doan.sflow.process.mail.service.MailDeliveryService;
import com.doan.sflow.process.mail.service.MailJobStateService;
import com.doan.sflow.process.mail.service.MailRetryScheduler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

class MailKafkaFeatureToggleTest {
  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withUserConfiguration(
              MailTopicConfiguration.class,
              MailJobListener.class,
              MailRetryScheduler.class,
              TestDependencies.class);

  @Test
  void disablesKafkaComponentsWhenKafkaIsDisabled() {
    contextRunner
        .withPropertyValues("sflow.mail.enabled=true", "sflow.mail.kafka.enabled=false")
        .run(
            context -> {
              assertThat(context).doesNotHaveBean(MailTopicConfiguration.class);
              assertThat(context).doesNotHaveBean(MailJobListener.class);
              assertThat(context).doesNotHaveBean(MailRetryScheduler.class);
            });
  }

  @Test
  void enablesKafkaComponentsWhenMailAndKafkaAreEnabled() {
    contextRunner
        .withPropertyValues("sflow.mail.enabled=true", "sflow.mail.kafka.enabled=true")
        .run(
            context -> {
              assertThat(context).hasSingleBean(MailTopicConfiguration.class);
              assertThat(context).hasSingleBean(MailJobListener.class);
              assertThat(context).hasSingleBean(MailRetryScheduler.class);
            });
  }

  @Configuration(proxyBeanMethods = false)
  static class TestDependencies {
    @Bean
    ObjectMapper objectMapper() {
      return new ObjectMapper();
    }

    @Bean
    MailDeliveryService mailDeliveryService() {
      return mock(MailDeliveryService.class);
    }

    @Bean
    MailJobStateService mailJobStateService() {
      return mock(MailJobStateService.class);
    }

    @Bean
    MailJobPublisher mailJobPublisher() {
      return mock(MailJobPublisher.class);
    }

    @Bean
    StringRedisTemplate redisTemplate() {
      return mock(StringRedisTemplate.class);
    }
  }
}

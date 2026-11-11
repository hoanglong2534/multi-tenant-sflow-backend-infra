package com.doan.sflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.Executor;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class OrgServiceApplication {

  @Bean(name = "schemaUpgradeExecutor")
  public Executor schemaUpgradeExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(1);
    executor.setMaxPoolSize(1);
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("schema-upgrade-");
    executor.initialize();
    return executor;
  }

  @Bean(name = "tenantProvisioningExecutor")
  public Executor tenantProvisioningExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(2);
    executor.setQueueCapacity(20);
    executor.setThreadNamePrefix("tenant-provision-");
    executor.initialize();
    return executor;
  }

  public static void main(String[] args) {
    SpringApplication.run(OrgServiceApplication.class, args);
  }
}

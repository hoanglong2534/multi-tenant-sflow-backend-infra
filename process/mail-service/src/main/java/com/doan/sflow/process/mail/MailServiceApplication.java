package com.doan.sflow.process.mail;

import com.doan.sflow.domain.master.MailOutbox;
import com.doan.sflow.domain.master.TenantProvisioningStep;
import com.doan.sflow.messaging.MailJobPublisher;
import com.doan.sflow.process.mail.repository.MailJobStateRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EntityScan(basePackageClasses = {MailOutbox.class, TenantProvisioningStep.class})
@EnableJpaRepositories(basePackageClasses = MailJobStateRepository.class)
@EnableScheduling
@Import(MailJobPublisher.class)
@EnableKafka
public class MailServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(MailServiceApplication.class, args);
  }
}

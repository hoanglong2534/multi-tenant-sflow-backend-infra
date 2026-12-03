package com.doan.sflow.process.mail.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@ConditionalOnProperty(
    name = {"sflow.mail.enabled", "sflow.mail.kafka.enabled"}, havingValue = "true")
public class MailTopicConfiguration {
  @Bean
  public NewTopic mailSendTopic(
      @Value("${sflow.mail.kafka.topic:sflow.mail.send}") String topic,
      @Value("${sflow.mail.kafka.partitions:3}") int partitions) {
    return TopicBuilder.name(topic).partitions(partitions).replicas(1).build();
  }
}

package com.doan.sflow.config;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;

/** JPA riêng cho DB master (registry tenant, gói dịch vụ). Tách khỏi EntityManager định tuyến tenant. */
@Configuration
@EnableJpaRepositories(
    basePackages = "com.doan.sflow.master.repository",
    entityManagerFactoryRef = "masterEntityManagerFactory",
    transactionManagerRef = "masterTransactionManager")
public class MasterJpaConfiguration {

  @Bean
  public LocalContainerEntityManagerFactoryBean masterEntityManagerFactory(
      @Qualifier("tenantPool") DataSource masterDataSource, JpaProperties jpaProperties) {
    var adapter = new HibernateJpaVendorAdapter();
    adapter.setGenerateDdl(false);

    Map<String, Object> props = new HashMap<>(jpaProperties.getProperties());
    props.put("hibernate.hbm2ddl.auto", "none");
    props.put(
        "hibernate.physical_naming_strategy",
        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");

    var factory = new LocalContainerEntityManagerFactoryBean();
    factory.setDataSource(masterDataSource);
    factory.setPackagesToScan("com.doan.sflow.domain.master");
    factory.setJpaVendorAdapter(adapter);
    factory.setJpaPropertyMap(props);
    return factory;
  }

  /** EntityManager chia sẻ, tham gia transaction master hiện tại thay vì mở kết nối riêng. */
  @Bean
  public EntityManager masterEntityManager(
      @Qualifier("masterEntityManagerFactory") EntityManagerFactory entityManagerFactory) {
    return SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory);
  }

  @Bean
  public PlatformTransactionManager masterTransactionManager(
      @Qualifier("masterEntityManagerFactory") EntityManagerFactory entityManagerFactory) {
    return new JpaTransactionManager(entityManagerFactory);
  }
}

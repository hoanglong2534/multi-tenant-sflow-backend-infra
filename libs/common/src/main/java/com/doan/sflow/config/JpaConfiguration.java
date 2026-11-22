package com.doan.sflow.config;

import jakarta.persistence.EntityManagerFactory;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Cấu hình JPA/Hibernate dùng chung DataSource định tuyến đa tenant đã có sẵn
 * ({@link TenantDataSourceConfiguration}).
 *
 * <p>{@code EntityManagerFactory} được xây dựng trên DataSource primary — chính là
 * {@code TenantDatabaseDataSource} hoặc {@code TenantSchemaDataSource}. Hibernate gọi
 * {@code getConnection()} khi bắt đầu transaction, lúc đó {@code TenantContext} đã có mã
 * tenant nên routing vẫn đi nguyên vẹn như trước. Không đổi gì ở tầng TenantContext.</p>
 *
 * <p>{@code ddl-auto=none}: Flyway là nguồn sự thật duy nhất của schema, Hibernate tuyệt đối
 * không tạo/sửa bảng.</p>
 */
@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
    basePackages = "com.doan.sflow",
    excludeFilters = @Filter(type = FilterType.REGEX, pattern = "com\\.doan\\.sflow\\.master\\.repository\\..*"),
    entityManagerFactoryRef = "entityManagerFactory",
    transactionManagerRef = "jpaTransactionManager")
public class JpaConfiguration {

  /**
   * EntityManagerFactory dùng lại DataSource primary đã được cấu hình định tuyến theo
   * {@code TenantContext} ThreadLocal.
   */
  @Bean
  @Primary
  public LocalContainerEntityManagerFactoryBean entityManagerFactory(
      DataSource dataSource, JpaProperties jpaProperties) {

    var adapter = new HibernateJpaVendorAdapter();
    adapter.setGenerateDdl(false);

    Map<String, Object> props = new HashMap<>(jpaProperties.getProperties());

    // Quan trọng: không được gán default_schema=public. Ở chế độ schema-per-tenant,
    // search_path đã trỏ tới schema của tenant; nếu Hibernate thêm tiền tố public. vào
    // mọi bảng thì truy vấn sẽ đọc nhầm schema dùng chung và phá vỡ cô lập dữ liệu.
    // Ở chế độ database-per-tenant, schema mặc định của connection đã là public.
    props.remove("hibernate.default_schema");
    props.put("hibernate.hbm2ddl.auto", "none");
    props.put(
        "hibernate.physical_naming_strategy",
        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
    props.put("hibernate.jdbc.batch_size", "50");
    props.put("hibernate.order_inserts", "true");
    props.put("hibernate.order_updates", "true");

    var factory = new LocalContainerEntityManagerFactoryBean();
    factory.setDataSource(dataSource);
    factory.setPackagesToScan("com.doan.sflow.domain.entity");
    factory.setJpaVendorAdapter(adapter);
    factory.setJpaPropertyMap(props);
    return factory;
  }

  /**
   * Dùng một transaction manager cho cả JPA lẫn JDBC. Cần truyền DataSource một cách tường minh để
   * {@code JdbcTemplate} (masterJdbc và các đoạn còn lại trong lúc migrate) dùng chung kết
   * nối với EntityManager — nếu không sẽ có hai transaction rời nhau.
   */
  @Bean
  @Primary
  public PlatformTransactionManager jpaTransactionManager(
      EntityManagerFactory entityManagerFactory, DataSource dataSource) {
    var transactionManager = new JpaTransactionManager(entityManagerFactory);
    transactionManager.setDataSource(dataSource);
    return transactionManager;
  }
}

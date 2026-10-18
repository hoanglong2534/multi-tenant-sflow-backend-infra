package com.doan.sflow.config;

import com.doan.sflow.tenancy.TenantSchemaDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

/** Dùng chung một pool PostgreSQL và đặt search_path theo TenantContext. */
@Configuration
public class TenantDataSourceConfiguration {
    @Bean(name = "tenantPool")
    @ConfigurationProperties("spring.datasource.hikari")
    @ConditionalOnMissingBean(name = "tenantPool")
    HikariDataSource tenantPool(@Value("${spring.datasource.url}") String jdbcUrl,
                                @Value("${spring.datasource.username}") String username,
                                @Value("${spring.datasource.password}") String password) {
        HikariDataSource pool = new HikariDataSource();
        pool.setJdbcUrl(jdbcUrl);
        pool.setUsername(username);
        pool.setPassword(password);
        return pool;
    }

    @Bean
    @Primary
    DataSource dataSource(@Qualifier("tenantPool") DataSource tenantPool,
                          @Value("${sflow.tenancy.schema-prefix:tenant_}") String schemaPrefix) {
        return new TenantSchemaDataSource(tenantPool, schemaPrefix);
    }
}

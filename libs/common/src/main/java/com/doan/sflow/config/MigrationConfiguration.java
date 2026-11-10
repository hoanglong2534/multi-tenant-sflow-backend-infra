package com.doan.sflow.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(prefix = "spring.flyway", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MigrationConfiguration {

    @Bean(initMethod = "migrate")
    public Flyway flyway(
            @Qualifier("tenantPool") DataSource dataSource,
            @Value("${sflow.tenancy.migration.location:classpath:db/tenant}") String location) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations(location)
                .baselineOnMigrate(true)
                .ignoreMigrationPatterns("repeatable:missing")
                .load();
    }
}

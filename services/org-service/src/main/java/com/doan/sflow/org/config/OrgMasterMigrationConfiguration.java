package com.doan.sflow.org.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * BE-06: the master schema keeps a service-specific Flyway history table. The shared config
 * disables Spring Flyway in the cluster, so org-service must still apply its own master migrations
 * (currently V19, re-adding the backup creator/schema-version columns). `tenant_backups` is owned
 * by sflow_auth_app, so the migration runs with the owner's credentials supplied via env.
 */
@Configuration
@ConditionalOnProperty(prefix = "sflow.org.master-migration", name = "enabled", havingValue = "true")
public class OrgMasterMigrationConfiguration {

    @Bean(initMethod = "migrate")
    Flyway orgMasterFlyway(
            @Value("${spring.datasource.url}") String jdbcUrl,
            @Value("${sflow.org.master-migration.username}") String username,
            @Value("${sflow.org.master-migration.password}") String password,
            @Value("${sflow.org.master-migration.locations:classpath:db/migration}") String locations) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(jdbcUrl, username, password);
        return Flyway.configure()
                .dataSource(dataSource)
                .locations(locations)
                .table("flyway_schema_history_org")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .schemas("public")
                .defaultSchema("public")
                .ignoreMigrationPatterns("repeatable:missing")
                .load();
    }
}

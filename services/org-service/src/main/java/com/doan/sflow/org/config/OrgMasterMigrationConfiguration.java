package com.doan.sflow.org.config;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * BE-06: the master schema keeps a service-specific Flyway history table. The shared config
 * disables Spring Flyway in the cluster, so org-service must still apply its own master migrations
 * (currently V19, re-adding the backup creator/schema-version columns).
 */
@Configuration
@ConditionalOnProperty(prefix = "sflow.org.master-migration", name = "enabled", havingValue = "true")
public class OrgMasterMigrationConfiguration {

    @Bean(initMethod = "migrate")
    Flyway orgMasterFlyway(
            @Qualifier("tenantPool") DataSource masterDataSource,
            @Value("${sflow.org.master-migration.locations:classpath:db/migration}") String locations) {
        return Flyway.configure()
                .dataSource(masterDataSource)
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

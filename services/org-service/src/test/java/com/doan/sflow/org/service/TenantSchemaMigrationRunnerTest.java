package com.doan.sflow.org.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import com.doan.sflow.tenancy.TenantSchemaMigrationRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class TenantSchemaMigrationRunnerTest {
  @Test
  void startupContinuesWhenAnActiveTenantDatabaseIsUnavailable() {
    DriverManagerDataSource masterDataSource =
        new DriverManagerDataSource(
            "jdbc:h2:mem:tenant-migration;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE", "sa", "");
    JdbcTemplate masterJdbc = new JdbcTemplate(masterDataSource);
    masterJdbc.execute(
        "create table tenants (id bigint primary key, code varchar(30), status varchar(30))");
    masterJdbc.update("insert into tenants (id, code, status) values (1, 'tenant-one', 'ACTIVE')");
    masterJdbc.update("insert into tenants (id, code, status) values (2, 'tenant-two', 'ACTIVE')");

    TenantDatasourceProvider datasourceProvider = mock(TenantDatasourceProvider.class);
    when(datasourceProvider.datasource(anyString()))
        .thenAnswer(
            invocation ->
                new TenantDatasource(
                    "127.0.0.1", 1, invocation.getArgument(0), "test", "test"));
    ObjectProvider<TenantDatasourceProvider> provider = mock(ObjectProvider.class);
    when(provider.getIfAvailable()).thenReturn(datasourceProvider);

    TenantSchemaMigrationRunner runner =
        new TenantSchemaMigrationRunner(
            masterDataSource, "tenant_", "classpath:db/tenant", true, provider);

    assertDoesNotThrow(() -> runner.run(new DefaultApplicationArguments(new String[0])));
    verify(datasourceProvider, times(2)).datasource(anyString());
  }
}

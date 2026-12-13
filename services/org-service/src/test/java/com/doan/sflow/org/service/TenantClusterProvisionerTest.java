package com.doan.sflow.org.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.doan.sflow.org.repository.OrgInfrastructureRepository;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

class TenantClusterProvisionerTest {
  @Test
  void ensuresRequiredExtensionsIdempotently() throws Exception {
    DataSource dataSource = mock(DataSource.class);
    Connection connection = mock(Connection.class);
    Statement statement = mock(Statement.class);
    ResultSet extensions = mock(ResultSet.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement);
    when(statement.executeQuery(
        com.doan.sflow.org.repository.OrgQueryText.Q_CLUSTER_AVAILABLE_EXTENSIONS))
        .thenReturn(extensions);
    when(extensions.next()).thenReturn(true, true, false);
    when(extensions.getString("name")).thenReturn("vector", "unaccent");

    assertDoesNotThrow(() -> OrgInfrastructureRepository.ensureTenantExtensions(dataSource));

    verify(statement).execute(com.doan.sflow.org.repository.OrgQueryText.Q_CLUSTER_CREATE_EXTENSION_VECTOR);
    verify(statement).execute(com.doan.sflow.org.repository.OrgQueryText.Q_CLUSTER_CREATE_EXTENSION_UNACCENT);
  }

  @Test
  void failsClearlyWhenPostgresImageDoesNotProvideVector() throws Exception {
    DataSource dataSource = mock(DataSource.class);
    Connection connection = mock(Connection.class);
    Statement statement = mock(Statement.class);
    ResultSet extensions = mock(ResultSet.class);
    when(dataSource.getConnection()).thenReturn(connection);
    when(connection.createStatement()).thenReturn(statement);
    when(statement.executeQuery(
        com.doan.sflow.org.repository.OrgQueryText.Q_CLUSTER_AVAILABLE_EXTENSIONS))
        .thenReturn(extensions);
    when(extensions.next()).thenReturn(true, false);
    when(extensions.getString("name")).thenReturn("unaccent");

    assertThrows(
        IllegalStateException.class,
        () -> OrgInfrastructureRepository.ensureTenantExtensions(dataSource));
  }

  @Test
  void retriesUntilTenantDatabaseAcceptsConnections() {
    AtomicInteger attempts = new AtomicInteger();

    TenantClusterProvisioner.retryOnConnectionFailure(() -> {
      if (attempts.incrementAndGet() < 3)
        throw new IllegalStateException(
            "Could not ensure required extensions in the tenant database",
            new SQLException("Connection to fpt-rw.tenant-fpt.svc.cluster.local:5432 refused", "08001"));
    }, 5, 1);

    assertEquals(3, attempts.get());
  }

  @Test
  void doesNotRetryNonConnectionFailures() {
    AtomicInteger attempts = new AtomicInteger();

    assertThrows(IllegalArgumentException.class, () -> TenantClusterProvisioner.retryOnConnectionFailure(() -> {
      attempts.incrementAndGet();
      throw new IllegalArgumentException("Tenant code is not a safe database identifier");
    }, 5, 1));

    assertEquals(1, attempts.get());
  }

  @Test
  void stopsAfterConfiguredAttempts() {
    AtomicInteger attempts = new AtomicInteger();

    assertThrows(IllegalStateException.class, () -> TenantClusterProvisioner.retryOnConnectionFailure(() -> {
      attempts.incrementAndGet();
      throw new IllegalStateException(
          "Could not ensure required extensions in the tenant database",
          new SQLException("connection failure", "08006"));
    }, 3, 1));

    assertEquals(3, attempts.get());
  }
}

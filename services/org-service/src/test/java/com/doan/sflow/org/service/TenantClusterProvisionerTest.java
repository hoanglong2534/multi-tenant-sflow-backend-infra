package com.doan.sflow.org.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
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
        "select name from pg_available_extensions where name in ('vector', 'unaccent')"))
        .thenReturn(extensions);
    when(extensions.next()).thenReturn(true, true, false);
    when(extensions.getString("name")).thenReturn("vector", "unaccent");

    assertDoesNotThrow(() -> TenantClusterProvisioner.ensureTenantExtensions(dataSource));

    verify(statement).execute("CREATE EXTENSION IF NOT EXISTS vector");
    verify(statement).execute("CREATE EXTENSION IF NOT EXISTS unaccent");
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
        "select name from pg_available_extensions where name in ('vector', 'unaccent')"))
        .thenReturn(extensions);
    when(extensions.next()).thenReturn(true, false);
    when(extensions.getString("name")).thenReturn("unaccent");

    assertThrows(
        IllegalStateException.class,
        () -> TenantClusterProvisioner.ensureTenantExtensions(dataSource));
  }
}

package com.doan.sflow.org.service;

import lombok.Getter;

/** Thông tin kết nối tới cụm PostgreSQL của một tenant sau khi cấp phát. */
@Getter
public class TenantClusterConnection {

  private final String namespace;
  private final String host;
  private final int port;
  private final String database;
  private final String username;
  private final String password;

  public TenantClusterConnection(
      String namespace,
      String host,
      int port,
      String database,
      String username,
      String password) {
    this.namespace = namespace;
    this.host = host;
    this.port = port;
    this.database = database;
    this.username = username;
    this.password = password;
  }

}

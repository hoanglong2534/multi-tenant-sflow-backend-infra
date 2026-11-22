package com.doan.sflow.tenancy;

import lombok.Getter;

/** Thông số kết nối CSDL riêng của một tenant (hợp đồng rag-service §5.1.1 `datasource`). */
@Getter
public class TenantDatasource {

  private final String host;
  private final int port;
  private final String dbName;
  private final String dbUser;
  private final String dbPassword;

  public TenantDatasource(String host, int port, String dbName, String dbUser, String dbPassword) {
    this.host = host;
    this.port = port;
    this.dbName = dbName;
    this.dbUser = dbUser;
    this.dbPassword = dbPassword;
  }

  public String getJdbcUrl() {
    return "jdbc:postgresql://" + host + ":" + port + "/" + dbName;
  }

  public String jdbcUrl() {
    return getJdbcUrl();
  }
}

package com.doan.sflow.tenancy;

/** Thông số kết nối CSDL riêng của một tenant (hợp đồng rag-service §5.1.1 `datasource`). */
public record TenantDatasource(String host, int port, String dbName, String dbUser, String dbPassword) {
  public String jdbcUrl() {
    return "jdbc:postgresql://" + host + ":" + port + "/" + dbName;
  }
}

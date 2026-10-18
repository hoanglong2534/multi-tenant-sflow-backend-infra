package com.doan.sflow.tenancy;

import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Đặt search_path theo tenant khi mượn kết nối và khôi phục trước khi trả kết nối về pool. */
public final class TenantSchemaDataSource extends AbstractDataSource {
    private final DataSource delegate;
    private final String schemaPrefix;

    public TenantSchemaDataSource(DataSource delegate, String schemaPrefix) {
        if (schemaPrefix == null || !schemaPrefix.matches("[a-z][a-z0-9_]{0,20}_")) {
            throw new IllegalArgumentException("Tenant schema prefix must be a safe lowercase SQL identifier prefix ending in '_'");
        }
        this.delegate = delegate;
        this.schemaPrefix = schemaPrefix;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return tenantConnection(delegate.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return tenantConnection(delegate.getConnection(username, password));
    }

    private Connection tenantConnection(Connection connection) throws SQLException {
        String tenantCode = TenantContext.current();
        if (tenantCode == null) {
            return connection;
        }
        String schema = schemaPrefix + tenantCode;
        String quotedSchema = "\"" + schema.replace("\"", "\"\"") + "\"";
        try (Statement statement = connection.createStatement()) {
            statement.execute("SET search_path TO " + quotedSchema + ", public");
        } catch (SQLException setupFailure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                setupFailure.addSuppressed(closeFailure);
            }
            throw setupFailure;
        }

        boolean[] closed = {false};
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && method.getParameterCount() == 0) {
                        if (closed[0]) {
                            return null;
                        }
                        closed[0] = true;
                        SQLException resetFailure = null;
                        try {
                            if (!connection.getAutoCommit()) {
                                connection.rollback();
                            }
                        } catch (SQLException ex) {
                            resetFailure = ex;
                        }
                        try (Statement statement = connection.createStatement()) {
                            statement.execute("RESET search_path");
                        } catch (SQLException ex) {
                            if (resetFailure != null) {
                                resetFailure.addSuppressed(ex);
                            } else {
                                resetFailure = ex;
                            }
                        }
                        if (resetFailure != null) {
                            try {
                                connection.abort(Runnable::run);
                            } catch (SQLException abortFailure) {
                                resetFailure.addSuppressed(abortFailure);
                                try {
                                    connection.close();
                                } catch (SQLException closeFailure) {
                                    resetFailure.addSuppressed(closeFailure);
                                }
                            }
                        } else {
                            try {
                                connection.close();
                            } catch (SQLException closeFailure) {
                                resetFailure = closeFailure;
                            }
                        }
                        if (resetFailure != null) {
                            throw resetFailure;
                        }
                        return null;
                    }
                    try {
                        return method.invoke(connection, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getCause();
                    }
                });
    }
}

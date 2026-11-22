package com.doan.sflow.domain.type;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import org.hibernate.type.SqlTypes;
import org.hibernate.type.descriptor.ValueBinder;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.type.descriptor.java.JavaType;
import org.hibernate.type.descriptor.jdbc.VarcharJdbcType;

/**
 * Liên kết chuỗi JSON thô tới cột {@code jsonb} mà không serialize lại thành một chuỗi JSON.
 *
 * <p>Các entity lưu nội dung JSON dưới dạng {@link String} đã được serialize bởi service. Hibernate
 * mặc định dùng {@code setString} cho kiểu JSON, khiến PostgreSQL/H2 lưu giá trị đó như một chuỗi
 * JSON (bị nháy kép). Kiểu này dùng {@code setObject(..., Types.OTHER)} để cơ sở dữ liệu nhận đúng
 * tài liệu JSON.
 */
public class RawJsonStringJdbcType extends VarcharJdbcType {

  public static final RawJsonStringJdbcType INSTANCE = new RawJsonStringJdbcType();

  @Override
  public int getJdbcTypeCode() {
    return SqlTypes.JSON;
  }

  @Override
  public <X> ValueBinder<X> getBinder(JavaType<X> javaType) {
    return new ValueBinder<>() {
      @Override
      public void bind(PreparedStatement statement, X value, int index, WrapperOptions options)
          throws SQLException {
        statement.setObject(index, value == null ? null : value.toString(), Types.OTHER);
      }

      @Override
      public void bind(CallableStatement statement, X value, String name, WrapperOptions options)
          throws SQLException {
        statement.setObject(name, value == null ? null : value.toString(), Types.OTHER);
      }
    };
  }
}

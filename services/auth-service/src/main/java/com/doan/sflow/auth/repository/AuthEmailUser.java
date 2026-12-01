package com.doan.sflow.auth.repository;

/**
 * BE-126: hồ sơ tối thiểu của người dùng đang hoạt động theo thư điện tử.
 *
 * <p>Dùng record thay cho {@code Map} vì Spring Data tự đổi kết quả rỗng của phương thức repository
 * trả {@code Map} thành một map rỗng — không phân biệt được "không có người dùng" với "có".
 */
public record AuthEmailUser(long id, String fullName, String email, String language) {}

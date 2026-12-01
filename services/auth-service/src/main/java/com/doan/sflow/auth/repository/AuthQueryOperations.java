package com.doan.sflow.auth.repository;

import java.util.List;
import java.util.Map;

/** Truy vấn tenant của auth: service không thấy HQL hay EntityManager. */
public interface AuthQueryOperations {

  List<Long> findManagedDepartmentIds(long userId);

  /** Projection giữ nguyên alias JSON `fullName`, `toDate` của hợp đồng frontend. */
  List<Map<String, Object>> findActingFor(long userId);

  List<String> findRoleNames(long userId);

  boolean isTenantAdmin(long userId);

  /** Giữ nguyên `getResultStream().findFirst()`; trả về null khi không có dòng. */
  String findDepartmentName(long departmentId);

  /** Giữ nguyên `getResultStream().findFirst()`; trả về null khi không có dòng. */
  String findPositionName(long positionId);

  /** Giữ nguyên `getResultStream().findFirst()`; trả về null khi không có dòng. */
  Long findActiveUserIdByEmail(String email);

  /** BE-126: id, họ tên, thư, ngôn ngữ của người dùng đang hoạt động theo thư điện tử. */
  Map<String, Object> findActiveUserByEmail(String email);

  List<String> findPermissionCodes(long userId);
}

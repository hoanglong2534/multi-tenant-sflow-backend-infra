package com.doan.sflow.auth.repository;

import com.doan.sflow.domain.entity.User;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthContractRepository extends JpaRepository<User, Long> {
  @Query("""
      select d.id from Department d
      where d.managerUserId = :id
      order by d.id
      """)
  List<Long> findManagedDepartmentIds(@Param("id") long userId);

  @Query("""
      select u.fullName as fullName, d.endDate as toDate from Delegation d
      join User u on u.id = d.delegatorId
      where d.delegateId = :id
      and d.status = 'ACTIVE'
      and current_date between d.startDate
      and d.endDate
      order by d.endDate, u.fullName
      """)
  List<Map<String, Object>> findActingFor(@Param("id") long userId);

  @Query("""
      select distinct r.name from Role r
      where r.id in (select ur.id.roleId from UserRole ur
      where ur.id.userId = :id)
      or r.id in (select pr.id.roleId from PositionRole pr
      join User u on u.position.id = pr.id.positionId
      where u.id = :id)
      order by r.name
      """)
  List<String> findRoleNames(@Param("id") long userId);

  @Query("""
      select case when count(r) > 0 then true else false end from Role r
      where (r.roleCode = 'TENANT_ADMIN'
      or r.name = 'TENANT_ADMIN')
      and (r.id in (select ur.id.roleId from UserRole ur
      where ur.id.userId = :id)
      or r.id in (select pr.id.roleId from PositionRole pr
      join User u on u.position.id = pr.id.positionId
      where u.id = :id))
      """)
  boolean isTenantAdmin(@Param("id") long userId);

  @Query("""
      select d.name from Department d
      where d.id = :id
      """)
  String findDepartmentName(@Param("id") long departmentId);

  @Query("""
      select p.name from Position p
      where p.id = :id
      """)
  String findPositionName(@Param("id") long positionId);

  @Query("""
      select distinct rp.id.permissionCode from RolePermission rp
      where rp.id.roleId in (select ur.id.roleId from UserRole ur
      where ur.id.userId = :userId)
      or rp.id.roleId in (select pr.id.roleId from PositionRole pr
      join User u on u.position.id = pr.id.positionId
      where u.id = :userId)
      """)
  List<String> findPermissionCodes(@Param("userId") long userId);

  AuthEmailUser findFirstByEmailIgnoreCaseAndStatus(String email, String status);

  default AuthEmailUser findActiveUserByEmail(String email) {
    return findFirstByEmailIgnoreCaseAndStatus(email, "ACTIVE");
  }
}

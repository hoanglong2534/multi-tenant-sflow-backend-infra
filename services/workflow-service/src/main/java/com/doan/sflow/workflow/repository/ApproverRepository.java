package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.User;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface ApproverRepository extends Repository<User, Long> {
  User getReferenceById(Long id);

  interface UserId {
    Long getId();
  }

  List<UserId> findByDepartment_IdAndStatus(Long departmentId, String status);

  List<UserId> findByPosition_RankLevelLessThanEqualAndStatus(Integer rank, String status);

  @Query("""
      select u.id from User u
      where u.status = 'ACTIVE' and (
        exists (select ur from UserRole ur where ur.user.id = u.id and ur.role.id = :roleId)
        or exists (select pr from PositionRole pr
                   where pr.position.id = u.position.id and pr.role.id = :roleId))
      """)
  List<Long> findRoleMembers(@Param("roleId") long roleId);

  @Query("select d.managerUserId from User u join u.department d where u.id = :requesterId")
  Long findDepartmentManager(@Param("requesterId") long requesterId);

  @Query("""
      select u.id as userId, u.fullName as fullName, d.name as departmentName, p.name as positionName
      from User u left join u.department d left join u.position p
      where u.id in :ids and u.status = 'ACTIVE'
      order by u.fullName, u.id
      """)
  List<Map<String, Object>> findActiveCandidates(@Param("ids") List<Long> ids);
}

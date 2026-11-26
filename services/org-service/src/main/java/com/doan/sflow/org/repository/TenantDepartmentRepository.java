package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.Department;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantDepartmentRepository extends JpaRepository<Department, Long> {

  boolean existsByCodeIgnoreCase(String code);

  Optional<Department> findFirstByCodeIgnoreCase(String code);

  List<Department> findAllByParentId(Long parentId);

  List<Department> findAllByManagerUserIdOrDeputyManagerUserId(Long managerId, Long deputyId);

  long countByManagerUserIdOrDeputyManagerUserId(Long managerId, Long deputyId);

  long countByParentId(Long parentId);

  long countByParentIsNull();

  long countByOrgLevelId(Long orgLevelId);
}

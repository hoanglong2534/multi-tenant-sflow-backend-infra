package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantUserRepository extends JpaRepository<User, Long> {

  Optional<User> findByUsernameIgnoreCase(String username);

  boolean existsByUsernameIgnoreCase(String username);

  boolean existsByEmailIgnoreCase(String email);

  List<User> findAllByDepartmentId(Long departmentId);

  List<User> findAllByPositionId(Long positionId);

  List<User> findAllByManagerId(Long managerId);
}

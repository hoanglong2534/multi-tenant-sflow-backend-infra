package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRoleRepository extends JpaRepository<Role, Long> {

  boolean existsByRoleCodeIgnoreCase(String roleCode);

  Optional<Role> findFirstByRoleCodeOrNameOrderByIdAsc(String roleCode, String name);

  Optional<Role> findFirstByNameOrderByIdAsc(String name);

  List<Role> findAllByOrderByNameAsc();
}
